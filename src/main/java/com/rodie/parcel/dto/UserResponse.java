package com.rodie.parcel.dto;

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
    private String emailVerifiedStatus;
    private String mobileVerifiedStatus;
    private List<String> roles;
}
