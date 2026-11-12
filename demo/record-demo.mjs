// Walks through the main FundTrack workflow in a real browser, saving README screenshots
// and a demo video. Start the API and front end first, then run:  npm run record
//
//   BASE_URL   app URL (default http://localhost:4200)
//   HEADED=1   watch the browser while it records

import { chromium } from 'playwright';
import { mkdir, rename, rm, writeFile } from 'node:fs/promises';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const here = path.dirname(fileURLToPath(import.meta.url));
const BASE = process.env.BASE_URL ?? 'http://localhost:4200';
const SHOTS = path.join(here, '..', 'docs', 'screenshots');
const VIDEO_DIR = path.join(here, '..', 'docs', 'demo');
const VIEWPORT = { width: 1440, height: 900 };

await mkdir(SHOTS, { recursive: true });
await mkdir(VIDEO_DIR, { recursive: true });

// A small sample attachment so the upload step has something real to send.
const quote = path.join(here, 'vendor-quote.pdf');
await writeFile(quote, samplePdf('Vendor quote: 24 core switches, installation labor, 3-year support'));

const browser = await chromium.launch({
  channel: process.env.PW_CHANNEL ?? 'chrome',
  headless: !process.env.HEADED,
  slowMo: 120,
});
const context = await browser.newContext({
  viewport: VIEWPORT,
  recordVideo: { dir: path.join(here, 'test-results'), size: VIEWPORT },
});
const page = await context.newPage();
const pause = (ms = 900) => page.waitForTimeout(ms);
const shot = async (name) => {
  await pause(400);
  await page.screenshot({ path: path.join(SHOTS, `${name}.png`) });
  console.log(`  saved ${name}.png`);
};

try {
  console.log('Recording FundTrack demo at', BASE);

  // 1. Sign in as a requester
  await page.goto(`${BASE}/login`);
  await page.getByRole('button', { name: 'Sign in', exact: true }).waitFor();
  await shot('01-login');
  await page.getByRole('button', { name: /Alex Rivera/ }).click();
  await page.getByRole('heading', { name: 'FY2027 budget' }).waitFor();
  await pause();
  await shot('02-dashboard');

  // 2. Create and submit a funding request
  await page.getByRole('link', { name: 'Requests', exact: true }).click();
  await page.getByRole('heading', { level: 1, name: /requests/i }).waitFor();
  await pause();
  await shot('03-requests');

  await page.getByRole('link', { name: 'New request' }).click();
  await page.getByLabel('Title').pressSequentially('Replace end-of-life core network switches', { delay: 25 });
  await page.getByLabel('Program').selectOption({ label: 'CYB-27 · Cybersecurity Readiness' });
  await page.getByLabel('Amount (USD)').fill('186500');
  await page.getByLabel('Justification').fill(
    'Replace 24 core network switches that reach end of vendor support in March 2027. ' +
      'Cost estimate is based on the attached vendor quote for hardware, installation labor, and 3 years of support. ' +
      'Unsupported switches cannot receive security patches, which creates a mission risk and would fail the FY2027 Q3 compliance inspection.',
  );
  await pause(500);
  await shot('04-request-form');
  await page.getByRole('button', { name: 'Save and submit' }).click();
  await page.getByText('In review').first().waitFor();
  await pause();

  // 3. Attach the vendor quote
  await page.locator('input[type=file]').setInputFiles(quote);
  await page.getByText('File attached.').waitFor();
  await pause();
  await shot('05-request-submitted');

  // 4. Sign in as the approver
  await page.getByRole('button', { name: 'Sign out' }).click();
  await page.getByRole('button', { name: /Jordan Patel/ }).click();
  await page.getByRole('heading', { name: 'FY2027 budget' }).waitFor();
  await pause();
  await page.getByRole('link', { name: 'Replace end-of-life core network switches' }).click();
  await page.getByRole('heading', { name: 'Replace end-of-life core network switches' }).waitFor();
  await pause();

  // 5. Run the justification check, then approve
  await page.getByRole('button', { name: 'Check justification' }).click();
  await page.getByText(/Looks complete|Missing details/).waitFor();
  await pause(1200);
  await shot('06-ai-review');

  await page.getByRole('button', { name: 'Approve', exact: true }).click();
  await page.getByLabel('Comment (optional)').pressSequentially('Quote verified. Approved for FY2027.', { delay: 25 });
  await page.getByRole('button', { name: 'Approve request' }).click();
  await page.getByText('Request approved.').waitFor();
  await pause(1200);
  await shot('07-approved-with-audit-trail');

  // 6. A weak request: the check flags what's missing
  await page.getByRole('link', { name: 'Requests', exact: true }).first().click();
  await page.getByRole('link', { name: 'Supply chain dashboard pilot' }).click();
  await page.getByRole('button', { name: 'Check justification' }).click();
  await page.getByText('Missing details').waitFor();
  await pause(1500);
  await shot('08-ai-flags-missing-details');

  // 7. Budget dashboard reflects the approval
  await page.getByRole('link', { name: 'Dashboard' }).click();
  await page.getByRole('heading', { name: 'FY2027 budget' }).waitFor();
  await pause(1500);
  await shot('09-dashboard-after-approval');
} finally {
  const video = page.video();
  await context.close();
  await browser.close();
  if (video) {
    const target = path.join(VIDEO_DIR, 'fundtrack-demo.webm');
    await rm(target, { force: true });
    await rename(await video.path(), target);
    console.log('  saved docs/demo/fundtrack-demo.webm');
  }
  await rm(quote, { force: true });
}

/** Builds a minimal one-page PDF containing a single line of text. */
function samplePdf(text) {
  const stream = `BT /F1 14 Tf 72 720 Td (${text.replace(/[()\\]/g, '')}) Tj ET`;
  const objects = [
    '<< /Type /Catalog /Pages 2 0 R >>',
    '<< /Type /Pages /Kids [3 0 R] /Count 1 >>',
    '<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] /Contents 4 0 R /Resources << /Font << /F1 5 0 R >> >> >>',
    `<< /Length ${stream.length} >>\nstream\n${stream}\nendstream`,
    '<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>',
  ];
  let pdf = '%PDF-1.4\n';
  const offsets = [];
  objects.forEach((body, i) => {
    offsets.push(pdf.length);
    pdf += `${i + 1} 0 obj\n${body}\nendobj\n`;
  });
  const xref = pdf.length;
  pdf += `xref\n0 ${objects.length + 1}\n0000000000 65535 f \n`;
  offsets.forEach((o) => (pdf += `${String(o).padStart(10, '0')} 00000 n \n`));
  pdf += `trailer\n<< /Size ${objects.length + 1} /Root 1 0 R >>\nstartxref\n${xref}\n%%EOF\n`;
  return Buffer.from(pdf, 'latin1');
}
