package com.rodie.parcel.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UpdateProfileImageRequest {

    @NotBlank(message = "img URL is required")
    private String imageurl;
}
