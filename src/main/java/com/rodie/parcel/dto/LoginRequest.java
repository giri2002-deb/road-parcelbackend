package com.rodie.parcel.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LoginRequest {
    @NotBlank(message = "Email or mobile is required")
    private String emailOrMobile;
    @NotBlank(message = "Password is required")
    private String password;
}
