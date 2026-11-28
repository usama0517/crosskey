package com.crosskey.propertymanager.modules.superadmin.service;

import com.crosskey.propertymanager.modules.auth.entity.Role;
import com.crosskey.propertymanager.modules.auth.entity.User;
import com.crosskey.propertymanager.modules.payment.entity.Payment;
import com.crosskey.propertymanager.modules.property.entity.Floor;
import com.crosskey.propertymanager.modules.property.entity.Mall;
import com.crosskey.propertymanager.modules.property.entity.Room;
import com.crosskey.propertymanager.modules.superadmin.dto.*;
import com.crosskey.propertymanager.repository.*;
import com.crosskey.propertymanager.shared.exception.BadRequestException;
import com.crosskey.propertymanager.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class SuperAdminService {

    private final UserRepository userRepository;
    private final MallRepository mallRepository;
    private final RoomRepository roomRepository;
    private final FloorRepository floorRepository;
    private final LeaseRepository leaseRepository;
    private final PaymentRepository paymentRepository;

    @Value("${app.billing.timezone:Africa/Addis_Ababa}")
    private String billingTimezone;

    @Value("${spring.mail.username:}")
    private String mailFromAddress;

    @Value("${app.upload.max-size-bytes:5242880}")
    private long maxReceiptSizeBytes;

    @Value("${app.upload.allowed-mime-types:image/jpeg,image/png,application/pdf}")
    private String allowedMimeTypes;

    @Value("${app.jwt.access-token-expiration:900000}")
    private long accessTokenExpiryMs;

    @Value("${app.jwt.refresh-token-expiration:604800000}")
    private long refreshTokenExpiryMs;

    // ──────────────────────────────────────────────
    // FR-028 — List owners (paginated)
    // ──────────────────────────────────────────────
    // ──────────────────────────────────────────────
// FR-028 — List owners (paginated)
// ──────────────────────────────────────────────
    @Transactional(readOnly = true)
    public List<OwnerSummary> listOwners(String status, int page, int size) {
        List<User> owners;
        if ("ACTIVE".equalsIgnoreCase(status)) {
            owners = userRepository.findByRoleAndIsActive(Role.OWNER, true);
        } else if ("SUSPENDED".equalsIgnoreCase(status)) {
            owners = userRepository.findByRoleAndIsActive(Role.OWNER, false);
        } else {
            owners = userRepository.findByRole(Role.OWNER);
        }

        int safeSize = Math.min(Math.max(size, 1), 100);
        int safePage = Math.max(page, 0);
        return owners.stream()
                .skip((long) safePage * safeSize)
                .limit(safeSize)
                .map(this::toOwnerSummary)
                .toList();
    }

    // ──────────────────────────────────────────────
    // FR-028 — Get owner details
    // ──────────────────────────────────────────────
    @Transactional(readOnly = true)
    public OwnerDetailResponse getOwnerDetails(UUID ownerId) {
        User owner = userRepository.findById(ownerId)
                .orElseThrow(() -> new ResourceNotFoundException("Owner not found"));
        if (owner.getRole() != Role.OWNER) {
            throw new BadRequestException("User is not an owner");
        }

        List<OwnerDetailResponse.MallSummary> malls = new ArrayList<>();
        for (Mall mall : mallRepository.findByOwnerId(ownerId)) {
            long roomCount = roomRepository.countByMallId(mall.getId());
            long occupied = roomRepository.countByMallIdAndStatus(mall.getId(),
                    Room.RoomStatus.OCCUPIED);
            malls.add(OwnerDetailResponse.MallSummary.builder()
                    .id(mall.getId())
                    .name(mall.getName())
                    .address(mall.getAddress())
                    .roomCount(roomCount)
                    .occupiedRooms(occupied)
                    .build());
        }

        List<OwnerDetailResponse.StaffSummary> staff = new ArrayList<>();
        for (User s : userRepository.findByOwnerId(ownerId)) {
            staff.add(OwnerDetailResponse.StaffSummary.builder()
                    .id(s.getId())
                    .email(s.getEmail())
                    .fullName(s.getFullName())
                    .role(s.getRole().name())
                    .isActive(s.isActive())
                    .build());
        }

        return OwnerDetailResponse.builder()
                .id(owner.getId())
                .email(owner.getEmail())
                .phone(owner.getPhone())
                .fullName(owner.getFullName())
                .authProvider(owner.getAuthProvider())
                .isActive(owner.isActive())
                .isVerified(owner.isVerified())
                .createdAt(owner.getCreatedAt())
                .malls(malls)
                .staff(staff)
                .build();
    }

    // ──────────────────────────────────────────────
    // FR-028 — Toggle owner status
    // ──────────────────────────────────────────────
    @Transactional
    public OwnerSummary toggleOwnerStatus(UUID ownerId, boolean active) {
        User owner = userRepository.findById(ownerId)
                .orElseThrow(() -> new ResourceNotFoundException("Owner not found"));
        if (owner.getRole() != Role.OWNER) {
            throw new BadRequestException("User is not an owner");
        }
        owner.setActive(active);
        userRepository.save(owner);
        log.info("Owner {} status changed to {}", ownerId, active ? "ACTIVE" : "SUSPENDED");
        return toOwnerSummary(owner);
    }

    // ──────────────────────────────────────────────
    // FR-029 — Platform stats
    // ──────────────────────────────────────────────
    @Transactional(readOnly = true)
    public PlatformStatsResponse getPlatformStats() {
        long totalOwners = userRepository.countByRole(Role.OWNER);
        long activeOwners = userRepository.countByRoleAndIsActive(Role.OWNER, true);
        long suspendedOwners = totalOwners - activeOwners;
        long totalTenants = userRepository.countByRole(Role.TENANT);
        long totalStaff = userRepository.countByRole(Role.MANAGER)
                + userRepository.countByRole(Role.RECEPTIONIST);

        long totalMalls = mallRepository.count();
        long totalRooms = roomRepository.count();
        long activeLeases = leaseRepository.countByIsActiveTrue();

        BigDecimal verifiedRevenue = paymentRepository.sumVerifiedRevenue();
        BigDecimal pendingRevenue = paymentRepository.sumPendingRevenue();
        long paymentsVerified = paymentRepository.countByStatus(Payment.PaymentStatus.VERIFIED);
        long paymentsPending = paymentRepository.countByStatus(Payment.PaymentStatus.PENDING);

        return PlatformStatsResponse.builder()
                .totalOwners(totalOwners)
                .activeOwners(activeOwners)
                .suspendedOwners(suspendedOwners)
                .totalMalls(totalMalls)
                .totalRooms(totalRooms)
                .totalTenants(totalTenants)
                .totalStaff(totalStaff)
                .activeLeases(activeLeases)
                .totalVerifiedRevenue(verifiedRevenue != null ? verifiedRevenue : BigDecimal.ZERO)
                .totalPendingRevenue(pendingRevenue != null ? pendingRevenue : BigDecimal.ZERO)
                .totalPaymentsVerified(paymentsVerified)
                .totalPaymentsPending(paymentsPending)
                .build();
    }

    // ──────────────────────────────────────────────
    // FR-030 — System config (read-only for now)
    // ──────────────────────────────────────────────
    @Transactional(readOnly = true)
    public SystemConfigResponse getSystemConfig() {
        return SystemConfigResponse.builder()
                .billingTimezone(billingTimezone)
                .reminderDaysBeforeDue(3)
                .emailEnabled(mailFromAddress != null && !mailFromAddress.isBlank())
                .mailFromAddress(mailFromAddress)
                .smsEnabled(false)
                .maxReceiptSizeBytes((int) maxReceiptSizeBytes)
                .allowedMimeTypes(allowedMimeTypes)
                .loginRateLimitAttempts(5)
                .loginRateLimitWindowSeconds(900)
                .accessTokenExpiryMs((int) accessTokenExpiryMs)
                .refreshTokenExpiryMs((int) refreshTokenExpiryMs)
                .build();
    }

    // ──────────────────────────────────────────────
    // Helpers
    // ──────────────────────────────────────────────
    private OwnerSummary toOwnerSummary(User u) {
        long mallCount = mallRepository.countByOwnerId(u.getId());
        long staffCount = userRepository.findByOwnerId(u.getId()).size();
        return OwnerSummary.builder()
                .id(u.getId())
                .email(u.getEmail())
                .phone(u.getPhone())
                .fullName(u.getFullName())
                .isActive(u.isActive())
                .isVerified(u.isVerified())
                .mallCount(mallCount)
                .staffCount(staffCount)
                .createdAt(u.getCreatedAt())
                .build();
    }
}