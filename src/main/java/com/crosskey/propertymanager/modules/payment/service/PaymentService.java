package com.crosskey.propertymanager.modules.payment.service;



import com.crosskey.propertymanager.repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class PaymentService {

    private final PaymentRepository paymentRepository;

    // Receipt upload logic - implement in next phase
    // Payment verification logic - implement in next phase
    // Payment rejection logic - implement in next phase
    // Billing schedule (cron job) - implement in next phase
    // Overdue detection - implement in next phase
}