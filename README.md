# FundTrack

A small web app for tracking funding requests against program budgets. Someone submits a request ("we need $186,500 to replace these switches"), an approver reviews it, and the dashboard shows how much of each program's budget is approved, pending, or still available.

Spring Boot API, Angular front end, PostgreSQL. It's set up to deploy to AWS with Terraform and GitHub Actions.

![Dashboard](docs/screenshots/02-dashboard.png)

There's a one-minute walkthrough in [docs/demo/fundtrack-demo.webm](docs/demo/fundtrack-demo.webm): a requester creates and submits a request with a vendor quote attached, then an approver checks the justification and approves it.

## Why I built it

Most of my other projects are consumer-style apps. I wanted one that looks like the internal business software that runs on a lot of government and enterprise contracts: role-based access, an approval workflow, an audit trail, and money that has to add up. I also used it to learn Terraform, by writing the whole AWS setup as code. I haven't deployed it to AWS yet, so for now it runs locally.

## What it does

There are three roles. Requesters create requests and can only see their own. Approvers see everything and approve, reject, or send requests back. Admins can do what approvers can.

A request goes Draft → In review → Approved, Rejected, or Returned (sent back for changes, after which it can be edited and resubmitted). The server enforces the rules, not the UI:

- You can't approve your own request.
- An approval can't push a program over its allocation. The API returns a 409 with the remaining amount.
- Rejecting or sending back requires a comment, so the requester knows why.
- Every change is written to a history table with who did it and when.

Requesters can attach supporting files (quotes, spreadsheets). Locally those go to disk; in AWS they go to a private S3 bucket.

| Submitted with a quote attached | Check flags a weak justification |
| --- | --- |
| ![Submitted request](docs/screenshots/05-request-submitted.png) | ![Justification check](docs/screenshots/08-ai-flags-missing-details.png) |

| Approved, with history | Request list |
| --- | --- |
| ![Approved request](docs/screenshots/07-approved-with-audit-trail.png) | ![Request list](docs/screenshots/03-requests.png) |

## The justification check

Approvers can run a check on a request's justification. It looks for three things a request usually gets sent back for: how the cost was estimated, when the money is needed, and what happens if it isn't funded. It also gives a short summary.

The missing-detail checks are plain keyword rules, not AI. I did that on purpose: I didn't want an approver to see "missing cost basis" one time and not the next for the same text.

The summary can come from a language model if one is configured (anything with an OpenAI-style API, including a local [Ollama](https://ollama.com) model). The thing I was worried about was a model making up a dollar amount, so before a model's summary is shown, every dollar figure in it is compared to the real request amount. If any of them don't match, the summary is thrown away and a rule-based one is used instead. The UI always says which one you're looking at.

With no model configured it just uses the rules, which is how the screenshots were taken.

```bash
ollama pull llama3.2
AI_BASE_URL=http://localhost:11434/v1 AI_MODEL=llama3.2 mvn spring-boot:run
```

## Running it locally

You need Java 17+, Maven, and Node 20+.

```bash
cd backend
mvn spring-boot:run        # API on :8080, in-memory database with sample data
```

```bash
cd frontend
npm install
npm start                  # http://localhost:4200, proxies /api to :8080
```

Sign in with one of the sample accounts. They all use the password `demo1234`, and everything in the sample data is made up.

| Username | Role |
| --- | --- |
| `arivera`, `schen` | Requester |
| `jpatel` | Approver |
| `admin` | Admin |

To run against real PostgreSQL instead of H2: `docker compose up --build`.

Tests: `cd backend && mvn test`. There are 24, mostly around the workflow rules (self-approval, budget cap, who can see what, file type checks) plus a few for the justification check.

## How the AWS setup works

This is what the Terraform and the deploy workflow are written to create. I haven't run it against a real AWS account yet.

```mermaid
flowchart LR
    user([Browser]) -->|HTTPS| cf[CloudFront]
    cf -->|"/*"| s3site[(S3: Angular app)]
    cf -->|"/api/*"| eb[Elastic Beanstalk<br/>Spring Boot API]
    eb --> rds[(RDS PostgreSQL)]
    eb --> s3files[(S3: attachments)]
    gh[GitHub Actions] -->|OIDC| eb
    gh --> s3site
```

A few decisions worth explaining:

- **CloudFront in front of both the app and the API.** The browser only ever talks to one domain, so there's no CORS setup, and I get HTTPS without buying a domain. Single-page routes are rewritten by a small CloudFront Function instead of the usual "404 → index.html" trick, because that trick also turns real API 404s into HTML.
- **Elastic Beanstalk, single instance, no load balancer.** A load balancer alone would cost more than everything else combined. The instance only accepts traffic from CloudFront's IP ranges.
- **No AWS keys in GitHub.** The deploy workflow signs in through OpenID Connect and can only assume the role from the `main` branch.
- **Secrets live in SSM Parameter Store.** Terraform generates the database password and JWT signing key; nothing is committed.
- **A $5 budget alert** gets created along with everything else.

To deploy it yourself:

```bash
cd infra/terraform
cp terraform.tfvars.example terraform.tfvars   # set budget_email and github_repo
terraform init
terraform apply                                # RDS and CloudFront take a while to create
terraform output github_variables
```

Add each of those values as a repository variable in GitHub (Settings → Secrets and variables → Actions → Variables). After that, every push to `main` runs the tests, deploys the API, uploads the front end, and runs a quick smoke test. `terraform destroy` tears it all down.

## Things I'd do differently or add next

- The audit history is append-only by convention, not enforced in the database. A trigger or a separate write-only table would be better.
- The demo users are seeded with passwords. A real version would sign in through the organization's identity provider (SAML or OIDC), not store passwords at all.
- Budgets are per fiscal year with no carryover, and there's no notion of partial funding.
- No email notifications when something is waiting on you.
- Deploy it to AWS for real and fix whatever the first run turns up.
- The front end only has a small unit test for the status badge. The Playwright script in `demo/` is the closest thing to an end-to-end test.

## Layout

```
backend/            Spring Boot API (domain, service, web, security, ai, storage)
frontend/           Angular app
infra/terraform/    AWS infrastructure
.github/workflows/  CI and deploy
demo/               Playwright script that takes the screenshots and video
docs/               Screenshots and video
```

To retake the screenshots, start both servers and run `npm install && npm run record` in `demo/`.
