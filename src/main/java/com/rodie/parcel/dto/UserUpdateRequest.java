package com.rodie.parcel.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserUpdateRequest {
    @NotNull(message = "User ID is required")
    private Long userId;
    private String username;
    private String displayName;
    private String mobile;
    private String email;
    private String photoURL;
    @JsonAlias("base_location")
    private String baseLocation;
}
