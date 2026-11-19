package com.crosskey.propertymanager.modules.property.entity;



import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "floors")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class Floor {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @EqualsAndHashCode.Include
    private UUID id;

    @Column(name = "mall_id", nullable = false)
    private UUID mallId;

    @Column(nullable = false)
    private String name;

    @Column(name = "order_index")
    @Builder.Default
    private int orderIndex = 0;

    @OneToMany(mappedBy = "floorId", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<Room> rooms = new ArrayList<>();

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "price_per_sqm")
    private Double pricePerSqm;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
}