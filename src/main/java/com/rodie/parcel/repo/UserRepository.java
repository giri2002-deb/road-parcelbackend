package com.rodie.parcel.repo;

import com.rodie.parcel.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByUsername(String username);
    Boolean existsByUsername(String username);
    Optional<User> findByEmail(String email);
    Boolean existsByEmail(String email);
    Optional<User> findByMobile(String mobile);
    Boolean existsByMobile(String mobile);
    Optional<User> findByGoogleId(String googleId);
}

