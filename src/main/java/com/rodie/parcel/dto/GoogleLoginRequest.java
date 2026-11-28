package com.rodie.parcel.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GoogleLoginRequest {

    @JsonAlias({"credential", "token", "id_token"})
    private String idToken;

    @JsonAlias({"access_token"})
    private String accessToken;

    @JsonAlias({"role_id"})
    private Long roleId;

    private String role;

    @JsonAlias({"phone"})
    private String mobile;
}
