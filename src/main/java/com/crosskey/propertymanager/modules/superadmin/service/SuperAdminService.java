package com.crosskey.propertymanager.modules.superadmin.service;



import com.crosskey.propertymanager.repository.UserRepository;
import com.crosskey.propertymanager.repository.MallRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class SuperAdminService {

    private final UserRepository userRepository;
    private final MallRepository mallRepository;

    // Platform statistics aggregation - implement in next phase
    // Owner management - implement in next phase
    // System configuration - implement in next phase
    // Manual owner creation - implement in next phase
}