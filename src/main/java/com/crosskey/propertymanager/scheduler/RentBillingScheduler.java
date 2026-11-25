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
public class RentBillingScheduler {

    private final PaymentService paymentService;

    @Value("${app.billing.timezone:Africa/Addis_Ababa}")
    private String timezone;

    /** Run daily at 00:00 in Addis Ababa time. */
    @Scheduled(cron = "0 0 0 * * *", zone = "${app.billing.timezone:Africa/Addis_Ababa}")
    public void processDailyBilling() {
        LocalDate today = ZonedDateTime.now(ZoneId.of(timezone)).toLocalDate();
        log.info("🏦 Billing scheduler started for {}", today);
        int created = paymentService.generateMonthlyBills(today);
        log.info("🏦 Billing scheduler finished: {} payments created", created);
    }
}