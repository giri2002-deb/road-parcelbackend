package com.rodie.parcel.dto;

import io.jsonwebtoken.security.Message;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateParcelRequest {

    @NotBlank(message = "Pickup region is required")
    private String pickupRegion;

    @NotBlank(message = "Pickup address is required")
    private String pickupAddress;

    @NotBlank(message = "Delivery region is required")
    private String deliveryRegion;

    @NotBlank(message = "Delivery address is required")
    private String deliveryAddress;

    @NotBlank(message = "Receiver name is required")
    private String receiverName;

    @NotBlank(message = "Receiver mobile is required")
    private String receiverMobile;

    @NotBlank(message = "Package type is required")
    private String packageType;

    @NotNull(message = "Weight is required")
    private Double weight;

    private String description;

    @NotBlank(message = "Delivery date is required")
    private String deliveryDate; // "2026-08-28"

    private String pickupDate; // optional "2026-08-27"

    private String title;

    private String size;

    private Double pickupLat;

    private Double pickupLng;

    private Double destinationLat;

    private Double destinationLng;

    private String price;




}
