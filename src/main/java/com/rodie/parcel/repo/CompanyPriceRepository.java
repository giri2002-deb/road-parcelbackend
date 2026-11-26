package com.rodie.parcel.repo;

import com.rodie.parcel.entity.CompanyPrice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface CompanyPriceRepository extends JpaRepository<CompanyPrice, Long> {
    Optional<CompanyPrice> findFirstByIsActiveTrueOrderByIdDesc();
}
