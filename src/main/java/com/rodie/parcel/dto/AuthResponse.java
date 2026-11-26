package com.rodie.parcel.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AuthResponse {
    private String message;
    @com.fasterxml.jackson.annotation.JsonProperty("user_id")
    private Long id;
    private String token;
    private String email;
    @com.fasterxml.jackson.annotation.JsonProperty("role_id")
    private Long roleId;
    private String displayName;
    private String mobile;
    private String photoURL;
    private java.time.LocalDateTime lastLogin;
    private java.util.Map<String, String> verification;
}
