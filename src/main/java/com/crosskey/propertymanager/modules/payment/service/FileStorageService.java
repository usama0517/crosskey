package com.crosskey.propertymanager.modules.payment.service;

import com.crosskey.propertymanager.shared.exception.BadRequestException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
public class FileStorageService {

    @Value("${app.upload.dir:./uploads}")
    private String uploadDir;

    @Value("${app.upload.max-size-bytes:5242880}")
    private long maxSizeBytes;

    @Value("${app.upload.allowed-mime-types:image/jpeg,image/png,image/webp,application/pdf}")
    private String allowedMimeTypesRaw;

    private List<String> allowedMimeTypes() {
        return Arrays.stream(allowedMimeTypesRaw.split(",")).map(String::trim).toList();
    }

    /** Validate and store the receipt. Returns the relative URL path. */
    public String storeReceipt(MultipartFile file, UUID paymentId) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Receipt file is required");
        }
        if (file.getSize() > maxSizeBytes) {
            throw new BadRequestException("Receipt exceeds max size of "
                    + (maxSizeBytes / 1024 / 1024) + " MB");
        }

        String contentType = file.getContentType();
        if (contentType == null || !allowedMimeTypes().contains(contentType)) {
            throw new BadRequestException("Invalid file type. Allowed: "
                    + String.join(", ", allowedMimeTypes()));
        }

        // Sanitize filename and generate a unique name
        String original = file.getOriginalFilename() == null ? "receipt" : file.getOriginalFilename();
        String ext = "";
        int dot = original.lastIndexOf('.');
        if (dot >= 0 && dot < original.length() - 1) {
            ext = original.substring(dot).toLowerCase();
            if (!ext.matches("\\.(jpg|jpeg|png|webp|pdf)")) {
                throw new BadRequestException("Invalid file extension");
            }
        }
        String storedName = paymentId + "-" + UUID.randomUUID() + ext;

        try {
            Path baseDir = Paths.get(uploadDir).toAbsolutePath().normalize();
            Files.createDirectories(baseDir);
            Path target = baseDir.resolve(storedName);
            Files.copy(file.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);
            log.info("Receipt stored: {}", target);
            return "/uploads/" + storedName;
        } catch (IOException e) {
            log.error("Failed to store receipt: {}", e.getMessage(), e);
            throw new BadRequestException("Failed to store receipt file");
        }
    }
}