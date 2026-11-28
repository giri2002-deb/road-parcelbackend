package com.rodie.parcel.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Configurable thresholds and external routing settings for route-based geolocation parcel matching.
 */
@Configuration
@ConfigurationProperties(prefix = "route.matching")
@Getter
@Setter
public class RouteMatchingProperties {

    private double defaultCorridorRadiusKm = 5.0;
    private double maxCorridorRadiusKm = 20.0;
    private double defaultPickupRadiusKm = 10.0;
    private double defaultDeliveryRadiusKm = 10.0;
    private double maxDetourDistanceKm = 20.0;
    private double directionToleranceKm = 2.0;
    private String osrmBaseUrl = "https://router.project-osrm.org";
    private String preferredCountry = "India";
    private boolean excludeExpiredParcels = true;
}
