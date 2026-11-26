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

        // 1. Load role names from the UserRole join table (e.g. ROLE_SENDER, ROLE_TRAVELER)
        Set<UserRole> userRoles = user.getUserRoles();
        if (userRoles != null && !userRoles.isEmpty()) {
            for (UserRole ur : userRoles) {
                if (ur.getRole() != null && ur.getRole().getName() != null) {
                    authorities.add(new SimpleGrantedAuthority("ROLE_" + ur.getRole().getName().toUpperCase()));
                }
            }
        }

        // 2. Fallback: if no userRoles, resolve the role name from roleId
        if (authorities.isEmpty() && user.getRoleId() != null) {
            roleRepository.findById(user.getRoleId()).ifPresent(role ->
                authorities.add(new SimpleGrantedAuthority("ROLE_" + role.getName().toUpperCase()))
            );
        }

        return new org.springframework.security.core.userdetails.User(
                user.getEmail(),
                user.getPassword(),
                authorities
        );
    }
}
