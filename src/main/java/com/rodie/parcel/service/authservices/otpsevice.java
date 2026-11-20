package com.rodie.parcel.service.authservices;

import com.rodie.parcel.entity.Otp;
import com.rodie.parcel.repo.OtpRepository;
import com.rodie.parcel.repo.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.util.FileCopyUtils;
import java.nio.charset.StandardCharsets;
import jakarta.mail.internet.MimeMessage;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Random;

@Service
@RequiredArgsConstructor
@Slf4j
public class otpsevice {

    private final JavaMailSender mailSender;
    private final UserRepository userRepository;
    private final OtpRepository otpRepository;

    private String generateOtp() {
        Random random = new Random();
        int number = 100000 + random.nextInt(900000);
        return String.valueOf(number);
    }

    private String loadEmailTemplate(String otp) {
        try {
            ClassPathResource resource = new ClassPathResource("templates/EmailTemplate.html");
            byte[] bdata = FileCopyUtils.copyToByteArray(resource.getInputStream());
            String template = new String(bdata, StandardCharsets.UTF_8);
            return template.replace("{{OTP}}", otp);
        } catch (Exception e) {
            log.error("Failed to load email template", e);
            return "Your Road Parcel verification OTP is: " + otp;
        }
    }

    public void sendHtmlEmail(String to, String subject, String htmlBody) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(htmlBody, true);
            mailSender.send(message);
        } catch (Exception e) {
            log.error("Failed to send HTML email to {}", to, e);
            throw new RuntimeException("Failed to send verification email. " + e.getMessage(), e);
        }
    }

    @Transactional
    public void sendEmailOtp(String email) {
        if (userRepository.existsByEmail(email)) {
            throw new IllegalArgumentException("Email is already registered");
        }
        String otp = generateOtp();
        LocalDateTime expiryTime = LocalDateTime.now().plusMinutes(5);

        // Save in DB
        otpRepository.deleteByEmailOrMobile(email);
        otpRepository.save(Otp.builder()
                .emailOrMobile(email)
                .otpCode(otp)
                .otpType("EMAIL_VERIFICATION")
                .expiresAt(expiryTime)
                .build());

        String subject = "Roadia - OTP Verification";
        String htmlBody = loadEmailTemplate(otp);

        try {
            sendHtmlEmail(email, subject, htmlBody);
            log.info("Email OTP sent successfully to: {}", email);
        } catch (Exception e) {
            log.error("SMTP Mail Authentication / Connection failed for {}", email, e);
            throw new IllegalArgumentException("Failed to send verification email. Error details: " + e.getMessage());
        }
    }

    @Transactional
    public boolean verifyEmailOtp(String email, String code) {
        if (code == null || code.length() != 6) {
            throw new IllegalArgumentException("OTP must be 6 digits");
        }

        Otp otpRecord = otpRepository.findFirstByEmailOrMobileAndOtpTypeOrderByCreatedAtDesc(email, "EMAIL_VERIFICATION")
                .orElseThrow(() -> new IllegalArgumentException("Invalid OTP"));

        if (otpRecord.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException("OTP has expired");
        }
        if (!otpRecord.getOtpCode().equals(code)) {
            throw new IllegalArgumentException("Invalid OTP");
        }

        // Update user verification status if user exists
        userRepository.findByEmail(email).ifPresent(user -> {
            user.setEmailVerifiedStatus("verified");
            userRepository.save(user);
        });

        otpRepository.delete(otpRecord);
        return true;
    }

    @Transactional
    public String sendMobileOtp(String mobile) {
        if (userRepository.existsByMobile(mobile)) {
            throw new IllegalArgumentException("Mobile number is already registered");
        }
        String otp = generateOtp();
        LocalDateTime expiryTime = LocalDateTime.now().plusMinutes(5);

        // Store OTP in DB
        otpRepository.deleteByEmailOrMobile(mobile);
        otpRepository.save(Otp.builder()
                .emailOrMobile(mobile)
                .otpCode(otp)
                .otpType("PHONE_VERIFICATION")
                .expiresAt(expiryTime)
                .build());

        log.info("[SMS SERVICE] Sending OTP {} to mobile number: {}", otp, mobile);
        System.out.println("[SMS SERVICE] OTP Code for mobile " + mobile + " is: " + otp);

        return otp;
    }

    @Transactional
    public boolean verifyMobileOtp(String mobile, String code) {
        if (code == null || code.length() != 6) {
            throw new IllegalArgumentException("OTP must be 6 digits");
        }

        Otp otpRecord = otpRepository.findFirstByEmailOrMobileAndOtpTypeOrderByCreatedAtDesc(mobile, "PHONE_VERIFICATION")
                .orElseThrow(() -> new IllegalArgumentException("Invalid OTP"));

        if (otpRecord.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException("OTP has expired");
        }
        if (!otpRecord.getOtpCode().equals(code)) {
            throw new IllegalArgumentException("Invalid OTP");
        }

        // Update user verification status if user exists
        userRepository.findByMobile(mobile).ifPresent(user -> {
            user.setMobileVerifiedStatus("verified");
            userRepository.save(user);
        });

        otpRepository.delete(otpRecord);
        return true;
    }

    @Transactional
    public String sendOtpForForgotPassword(String emailOrMobile) {
        boolean isEmail = emailOrMobile.contains("@");

        boolean exists = isEmail ? userRepository.existsByEmail(emailOrMobile) : userRepository.existsByMobile(emailOrMobile);
        if (!exists) {
            throw new IllegalArgumentException((isEmail ? "Email" : "Mobile number") + " is not registered");
        }

        String otp = generateOtp();
        LocalDateTime expiryTime = LocalDateTime.now().plusMinutes(5);

        otpRepository.deleteByEmailOrMobile(emailOrMobile);
        otpRepository.save(Otp.builder()
                .emailOrMobile(emailOrMobile)
                .otpCode(otp)
                .otpType("PASSWORD_RESET")
                .expiresAt(expiryTime)
                .build());

        if (isEmail) {
            String subject = "Roadia - Forgot Password Verification";
            String htmlBody = loadEmailTemplate(otp);
            try {
                sendHtmlEmail(emailOrMobile, subject, htmlBody);
                log.info("Forgot password email OTP sent successfully to: {}", emailOrMobile);
            } catch (Exception e) {
                log.error("SMTP Mail Authentication / Connection failed for {}", emailOrMobile, e);
                throw new IllegalArgumentException("Failed to send verification email. " + e.getMessage());
            }
        } else {
            log.info("[SMS SERVICE] Sending Forgot password OTP {} to mobile number: {}", otp, emailOrMobile);
            System.out.println("[SMS SERVICE] Forgot password OTP Code for mobile " + emailOrMobile + " is: " + otp);
        }
        return otp;
    }

    @Transactional
    public boolean verifyForgotPasswordOtp(String emailOrMobile, String code) {
        if (code == null || code.length() != 6) {
            throw new IllegalArgumentException("OTP must be 6 digits");
        }

        Otp otpRecord = otpRepository.findFirstByEmailOrMobileAndOtpTypeOrderByCreatedAtDesc(emailOrMobile, "PASSWORD_RESET")
                .orElseThrow(() -> new IllegalArgumentException("Invalid OTP"));

        if (otpRecord.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException("OTP has expired");
        }
        if (!otpRecord.getOtpCode().equals(code)) {
            throw new IllegalArgumentException("Invalid OTP");
        }

        otpRepository.delete(otpRecord);
        return true;
    }

    @Transactional
    public void clearOtp(String target) {
        otpRepository.deleteByEmailOrMobile(target);
    }
}
