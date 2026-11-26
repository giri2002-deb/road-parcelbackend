package com.rodie.parcel.service;

import com.rodie.parcel.dto.CompanyPriceRequest;
import com.rodie.parcel.dto.DistancePriceResponse;
import com.rodie.parcel.entity.CompanyPrice;
import com.rodie.parcel.repo.CompanyPriceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PricingService {

    private static final double EARTH_RADIUS_KM = 6371.0;

    private final CompanyPriceRepository companyPriceRepository;

    @Transactional(readOnly = true)
    public CompanyPrice getActiveCompanyPrice() {
        return companyPriceRepository.findFirstByIsActiveTrueOrderByIdDesc()
                .orElseGet(() -> CompanyPrice.builder()
                        .pricePerKm(10.0)
                        .baseFare(0.0)
                        .currency("INR")
                        .isActive(true)
                        .build());
    }

    @Transactional(readOnly = true)
    public List<CompanyPrice> getAllCompanyPrices() {
        return companyPriceRepository.findAll();
    }

    @Transactional
    public CompanyPrice saveCompanyPrice(CompanyPriceRequest request) {
        // Deactivate previous active pricing entries
        companyPriceRepository.findAll().forEach(existing -> {
            if (Boolean.TRUE.equals(existing.getIsActive())) {
                existing.setIsActive(false);
                companyPriceRepository.save(existing);
            }
        });

        CompanyPrice companyPrice = CompanyPrice.builder()
                .pricePerKm(request.getPricePerKm())
                .baseFare(request.getBaseFare() != null ? request.getBaseFare() : 0.0)
                .currency(request.getCurrency() != null && !request.getCurrency().isBlank()
                        ? request.getCurrency().trim().toUpperCase()
                        : "INR")
                .isActive(true)
                .build();

        return companyPriceRepository.save(companyPrice);
    }

    @Transactional(readOnly = true)
    public DistancePriceResponse calculateDistanceAndPrice(
            Double pickupLat,
            Double pickupLng,
            Double destinationLat,
            Double destinationLng) {

        if (pickupLat == null || pickupLng == null || destinationLat == null || destinationLng == null) {
            throw new IllegalArgumentException("Pickup and destination latitude/longitude are required");
        }

        double distanceKm = roundTwoDecimals(haversineKm(pickupLat, pickupLng, destinationLat, destinationLng));
        CompanyPrice pricing = getActiveCompanyPrice();

        double pricePerKm = pricing.getPricePerKm() != null ? pricing.getPricePerKm() : 10.0;
        double baseFare = pricing.getBaseFare() != null ? pricing.getBaseFare() : 0.0;
        double totalPrice = roundTwoDecimals(baseFare + (distanceKm * pricePerKm));

        return DistancePriceResponse.builder()
                .pickupLat(pickupLat)
                .pickupLng(pickupLng)
                .destinationLat(destinationLat)
                .destinationLng(destinationLng)
                .distanceKm(distanceKm)
                .distanceText(String.format("%.2f km", distanceKm))
                .pricePerKm(pricePerKm)
                .baseFare(baseFare)
                .totalPrice(totalPrice)
                .currency(pricing.getCurrency())
                .build();
    }

    public double haversineKm(double lat1, double lng1, double lat2, double lng2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);

        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);

        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return EARTH_RADIUS_KM * c;
    }

    private double roundTwoDecimals(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }
}
