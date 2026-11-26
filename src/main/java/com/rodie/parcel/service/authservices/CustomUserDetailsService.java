package com.rodie.parcel.service.authservices;

import com.rodie.parcel.entity.Role;
import com.rodie.parcel.entity.User;
import com.rodie.parcel.entity.UserRole;
import com.rodie.parcel.repo.RoleRepository;
import com.rodie.parcel.repo.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;

    @Override
    public UserDetails loadUserByUsername(String usernameOrEmail) throws UsernameNotFoundException {
        User user = userRepository.findByEmail(usernameOrEmail)
                .orElseGet(() -> userRepository.findByMobile(usernameOrEmail)
                .orElseThrow(() -> new UsernameNotFoundException("User not found with email or mobile: " + usernameOrEmail)));

        List<GrantedAuthority> authorities = new ArrayList<>();

        // 1. Grant authorities based on user's role_id (1=SENDER, 2=TRAVELER, 3=ADMIN, 4=SUPER_ADMIN)
        if (user.getRoleId() != null) {
            long roleId = user.getRoleId();
            authorities.add(new SimpleGrantedAuthority("ROLE_" + roleId));
            if (roleId == 1L) {
                authorities.add(new SimpleGrantedAuthority("ROLE_SENDER"));
            } else if (roleId == 2L) {
                authorities.add(new SimpleGrantedAuthority("ROLE_TRAVELER"));
            } else if (roleId == 3L) {
                authorities.add(new SimpleGrantedAuthority("ROLE_ADMIN"));
            } else if (roleId == 4L) {
                authorities.add(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN"));
            } else {
                roleRepository.findById(roleId).ifPresent(role ->
                        authorities.add(new SimpleGrantedAuthority("ROLE_" + role.getName().toUpperCase()))
                );
            }
        }

        // 2. Also load role IDs & names from the UserRole join table
        Set<UserRole> userRoles = user.getUserRoles();
        if (userRoles != null && !userRoles.isEmpty()) {
            for (UserRole ur : userRoles) {
                if (ur.getRole() != null) {
                    if (ur.getRole().getId() != null) {
                        authorities.add(new SimpleGrantedAuthority("ROLE_" + ur.getRole().getId()));
                    }
                    if (ur.getRole().getName() != null) {
                        authorities.add(new SimpleGrantedAuthority("ROLE_" + ur.getRole().getName().toUpperCase()));
                    }
                }
            }
        }

        return new org.springframework.security.core.userdetails.User(
                user.getEmail(),
                user.getPassword(),
                authorities
        );
    }
}
