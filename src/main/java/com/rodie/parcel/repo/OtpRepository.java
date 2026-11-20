package com.rodie.parcel.repo;

import com.rodie.parcel.entity.Otp;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Repository
public interface OtpRepository extends JpaRepository<Otp, Long> {

    @Query("SELECT o FROM Otp o WHERE o.emailOrMobile = :emailOrMobile AND o.otpType = :otpType ORDER BY o.createdAt DESC LIMIT 1")
    Optional<Otp> findFirstByEmailOrMobileAndOtpTypeOrderByCreatedAtDesc(
            @Param("emailOrMobile") String emailOrMobile,
            @Param("otpType") String otpType);

    @Modifying
    @Transactional
    @Query("DELETE FROM Otp o WHERE o.emailOrMobile = :emailOrMobile")
    void deleteByEmailOrMobile(@Param("emailOrMobile") String emailOrMobile);
}
