package com.rodie.parcel.service;

import com.rodie.parcel.dto.RoleRequest;
import com.rodie.parcel.entity.Permission;
import com.rodie.parcel.entity.Role;
import com.rodie.parcel.entity.User;
import com.rodie.parcel.repo.PermissionRepository;
import com.rodie.parcel.repo.RoleRepository;
import com.rodie.parcel.repo.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class RolePermissionService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PermissionRepository permissionRepository;

    @Transactional
    public Role createRole(RoleRequest request) {
        String name = request.getName().toUpperCase();
        if (!name.startsWith("ROLE_")) {
            name = "ROLE_" + name;
        }
        if (roleRepository.findByName(name).isPresent()) {
            throw new IllegalArgumentException("Role already exists: " + name);
        }

        Set<Permission> permissions = new HashSet<>();
        if (request.getPermissions() != null) {
            for (String permName : request.getPermissions()) {
                String cleanName = permName.toUpperCase();
                Permission permission = permissionRepository.findByName(cleanName)
                        .orElseGet(() -> permissionRepository.save(Permission.builder().name(cleanName).build()));
                permissions.add(permission);
            }
        }

        Role role = Role.builder()
                .name(name)
                .permissions(permissions)
                .build();

        return roleRepository.save(role);
    }

    @Transactional
    public User assignRoleToUser(String username, String roleName) {
        User user = userRepository.findByEmail(username)
                .orElseGet(() -> userRepository.findByMobile(username)
                .orElseThrow(() -> new IllegalArgumentException("User not found: " + username)));
        
        String targetRole = roleName.toUpperCase();
        if (!targetRole.startsWith("ROLE_")) {
            targetRole = "ROLE_" + targetRole;
        }

        Role role = roleRepository.findByName(targetRole)
                .orElseThrow(() -> new IllegalArgumentException("Role not found: " + roleName));

        if (user.getUserRoles() == null) {
            user.setUserRoles(new HashSet<>());
        }
        boolean hasRole = user.getUserRoles().stream().anyMatch(ur -> ur.getRole().getName().equals(role.getName()));
        if (!hasRole) {
            user.getUserRoles().add(com.rodie.parcel.entity.UserRole.builder()
                .user(user)
                .role(role)
                .status("APPROVED")
                .approvedAt(java.time.LocalDateTime.now())
                .build());
        }
        return userRepository.save(user);
    }

    public List<Role> getAllRoles() {
        return roleRepository.findAll();
    }
}
