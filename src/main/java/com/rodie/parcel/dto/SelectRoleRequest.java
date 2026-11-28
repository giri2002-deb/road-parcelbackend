package com.rodie.parcel.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SelectRoleRequest {

    @JsonAlias({"role_id"})
    private Long roleId;

    private String role;
}
