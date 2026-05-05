package com.crosskey.propertymanager.modules.notification.service;



import com.crosskey.propertymanager.repository.NotificationRepository;
import com.crosskey.propertymanager.repository.AnnouncementRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final AnnouncementRepository announcementRepository;

    // Create notification (in-app) - implement in next phase
    // Send SMS notification - implement in next phase
    // Send email notification - implement in next phase
    // Announcement broadcasting - implement in next phase
    // Mark read logic - implement in next phase
}