package com.rodie.parcel.config;

import com.rodie.parcel.entity.Agency;
import com.rodie.parcel.entity.CompanyPrice;
import com.rodie.parcel.entity.Region;
import com.rodie.parcel.entity.Role;
import com.rodie.parcel.entity.User;
import com.rodie.parcel.repo.AgencyRepository;
import com.rodie.parcel.repo.CompanyPriceRepository;
import com.rodie.parcel.repo.RegionRepository;
import com.rodie.parcel.repo.RoleRepository;
import com.rodie.parcel.repo.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class DataInitializer implements CommandLineRunner {

    private final RoleRepository roleRepository;
    private final RegionRepository regionRepository;
    private final AgencyRepository agencyRepository;
    private final CompanyPriceRepository companyPriceRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(String... args) throws Exception {
        log.info("Starting database seeding...");

        Role senderRole = roleRepository.findByName("SENDER")
                .orElseGet(() -> roleRepository.save(Role.builder().name("SENDER").build()));

        Role travelerRole = roleRepository.findByName("TRAVELER")
                .orElseGet(() -> roleRepository.save(Role.builder().name("TRAVELER").build()));

        Role adminRole = roleRepository.findByName("ADMIN")
                .orElseGet(() -> roleRepository.save(Role.builder().name("ADMIN").build()));

        Role superAdminRole = roleRepository.findByName("SUPER_ADMIN")
                .orElseGet(() -> roleRepository.save(Role.builder().name("SUPER_ADMIN").build()));

        if (!regionRepository.existsById("REGION-001")) {
            regionRepository.save(Region.builder().id("REGION-001").name("Salem").build());
            log.info("Seeded region REGION-001 (Salem)");
        }
        if (!regionRepository.existsById("REGION-002")) {
            regionRepository.save(Region.builder().id("REGION-002").name("Chennai").build());
            log.info("Seeded region REGION-002 (Chennai)");
        }
        if (!regionRepository.existsById("SALEM")) {
            regionRepository.save(Region.builder().id("SALEM").name("Salem").build());
            log.info("Seeded region SALEM (Salem)");
        }
        if (!regionRepository.existsById("CHENNAI")) {
            regionRepository.save(Region.builder().id("CHENNAI").name("Chennai").build());
            log.info("Seeded region CHENNAI (Chennai)");
        }

        if (agencyRepository.findAll().isEmpty()) {
            agencyRepository.save(Agency.builder()
                    .name("Salem Express Agency")
                    .email("contact@salemexpress.com")
                    .phone("9876543211")
                    .address("Salem Main Road")
                    .build());
            log.info("Seeded default agency");
        }

        if (!userRepository.existsByEmail("admin@roadparcel.com")) {
            User admin = User.builder()
                    .email("admin@roadparcel.com")
                    .username("admin@roadparcel.com")
                    .displayName("System Administrator")
                    .mobile("9999999999")
                    .password(passwordEncoder.encode("Admin@123"))
                    .emailVerifiedStatus("verified")
                    .mobileVerifiedStatus("verified")
                    .roleId(adminRole.getId())
                    .build();

            userRepository.save(admin);
            log.info("Seeded default Admin User: admin@roadparcel.com / Admin@123");
        }

        if (!userRepository.existsByEmail("superadmin@roadparcel.com")) {
            User superAdmin = User.builder()
                    .email("superadmin@roadparcel.com")
                    .username("superadmin@roadparcel.com")
                    .displayName("System Super Administrator")
                    .mobile("9999999998")
                    .password(passwordEncoder.encode("SuperAdmin@123"))
                    .emailVerifiedStatus("verified")
                    .mobileVerifiedStatus("verified")
                    .roleId(superAdminRole.getId())
                    .build();

            userRepository.save(superAdmin);
            log.info("Seeded default Super Admin User: superadmin@roadparcel.com / SuperAdmin@123");
        }

        if (companyPriceRepository.count() == 0) {
            companyPriceRepository.save(CompanyPrice.builder()
                    .pricePerKm(10.0)
                    .baseFare(0.0)
                    .currency("INR")
                    .isActive(true)
                    .build());
            log.info("Seeded default CompanyPrice: 10.0 INR/km");
        }

        log.info("Database seeding completed.");
    }
}
