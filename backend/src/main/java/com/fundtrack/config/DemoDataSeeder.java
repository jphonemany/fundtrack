package com.fundtrack.config;

import com.fundtrack.domain.*;
import com.fundtrack.repo.AppUserRepository;
import com.fundtrack.repo.ProgramRepository;
import com.fundtrack.service.RequestService;
import com.fundtrack.web.Dtos.RequestInput;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

/**
 * Loads fictional demo users, programs, and requests on an empty database so the app is
 * explorable right away. All data is made up. Disable with app.seed-demo=false.
 */
@Component
@ConditionalOnProperty(name = "app.seed-demo", havingValue = "true")
public class DemoDataSeeder implements ApplicationRunner {

    public static final String DEMO_PASSWORD = "demo1234";
    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

    private final AppUserRepository users;
    private final ProgramRepository programs;
    private final RequestService requests;
    private final PasswordEncoder encoder;

    public DemoDataSeeder(AppUserRepository users, ProgramRepository programs, RequestService requests,
                          PasswordEncoder encoder) {
        this.users = users;
        this.programs = programs;
        this.requests = requests;
        this.encoder = encoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (users.count() > 0) {
            return;
        }
        String hash = encoder.encode(DEMO_PASSWORD);
        AppUser rivera = users.save(new AppUser("arivera", hash, "Alex Rivera", Role.REQUESTER));
        AppUser chen = users.save(new AppUser("schen", hash, "Sam Chen", Role.REQUESTER));
        AppUser patel = users.save(new AppUser("jpatel", hash, "Jordan Patel", Role.APPROVER));
        users.save(new AppUser("admin", hash, "Taylor Brooks", Role.ADMIN));

        Program cloud = programs.save(new Program("CLD-27", "Enterprise Cloud Migration", 2027, money(2_500_000)));
        Program cyber = programs.save(new Program("CYB-27", "Cybersecurity Readiness", 2027, money(1_800_000)));
        Program training = programs.save(new Program("TRN-27", "Training Systems Modernization", 2027, money(1_200_000)));
        Program logistics = programs.save(new Program("LOG-27", "Logistics Data Platform", 2027, money(950_000)));

        // Approved
        FundingRequest r1 = requests.create(rivera, input("Migrate HR reporting servers to cloud", cloud, 640_000,
                "Move 14 on-premises reporting servers to managed cloud hosting before the data center lease ends "
                        + "in Q3 FY2027. Cost estimate is based on a vendor quote for migration labor and 12 months of "
                        + "hosting. Delaying creates operational risk when the lease expires."));
        requests.submit(rivera, r1.getId());
        requests.approve(patel, r1.getId(), "Fits the migration roadmap. Approved.");

        FundingRequest r2 = requests.create(chen, input("Endpoint detection licenses", cyber, 420_000,
                "Renew endpoint detection and response licenses for 3,200 workstations. Pricing is from the current "
                        + "vendor contract. A lapse would leave workstations without monitoring and fail the "
                        + "compliance audit scheduled for FY2027 Q2."));
        requests.submit(chen, r2.getId());
        requests.approve(patel, r2.getId(), null);

        // Awaiting review
        FundingRequest r3 = requests.create(rivera, input("Simulation lab hardware refresh", training, 310_000,
                "Replace 40 simulation workstations that are past end of life. Labor and hardware estimate from two "
                        + "vendor quotes. Needed by Q2 so spring training classes are not cancelled, which would "
                        + "affect readiness for incoming staff."));
        requests.submit(rivera, r3.getId());

        FundingRequest r4 = requests.create(chen, input("Supply chain dashboard pilot", logistics, 185_000,
                "Build a pilot dashboard that combines warehouse and transport data so planners can see stock "
                        + "levels in one place."));
        requests.submit(chen, r4.getId());

        FundingRequest r5 = requests.create(rivera, input("Zero trust network assessment", cyber, 275_000,
                "Independent assessment of network segmentation and identity controls ahead of the zero trust "
                        + "deadline in FY2027. Cost is an estimate from a contractor rate card for 6 weeks of work. "
                        + "Findings reduce the risk of failing the mandated milestone."));
        requests.submit(rivera, r5.getId());

        // Returned for changes
        FundingRequest r6 = requests.create(chen, input("Learning management system upgrade", training, 220_000,
                "Upgrade the learning management system to the current supported version."));
        requests.submit(chen, r6.getId());
        requests.returnForChanges(patel, r6.getId(),
                "Please add the vendor quote and what breaks if we stay on the current version.");

        // Rejected
        FundingRequest r7 = requests.create(rivera, input("Conference travel for cloud summit", cloud, 48_000,
                "Send 12 staff to an industry cloud conference in March to learn about new hosting options and "
                        + "network with vendors. Cost estimate covers airfare, hotel, and registration."));
        requests.submit(rivera, r7.getId());
        requests.reject(patel, r7.getId(), "Travel is funded from the training budget, not program funds.");

        // Draft
        requests.create(chen, input("Data catalog licenses", logistics, 96_000,
                "Licenses for a data catalog so analysts can find approved datasets. Pricing from vendor quote."));

        log.info("Loaded demo data: 4 users (password '{}'), 4 programs, 8 requests", DEMO_PASSWORD);
    }

    private static RequestInput input(String title, Program p, long amount, String justification) {
        return new RequestInput(title, p.getId(), money(amount), p.getFiscalYear(), justification);
    }

    private static BigDecimal money(long dollars) {
        return BigDecimal.valueOf(dollars).setScale(2);
    }
}
