package com.crosskey.propertymanager.scheduler;

import com.crosskey.propertymanager.modules.payment.service.PaymentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;

@Component
@RequiredArgsConstructor
@Slf4j
public class OverdueScheduler {

    private final PaymentService paymentService;

    @Value("${app.billing.timezone:Africa/Addis_Ababa}")
    private String timezone;

    /** Run daily at 01:00 in Addis Ababa time (after billing). */
    @Scheduled(cron = "0 0 1 * * *", zone = "${app.billing.timezone:Africa/Addis_Ababa}")
    public void markOverduePayments() {
        LocalDate today = ZonedDateTime.now(ZoneId.of(timezone)).toLocalDate();
        log.info("⏰ Overdue scheduler started for {}", today);
        int count = paymentService.markOverdue(today);
        log.info("⏰ Overdue scheduler finished: {} payments marked OVERDUE", count);
    }
}