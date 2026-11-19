package com.crosskey.propertymanager.modules.property.entity;



import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "malls")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Mall {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private String name;
    private String address;
    private Double longitude;
    private Double latitude;

    @Column(name = "owner_id")
    private UUID ownerId;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "default_price_per_sqm")
    private Double defaultPricePerSqm;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
}