package com.crosskey.propertymanager.modules.notification.dto;

import com.crosskey.propertymanager.modules.notification.entity.Announcement;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.UUID;

@Data
public class CreateAnnouncementRequest {

    @NotBlank(message = "Title is required")
    @Size(max = 200)
    private String title;

    @NotBlank(message = "Body is required")
    @Size(max = 2000)
    private String body;

    /** GENERAL (default) or PERSONAL. */
    private Announcement.Category category;

    /** Required for PERSONAL messages. */
    private UUID recipientId;
}