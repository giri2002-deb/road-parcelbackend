package com.rodie.parcel.service;

import com.rodie.parcel.dto.TravelerApplicationRequest;
import com.rodie.parcel.dto.TravelerDocumentRequest;
import com.rodie.parcel.entity.TravelerApplication;
import com.rodie.parcel.entity.TravelerDocument;
import com.rodie.parcel.entity.User;
import com.rodie.parcel.repo.TravelerApplicationRepository;
import com.rodie.parcel.repo.TravelerDocumentRepository;
import com.rodie.parcel.repo.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class TravelerService {

    private final TravelerApplicationRepository applicationRepository;
    private final TravelerDocumentRepository documentRepository;
    private final UserRepository userRepository;

    @Transactional
    public TravelerApplication submitApplication(String username, TravelerApplicationRequest request) {
        User user = userRepository.findByEmail(username)
                .orElseGet(() -> userRepository.findByMobile(username)
                .orElseThrow(() -> new IllegalArgumentException("User not found: " + username)));

        Optional<TravelerApplication> existingApp = applicationRepository.findByUserId(user.getId());
        if (existingApp.isPresent()) {
            if ("PENDING".equals(existingApp.get().getStatus()) || "UNDER_REVIEW".equals(existingApp.get().getStatus())) {
                throw new IllegalArgumentException("An application is already pending or under review.");
            }
            if ("APPROVED".equals(existingApp.get().getStatus())) {
                throw new IllegalArgumentException("Traveler application is already approved.");
            }
            // If REJECTED, they can apply again, so we'll just update it or create a new one.
        }

        TravelerApplication application = existingApp.orElse(new TravelerApplication());
        application.setUser(user);
        application.setStatus("PENDING");
        application.setSubmittedAt(java.time.LocalDateTime.now());
        application.setRejectionReason(null);
        applicationRepository.save(application);

        if (request.getDocuments() != null) {
            for (TravelerDocumentRequest docReq : request.getDocuments()) {
                TravelerDocument doc = new TravelerDocument();
                doc.setUser(user);
                doc.setDocumentType(docReq.getDocumentType());
                doc.setDocumentNumber(docReq.getDocumentNumber());
                doc.setDocumentUrl(docReq.getDocumentUrl());
                doc.setVerificationStatus("PENDING");
                documentRepository.save(doc);
            }
        }

        return application;
    }

    public TravelerApplication getApplication(String username) {
        User user = userRepository.findByEmail(username)
                .orElseGet(() -> userRepository.findByMobile(username)
                .orElseThrow(() -> new IllegalArgumentException("User not found: " + username)));

        return applicationRepository.findByUserId(user.getId())
                .orElseThrow(() -> new IllegalArgumentException("Application not found"));
    }

    public List<TravelerDocument> getDocuments(String username) {
        User user = userRepository.findByEmail(username)
                .orElseGet(() -> userRepository.findByMobile(username)
                .orElseThrow(() -> new IllegalArgumentException("User not found: " + username)));
        return documentRepository.findByUserId(user.getId());
    }
}
