package com.crosskey.propertymanager.modules.staff.dto;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;

@Data
public class SubmitLeaveNoticeRequest {

    @NotNull(message = "Intended leave date is required")
    @Future(message = "Leave date must be in the future")
    private LocalDate intendedLeaveDate;

    @Size(max = 1000, message = "Reason must be under 1000 characters")
    private String reason;
}