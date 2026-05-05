package com.crosskey.propertymanager.scheduler;



import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class RentBillingScheduler {

    /**
     * Runs daily at midnight to:
     * 1. Generate pending payment records for active leases
     * 2. Mark overdue payments
     * 3. Send rent due reminders
     *
     * Will be implemented in next phase with PaymentService integration
     */
    @Scheduled(cron = "0 0 0 * * ?")
    public void processDailyBilling() {
        log.debug("Daily billing job triggered - implement billing logic in PaymentService");
        // TODO: Implement in PaymentService
        // - Check all active leases
        // - If no payment exists for current billing period, create one
        // - Mark any pending payments past due date as OVERDUE
    }

    /**
     * Runs every hour to send notifications
     */
    @Scheduled(cron = "0 0 * * * ?")
    public void sendNotifications() {
        log.debug("Notification job triggered - implement in NotificationService");
        // TODO: Implement in NotificationService
        // - Send rent due reminders (configurable days before due)
        // - Send overdue alerts to tenants and admins
    }
}