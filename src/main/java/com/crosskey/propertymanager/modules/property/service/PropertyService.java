package com.crosskey.propertymanager.modules.property.service;



import com.crosskey.propertymanager.repository.MallRepository;
import com.crosskey.propertymanager.repository.FloorRepository;
import com.crosskey.propertymanager.repository.RoomRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class PropertyService {

    private final MallRepository mallRepository;
    private final FloorRepository floorRepository;
    private final RoomRepository roomRepository;

    // Mall operations - implement in next phase
    // Floor operations - implement in next phase
    // Room operations - implement in next phase
    // Financial calculations - implement in next phase
    // Validation utilities - implement in next phase
}