package com.crosskey.propertymanager.repository;



import com.crosskey.propertymanager.modules.property.entity.Room;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RoomRepository extends JpaRepository<Room, UUID> {
    List<Room> findByFloorId(UUID floorId);
    Optional<Room> findByRoomNumberAndFloorId(String roomNumber, UUID floorId);
    long countByFloorId(UUID floorId);
    long countByFloorIdAndStatus(UUID floorId, Room.RoomStatus status);
    List<Room> findByFloorIdAndStatus(UUID floorId, Room.RoomStatus status);
}