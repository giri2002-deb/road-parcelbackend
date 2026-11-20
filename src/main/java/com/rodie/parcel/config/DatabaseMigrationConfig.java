package com.rodie.parcel.config;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import lombok.extern.slf4j.Slf4j;

@Configuration
@Slf4j
public class DatabaseMigrationConfig {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @PostConstruct
    public void cleanupOldConstraints() {
        try {
            log.info("Running custom database migration to clean up old constraints...");
            // Drop the old obsolete foreign key pointing to traveler_routes
            jdbcTemplate.execute("ALTER TABLE delivery_applications DROP CONSTRAINT IF EXISTS fkrm3s3lafto5ul8yutbfd9x7ot");
            log.info("Successfully dropped old fkrm3s3lafto5ul8yutbfd9x7ot constraint.");
        } catch (Exception e) {
            log.warn("Could not drop constraint (it might already be removed): {}", e.getMessage());
        }
    }
}
