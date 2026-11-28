package com.rodie.parcel.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AuthResponse {
    private String message;
    @JsonProperty("user_id")
    private Long id;
    private String token;
    private String email;
    @JsonProperty("role_id")
    private Long roleId;
    private String role;
    private List<String> roles;
    private String displayName;
    private String mobile;
    private String photoURL;
    private String authProvider;
    private Boolean newUser;
    private Boolean requiresRoleSelection;
    private Boolean travelerVerified;
    private String travelerVerificationStatus;
    private LocalDateTime lastLogin;
    private Map<String, String> verification;
}
