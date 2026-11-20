package com.rodie.parcel.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;
import java.util.List;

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
    private List<String> roles;
    private String role;
    private String displayName;
    private String mobile;
    private String photoURL;
    private java.time.LocalDateTime lastLogin;
    private java.util.Map<String, String> verification;
}
