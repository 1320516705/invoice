package com.competition.invoice.repository;

import com.competition.invoice.entity.ContractExtraction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ContractExtractionRepository extends JpaRepository<ContractExtraction, Long> {

    Optional<ContractExtraction> findByInvoiceRequestId(Long invoiceRequestId);
}
