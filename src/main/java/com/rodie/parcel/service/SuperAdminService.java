package com.rodie.parcel.service;

import com.rodie.parcel.dto.AdminUserResponse;
import com.rodie.parcel.dto.SignupRequest;
import com.rodie.parcel.entity.Role;
import com.rodie.parcel.entity.User;
import com.rodie.parcel.entity.UserRole;
import com.rodie.parcel.repo.RoleRepository;
import com.rodie.parcel.repo.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SuperAdminService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;

    @Transactional(readOnly = true)
    public Map<String, Object> getStats() {
        List<User> users = userRepository.findAll();
        
        long totalUsers = users.size();
        long totalAdmins = users.stream()
            .filter(user -> user.getRoles().stream().anyMatch(role -> "ADMIN".equalsIgnoreCase(role.getName()) || "SUPER_ADMIN".equalsIgnoreCase(role.getName())))
            .count();
        long activeUsers = users.stream().filter(User::getIsActive).count();
        
        return Map.of(
            "totalUsers", totalUsers,
            "totalAdmins", totalAdmins,
            "activeUsers", activeUsers
        );
    }

    @Transactional(readOnly = true)
    public org.springframework.data.domain.Page<AdminUserResponse> getAllUsers(org.springframework.data.domain.Pageable pageable) {
        return userRepository.findAll(pageable).map(this::mapToAdminUserResponse);
    }

    @Transactional(readOnly = true)
    public org.springframework.data.domain.Page<AdminUserResponse> getAllAdmins(org.springframework.data.domain.Pageable pageable) {
        // Simple logic for memory-based filtering for admins (not optimal for huge datasets but works for small admin list)
        // Ideally we would query the database directly
        List<User> admins = userRepository.findAll().stream()
                .filter(u -> u.getRoles().stream().anyMatch(r -> "ADMIN".equals(r.getName()) || "SUPER_ADMIN".equals(r.getName())))
                .collect(Collectors.toList());
                
        int start = (int) pageable.getOffset();
        int end = Math.min((start + pageable.getPageSize()), admins.size());
        List<AdminUserResponse> content = admins.subList(start, end).stream()
                .map(this::mapToAdminUserResponse)
                .collect(Collectors.toList());
                
        return new org.springframework.data.domain.PageImpl<>(content, pageable, admins.size());
    }

    @Transactional
    public User createAdmin(SignupRequest request) {
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new IllegalArgumentException("Email already exists");
        }

        Role adminRole = roleRepository.findByName("ADMIN")
                .orElseThrow(() -> new RuntimeException("ADMIN role not found"));

        User newAdmin = User.builder()
                .email(request.getEmail())
                .username(request.getEmail())
                .displayName(request.getName() != null ? request.getName() : "New Admin")
                .mobile(request.getPhone())
                .password(passwordEncoder.encode(request.getPassword()))
                .emailVerifiedStatus("verified")
                .mobileVerifiedStatus("verified")
                .isActive(true)
                .build();

        Set<UserRole> roles = new HashSet<>();
        roles.add(UserRole.builder()
                .user(newAdmin)
                .role(adminRole)
                .status("APPROVED")
                .approvedAt(LocalDateTime.now())
                .build());
        
        newAdmin.setUserRoles(roles);
        return userRepository.save(newAdmin);
    }

    @Transactional
    public User updateUserRole(Long userId, String roleName, String status) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
        Role role = roleRepository.findByName(roleName)
                .orElseThrow(() -> new IllegalArgumentException("Role not found"));

        java.util.Optional<UserRole> existingRole = user.getUserRoles().stream()
                .filter(ur -> ur.getRole().getName().equalsIgnoreCase(roleName))
                .findFirst();

        if (existingRole.isPresent()) {
            existingRole.get().setStatus(status.toUpperCase());
            if ("APPROVED".equalsIgnoreCase(status)) {
                existingRole.get().setApprovedAt(LocalDateTime.now());
            }
        } else {
            UserRole newRole = UserRole.builder()
                    .user(user)
                    .role(role)
                    .status(status.toUpperCase())
                    .build();
            if ("APPROVED".equalsIgnoreCase(status)) {
                newRole.setApprovedAt(LocalDateTime.now());
            }
            user.getUserRoles().add(newRole);
        }

        return userRepository.save(user);
    }

    @Transactional
    public User updateUserStatus(Long userId, Boolean isActive) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
        
        // Prevent disabling Super Admin
        if (user.getRoles().stream().anyMatch(r -> "SUPER_ADMIN".equals(r.getName())) && !isActive) {
            throw new IllegalArgumentException("Cannot deactivate a SUPER_ADMIN account");
        }
        
        user.setIsActive(isActive);
        return userRepository.save(user);
    }

    private AdminUserResponse mapToAdminUserResponse(User user) {
        return AdminUserResponse.builder()
                .id(user.getId())
                .username(user.getUsername())
                .email(user.getEmail())
                .mobile(user.getMobile())
                .roles(user.getRoles().stream().map(Role::getName).collect(Collectors.toList()))
                .verification(user.getVerification())
                .isActive(user.getIsActive())
                .build();
    }
}
