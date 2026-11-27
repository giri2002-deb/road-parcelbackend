package com.rodie.parcel.service;

import com.rodie.parcel.dto.TravelerApplicationRequest;
import com.rodie.parcel.dto.TravelerVerificationRequest;
import com.rodie.parcel.dto.VerificationResponse;
import com.rodie.parcel.entity.TravelerDocument;
import com.rodie.parcel.entity.User;
import com.rodie.parcel.repo.TravelerDocumentRepository;
import com.rodie.parcel.repo.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class TravelerService {

    private final VerificationService verificationService;
    private final TravelerDocumentRepository documentRepository;
    private final UserRepository userRepository;

    @Transactional
    public VerificationResponse submitApplication(String username, TravelerApplicationRequest request) {
        TravelerVerificationRequest verificationRequest = TravelerVerificationRequest.builder()
                .documents(request.getDocuments())
                .build();
        return verificationService.submitVerification(username, verificationRequest);
    }

    @Transactional(readOnly = true)
    public VerificationResponse getApplication(String username) {
        return verificationService.getMyVerification(username);
    }

    @Transactional(readOnly = true)
    public List<TravelerDocument> getDocuments(String username) {
        User user = userRepository.findByEmail(username)
                .orElseGet(() -> userRepository.findByMobile(username)
                .orElseThrow(() -> new IllegalArgumentException("User not found: " + username)));
        return documentRepository.findByUserId(user.getId());
    }
}
