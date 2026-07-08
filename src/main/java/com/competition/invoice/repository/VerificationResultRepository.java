package com.competition.invoice.repository;

import com.competition.invoice.entity.VerificationResult;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface VerificationResultRepository extends JpaRepository<VerificationResult, Long> {

    Optional<VerificationResult> findByInvoiceRequestId(Long invoiceRequestId);
}
