package com.rodie.parcel.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.*;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserResponse {
    private String message;
    private Long id;
    private String username;
    private String email;
    private String displayName;
    private String mobile;
    private String photoURL;
    @JsonProperty("base_location")
    private String baseLocation;
    private String emailVerifiedStatus;
    private String mobileVerifiedStatus;
    private Boolean travelerVerified;
    private String travelerVerificationStatus;
    private List<String> roles;
}
