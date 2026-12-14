package com.padmasiniAdmin.padmasiniAdmin_1.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.mongodb.repository.MongoRepository;

import com.padmasiniAdmin.padmasiniAdmin_1.model.PaymentRequest;

public interface PaymentRequestRepository extends MongoRepository<PaymentRequest, String> {

    Optional<PaymentRequest> findByPaymentLinkId(String paymentLinkId);

    Optional<PaymentRequest> findByPaymentId(String paymentId);

    List<PaymentRequest> findAllByOrderByCreatedAtDesc();
}