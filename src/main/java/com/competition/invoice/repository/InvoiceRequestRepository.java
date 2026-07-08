package com.competition.invoice.repository;

import com.competition.invoice.entity.InvoiceRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface InvoiceRequestRepository extends JpaRepository<InvoiceRequest, Long> {

    List<InvoiceRequest> findByStatusOrderByCreatedAtDesc(InvoiceRequest.Status status);

    List<InvoiceRequest> findAllByOrderByCreatedAtDesc();
}
