package com.rodie.parcel.config;

import com.rodie.parcel.entity.Agency;
import com.rodie.parcel.entity.Region;
import com.rodie.parcel.entity.Role;
import com.rodie.parcel.entity.User;
import com.rodie.parcel.repo.AgencyRepository;
import com.rodie.parcel.repo.RegionRepository;
import com.rodie.parcel.repo.RoleRepository;
import com.rodie.parcel.repo.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

@Component
@RequiredArgsConstructor
@Slf4j
public class DataInitializer implements CommandLineRunner {

    private final RoleRepository roleRepository;
    private final RegionRepository regionRepository;
    private final AgencyRepository agencyRepository;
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
                    .build();

            Set<com.rodie.parcel.entity.UserRole> adminRoles = new HashSet<>();
            for (Role role : Arrays.asList(adminRole, senderRole, travelerRole)) {
                adminRoles.add(com.rodie.parcel.entity.UserRole.builder()
                        .user(admin)
                        .role(role)
                        .status("APPROVED")
                        .approvedAt(java.time.LocalDateTime.now())
                        .build());
            }
            admin.setUserRoles(adminRoles);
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
                    .build();

            Set<com.rodie.parcel.entity.UserRole> superAdminRoles = new HashSet<>();
            for (Role role : Arrays.asList(superAdminRole, adminRole, senderRole, travelerRole)) {
                superAdminRoles.add(com.rodie.parcel.entity.UserRole.builder()
                        .user(superAdmin)
                        .role(role)
                        .status("APPROVED")
                        .approvedAt(java.time.LocalDateTime.now())
                        .build());
            }
            superAdmin.setUserRoles(superAdminRoles);
            userRepository.save(superAdmin);
            log.info("Seeded default Super Admin User: superadmin@roadparcel.com / SuperAdmin@123");
        }

        log.info("Database seeding completed.");
    }
}
