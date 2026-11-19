package com.crosskey.propertymanager.repository;



import com.crosskey.propertymanager.modules.property.entity.Room;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RoomRepository extends JpaRepository<Room, UUID> {
    List<Room> findByFloorId(UUID floorId);
    Optional<Room> findByRoomNumberAndFloorId(String roomNumber, UUID floorId);
    long countByFloorId(UUID floorId);
    long countByFloorIdAndStatus(UUID floorId, Room.RoomStatus status);
    List<Room> findByFloorIdAndStatus(UUID floorId, Room.RoomStatus status);
    // Add inside interface:
    @Query("SELECT r FROM Room r WHERE r.id = :roomId AND r.floorId IN " +
            "(SELECT f.id FROM Floor f WHERE f.mallId = :mallId)")
    Optional<Room> findByIdAndMallId(@Param("roomId") UUID roomId, @Param("mallId") UUID mallId);

    @Query("SELECT r FROM Room r WHERE r.floorId IN " +
            "(SELECT f.id FROM Floor f WHERE f.mallId = :mallId)")
    List<Room> findByMallId(UUID mallId);

    @Query("SELECT COUNT(r) FROM Room r WHERE r.floorId IN " +
            "(SELECT f.id FROM Floor f WHERE f.mallId = :mallId)")
    long countByMallId(UUID mallId);

    @Query("SELECT COUNT(r) FROM Room r WHERE r.floorId IN " +
            "(SELECT f.id FROM Floor f WHERE f.mallId = :mallId) AND r.status = :status")
    long countByMallIdAndStatus(UUID mallId, Room.RoomStatus status);
}