package com.crosskey.propertymanager.modules.property.service;


import com.crosskey.propertymanager.modules.property.dto.*;
import com.crosskey.propertymanager.modules.property.entity.Floor;
import com.crosskey.propertymanager.modules.property.entity.Mall;
import com.crosskey.propertymanager.modules.property.entity.Room;
import com.crosskey.propertymanager.modules.property.entity.Room.RoomStatus;
import com.crosskey.propertymanager.modules.staff.entity.AuditLog;
import com.crosskey.propertymanager.modules.tenant.entity.Lease;
import com.crosskey.propertymanager.repository.*;
import com.crosskey.propertymanager.shared.exception.BadRequestException;
import com.crosskey.propertymanager.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class PropertyService {

    private final MallRepository mallRepository;
    private final FloorRepository floorRepository;
    private final RoomRepository roomRepository;
    private final LeaseRepository leaseRepository;
    private final MallAssignmentRepository mallAssignmentRepository;
    private final PaymentRepository paymentRepository;
    private final AuditLogRepository auditLogRepository;

    // ==================== MALL OPERATIONS ====================

    public MallResponse createMall(UUID ownerId, MallRequest request) {
        Mall mall = Mall.builder()
                .name(request.getName())
                .address(request.getAddress())
                .longitude(request.getLongitude())
                .latitude(request.getLatitude())
                .defaultPricePerSqm(request.getDefaultPricePerSqm())
                .ownerId(ownerId)
                .build();

        mall = mallRepository.save(mall);

        // Auto-create floors if numberOfFloors provided
        if (request.getNumberOfFloors() != null && request.getNumberOfFloors() > 0) {
            for (int i = 0; i < request.getNumberOfFloors(); i++) {
                Floor floor = Floor.builder()
                        .mallId(mall.getId())
                        .name("Floor " + (i + 1))
                        .orderIndex(i + 1)
                        .pricePerSqm(mall.getDefaultPricePerSqm())
                        .build();
                floorRepository.save(floor);
            }
            log.info("Auto-created {} floors for mall: {}", request.getNumberOfFloors(), mall.getId());
        }

        audit(ownerId, "MALL_CREATED", mall.getId(), null, mall.getName());
        log.info("Mall created: {} by owner: {}", mall.getId(), ownerId);
        return mapToMallResponse(mall);
    }

    public List<MallResponse> getUserMalls(UUID userId, String role) {
        List<Mall> malls;

        if ("OWNER".equals(role)) {
            malls = mallRepository.findByOwnerId(userId);
        } else {
            // Manager/Receptionist - get assigned malls
            List<UUID> mallIds = mallAssignmentRepository.findByUserId(userId)
                    .stream()
                    .map(ma -> ma.getMallId())
                    .collect(Collectors.toList());
            malls = mallRepository.findAllById(mallIds);
        }

        return malls.stream()
                .map(this::mapToMallResponse)
                .collect(Collectors.toList());
    }

    public MallResponse getMall(UUID mallId, UUID userId, String role) {
        Mall mall = findMallById(mallId);
        validateMallAccess(mall, userId, role);
        return mapToMallResponse(mall);
    }

    public MallResponse updateMall(UUID mallId, MallRequest request, UUID userId, String role) {
        Mall mall = findMallById(mallId);
        validateMallAccess(mall, userId, role);

        mall.setName(request.getName());
        mall.setAddress(request.getAddress());
        if (request.getLongitude() != null) mall.setLongitude(request.getLongitude());
        if (request.getLatitude() != null) mall.setLatitude(request.getLatitude());

        mall = mallRepository.save(mall);
        audit(userId, "MALL_UPDATED", mall.getId(), null, mall.getName());
        return mapToMallResponse(mall);
    }

    public void deleteMall(UUID mallId, UUID userId) {
        long floorCount = floorRepository.findByMallIdOrderByOrderIndex(mallId).size();
        if (floorCount > 0) {
            throw new BadRequestException("Cannot delete mall with floors. Delete all floors first.");
        }
        Mall mall = findMallById(mallId);
        // Check for floors (rooms would cascade)

        // Only Owner can delete
        if (!mall.getOwnerId().equals(userId)) {
            throw new BadRequestException("Only the mall owner can delete this mall");
        }

        // Check for active leases
        List<Lease> activeLeases = leaseRepository.findByMallId(mallId)
                .stream()
                .filter(Lease::isActive)
                .collect(Collectors.toList());

        if (!activeLeases.isEmpty()) {
            throw new BadRequestException("Cannot delete mall with active leases. Terminate all leases first.");
        }

        String mallName = mall.getName();
        mallRepository.delete(mall);
        audit(userId, "MALL_DELETED", mallId, mallName, null);
        log.info("Mall deleted: {}", mallId);
    }

    // ==================== FLOOR OPERATIONS ====================

    public FloorResponse createFloor(UUID mallId, FloorRequest request, UUID userId, String role) {
        Mall mall = findMallById(mallId);
        validateMallAccess(mall, userId, role);

        Floor floor = Floor.builder()
                .mallId(mallId)
                .name(request.getName())
                .orderIndex(request.getOrderIndex())
                .pricePerSqm(request.getPricePerSqm()) // NEW
                .build();

        floor = floorRepository.save(floor);
        return mapToFloorResponse(floor);
    }
    @Transactional
    public List<FloorResponse> addFloorsBulk(UUID mallId, AddFloorsBulkRequest request,
                                             UUID userId, String role) {
        Mall mall = findMallById(mallId);
        validateMallAccess(mall, userId, role);

        // Determine starting order index
        int startIndex = request.getStartOrderIndex() != null
                ? request.getStartOrderIndex()
                : floorRepository.findByMallIdOrderByOrderIndex(mallId)
                .stream()
                .mapToInt(Floor::getOrderIndex)
                .max()
                .orElse(0) + 1;

        Double pricePerSqm = request.getPricePerSqm() != null
                ? request.getPricePerSqm()
                : mall.getDefaultPricePerSqm();

        List<Floor> created = new java.util.ArrayList<>();

        // Option A: explicit names
        if (request.getFloorNames() != null && !request.getFloorNames().isEmpty()) {
            if (request.getNumberOfFloors() != null) {
                throw new BadRequestException("Cannot specify both floorNames and numberOfFloors");
            }
            for (int i = 0; i < request.getFloorNames().size(); i++) {
                String name = request.getFloorNames().get(i);
                if (name == null || name.isBlank()) {
                    throw new BadRequestException("Floor name cannot be blank");
                }
                if (floorRepository.existsByMallIdAndNameIgnoreCase(mallId, name)) {
                    throw new BadRequestException("Floor already exists: " + name);
                }
                Floor floor = Floor.builder()
                        .mallId(mallId)
                        .name(name)
                        .orderIndex(startIndex + i)
                        .pricePerSqm(pricePerSqm)
                        .build();
                created.add(floorRepository.save(floor));
            }
        }
        // Option B: auto-generate
        else if (request.getNumberOfFloors() != null) {
            String prefix = request.getNamingPrefix() != null && !request.getNamingPrefix().isBlank()
                    ? request.getNamingPrefix()
                    : "Floor";
            for (int i = 0; i < request.getNumberOfFloors(); i++) {
                String name = prefix + " " + (startIndex + i);
                int suffix = 0;
                String finalName = name;
                while (floorRepository.existsByMallIdAndNameIgnoreCase(mallId, finalName)) {
                    suffix++;
                    finalName = name + " (" + suffix + ")";
                }
                Floor floor = Floor.builder()
                        .mallId(mallId)
                        .name(finalName)
                        .orderIndex(startIndex + i)
                        .pricePerSqm(pricePerSqm)
                        .build();
                created.add(floorRepository.save(floor));
            }
        } else {
            throw new BadRequestException("Provide either numberOfFloors or floorNames");
        }

        log.info("Bulk created {} floors for mall {}", created.size(), mallId);
        return created.stream().map(this::mapToFloorResponse).collect(Collectors.toList());
    }
    public List<FloorResponse> getFloors(UUID mallId, UUID userId, String role) {
        Mall mall = findMallById(mallId);
        validateMallAccess(mall, userId, role);

        return floorRepository.findByMallIdOrderByOrderIndex(mallId)
                .stream()
                .map(this::mapToFloorResponse)
                .collect(Collectors.toList());
    }

    public FloorResponse updateFloor(UUID mallId, UUID floorId, FloorRequest request, UUID userId, String role) {
        Mall mall = findMallById(mallId);
        validateMallAccess(mall, userId, role);

        Floor floor = findFloorById(floorId);
        if (!floor.getMallId().equals(mallId)) {
            throw new BadRequestException("Floor does not belong to this mall");
        }

        floor.setName(request.getName());
        floor.setOrderIndex(request.getOrderIndex());
        if (request.getPricePerSqm() != null) {
            floor.setPricePerSqm(request.getPricePerSqm());
        }
        floor = floorRepository.save(floor);
        return mapToFloorResponse(floor);
    }

    public void deleteFloor(UUID mallId, UUID floorId, UUID userId, String role) {
        Mall mall = findMallById(mallId);
        validateMallAccess(mall, userId, role);

        Floor floor = findFloorById(floorId);
        if (!floor.getMallId().equals(mallId)) {
            throw new BadRequestException("Floor does not belong to this mall");
        }

        // Check if floor has rooms with active leases
        List<Room> rooms = roomRepository.findByFloorId(floorId);
        for (Room room : rooms) {
            if (room.getStatus() == RoomStatus.OCCUPIED) {
                throw new BadRequestException("Cannot delete floor with occupied rooms");
            }
        }

        floorRepository.delete(floor);
        log.info("Floor deleted: {}", floorId);
    }

    // ==================== ROOM OPERATIONS ====================

    public RoomResponse createRoom(UUID mallId, UUID floorId, RoomRequest request, UUID userId, String role) {
        Mall mall = findMallById(mallId);
        validateMallAccess(mall, userId, role);

        Floor floor = findFloorById(floorId);
        if (!floor.getMallId().equals(mallId)) {
            throw new BadRequestException("Floor does not belong to this mall");
        }

        boolean roomExists = roomRepository.findByRoomNumberAndFloorId(request.getRoomNumber(), floorId).isPresent();
        if (roomExists) {
            throw new BadRequestException("Room number already exists on this floor");
        }

        // Calculate price: Room override → Floor price → Mall default
        Double basePrice = request.getBasePrice();
        if (basePrice == null) {
            Double pricePerSqm = floor.getPricePerSqm();
            if (pricePerSqm == null) {
                pricePerSqm = mall.getDefaultPricePerSqm();
            }
            if (pricePerSqm == null) {
                throw new BadRequestException("No price per sqm set. Set it at mall or floor level.");
            }
            basePrice = request.getAreaSqm() * pricePerSqm;
        }

        Room room = Room.builder()
                .floorId(floorId)
                .roomNumber(request.getRoomNumber())
                .areaSqm(request.getAreaSqm())
                .basePrice(basePrice)
                .status(RoomStatus.AVAILABLE)
                .build();

        room = roomRepository.save(room);
        return mapToRoomResponse(room);
    }
    public List<RoomResponse> getRoomsByMall(UUID mallId, UUID userId, String role) {
        Mall mall = findMallById(mallId);
        validateMallAccess(mall, userId, role);

        List<Room> rooms = roomRepository.findByMallId(mallId);
        return rooms.stream()
                .map(this::mapToRoomResponse)
                .collect(Collectors.toList());
    }

    public List<RoomResponse> getRoomsByFloor(UUID mallId, UUID floorId, UUID userId, String role) {
        Mall mall = findMallById(mallId);
        validateMallAccess(mall, userId, role);

        Floor floor = findFloorById(floorId);
        if (!floor.getMallId().equals(mallId)) {
            throw new BadRequestException("Floor does not belong to this mall");
        }

        return roomRepository.findByFloorId(floorId)
                .stream()
                .map(this::mapToRoomResponse)
                .collect(Collectors.toList());
    }

    public RoomResponse getRoom(UUID mallId, UUID roomId, UUID userId, String role) {
        Mall mall = findMallById(mallId);
        validateMallAccess(mall, userId, role);

        Room room = findRoomById(roomId);
        validateRoomInMall(room, mallId);
        return mapToRoomResponse(room);
    }

    public RoomResponse updateRoom(UUID mallId, UUID roomId, RoomRequest request, UUID userId, String role) {
        Mall mall = findMallById(mallId);
        validateMallAccess(mall, userId, role);

        Room room = findRoomById(roomId);
        validateRoomInMall(room, mallId);

        if (room.getStatus() == RoomStatus.OCCUPIED) {
            throw new BadRequestException("Cannot edit an occupied room");
        }

        if (request.getStatus() != null) {
            if (request.getStatus() == RoomStatus.OCCUPIED) {
                throw new BadRequestException(
                        "Occupied is lease-driven and cannot be set manually");
            }
            if (request.getStatus() == RoomStatus.MAINTENANCE
                    && leaseRepository.existsByRoomIdAndIsActiveTrue(room.getId())) {
                throw new BadRequestException("A leased room cannot be set to maintenance");
            }
            room.setStatus(request.getStatus());
        }

        room.setRoomNumber(request.getRoomNumber());
        room.setAreaSqm(request.getAreaSqm());

        Double basePrice = request.getBasePrice();
        if (basePrice == null) {
            Floor floor = findFloorById(room.getFloorId());
            Double pricePerSqm = floor.getPricePerSqm();
            if (pricePerSqm == null) {
                pricePerSqm = mall.getDefaultPricePerSqm();
            }
            basePrice = request.getAreaSqm() * pricePerSqm;
        }
        room.setBasePrice(basePrice);

        room = roomRepository.save(room);
        return mapToRoomResponse(room);
    }
    public void deleteRoom(UUID mallId, UUID roomId, UUID userId, String role) {

        Mall mall = findMallById(mallId);
        validateMallAccess(mall, userId, role);

        Room room = findRoomById(roomId);
        validateRoomInMall(room, mallId);

        if (room.getStatus() == RoomStatus.OCCUPIED) {
            throw new BadRequestException("Cannot delete an occupied room");
        }

        // Check for payment history
        List<UUID> leaseIds = leaseRepository.findByRoomId(roomId).stream()
                .map(Lease::getId)
                .collect(Collectors.toList());
        boolean hasPayments = !leaseIds.isEmpty() && paymentRepository.existsByLeaseIdIn(leaseIds);

        roomRepository.delete(room);
        log.info("Room deleted: {}", roomId);
    }

    // ==================== FINANCIAL REPORTS ====================

    public FinancialReportResponse getFinancialReport(UUID mallId, UUID userId, String role) {
        Mall mall = findMallById(mallId);
        validateMallAccess(mall, userId, role);

        long totalRooms = roomRepository.countByMallId(mallId);
        long occupiedRooms = roomRepository.countByMallIdAndStatus(mallId, RoomStatus.OCCUPIED);
        long vacantRooms = roomRepository.countByMallIdAndStatus(mallId, RoomStatus.AVAILABLE);
        long maintenanceRooms = roomRepository.countByMallIdAndStatus(mallId, RoomStatus.MAINTENANCE);

        return FinancialReportResponse.builder()
                .mallName(mall.getName())
                .totalRooms(totalRooms)
                .occupiedRooms(occupiedRooms)
                .vacantRooms(vacantRooms)
                .maintenanceRooms(maintenanceRooms)
                .occupancyRate(totalRooms > 0 ? (double) occupiedRooms / totalRooms * 100 : 0)
                .build();
    }

    // ==================== PRIVATE HELPERS ====================

    private Mall findMallById(UUID id) {
        return mallRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Mall not found: " + id));
    }

    private Floor findFloorById(UUID id) {
        return floorRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Floor not found: " + id));
    }

    private Room findRoomById(UUID id) {
        return roomRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Room not found: " + id));
    }

    private void validateMallAccess(Mall mall, UUID userId, String role) {
        if ("OWNER".equals(role)) {
            if (!mall.getOwnerId().equals(userId)) {
                throw new BadRequestException("You do not own this mall");
            }
        } else {
            // Manager/Receptionist - check assignment
            boolean assigned = mallAssignmentRepository
                    .existsByUserIdAndMallId(userId, mall.getId());
            if (!assigned) {
                throw new BadRequestException("You are not assigned to this mall");
            }
        }
    }

    private void validateRoomInMall(Room room, UUID mallId) {
        Floor floor = findFloorById(room.getFloorId());
        if (!floor.getMallId().equals(mallId)) {
            throw new BadRequestException("Room does not belong to this mall");
        }
    }

    private MallResponse mapToMallResponse(Mall mall) {
        List<Floor> floors = floorRepository.findByMallIdOrderByOrderIndex(mall.getId());
        long totalRooms = roomRepository.countByMallId(mall.getId());
        long occupiedRooms = roomRepository.countByMallIdAndStatus(mall.getId(), RoomStatus.OCCUPIED);
        long vacantRooms = roomRepository.countByMallIdAndStatus(mall.getId(), RoomStatus.AVAILABLE);

        return MallResponse.builder()
                .id(mall.getId())
                .name(mall.getName())
                .address(mall.getAddress())
                .longitude(mall.getLongitude())
                .latitude(mall.getLatitude())
                .totalFloors(floors.size())
                .totalRooms((int) totalRooms)
                .occupiedRooms((int) occupiedRooms)
                .vacantRooms((int) vacantRooms)
                .createdAt(mall.getCreatedAt())
                .floors(floors.stream().map(this::mapToFloorResponse).collect(Collectors.toList()))
                .build();
    }

    private FloorResponse mapToFloorResponse(Floor floor) {
        List<Room> rooms = roomRepository.findByFloorId(floor.getId());
        long occupied = rooms.stream().filter(r -> r.getStatus() == RoomStatus.OCCUPIED).count();

        return FloorResponse.builder()
                .id(floor.getId())
                .name(floor.getName())
                .orderIndex(floor.getOrderIndex())
                .totalRooms(rooms.size())
                .occupiedRooms((int) occupied)
                .createdAt(floor.getCreatedAt())
                .rooms(rooms.stream().map(this::mapToRoomResponse).collect(Collectors.toList()))
                .build();
    }

    private void audit(UUID actorId, String action, UUID targetId,
                       String oldValue, String newValue) {
        auditLogRepository.save(AuditLog.builder()
                .actorId(actorId)
                .action(action)
                .targetType("MALL")
                .targetId(targetId)
                .oldValue(oldValue)
                .newValue(newValue)
                .build());
    }

    private RoomResponse mapToRoomResponse(Room room) {
        Floor floor = findFloorById(room.getFloorId());
        Mall mall = findMallById(floor.getMallId());

        Double effectivePricePerSqm = floor.getPricePerSqm();
        if (effectivePricePerSqm == null) {
            effectivePricePerSqm = mall.getDefaultPricePerSqm();
        }

        return RoomResponse.builder()
                .id(room.getId())
                .roomNumber(room.getRoomNumber())
                .areaSqm(room.getAreaSqm())
                .pricePerSqm(effectivePricePerSqm)
                .basePrice(room.getBasePrice())
                .status(room.getStatus().name())
                .createdAt(room.getCreatedAt())
                .build();
    }
}