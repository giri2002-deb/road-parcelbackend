package com.rodie.parcel.service;

import com.rodie.parcel.dto.ParcelResponse;
import com.rodie.parcel.repo.ParcelRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ReceiverService {

    private final ParcelRepository parcelRepository;
    private final ParcelService parcelService;

    @Transactional(readOnly = true)
    public List<ParcelResponse> getReceiverParcels(String mobile) {
        return parcelRepository.findByReceiverMobile(mobile).stream()
                .map(parcelService::mapToResponse)
                .collect(Collectors.toList());
    }
}
