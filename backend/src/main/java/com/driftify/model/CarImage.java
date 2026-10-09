package com.driftify.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "car_images")
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
@Builder
public class CarImage {
    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "car_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_car_images_car")
    )
    private Car car;

    @NotBlank(message = "Image storage key cannot be blank")
    @Column(name = "storage_key", nullable = false, length = 512)
    private String storageKey;

    @NotBlank(message = "Image URL cannot be blank")
    @Column(name = "url", nullable = false, columnDefinition = "TEXT")
    private String url;

    @NotBlank(message = "Image content type cannot be blank")
    @Column(nullable = false)
    private String contentType;

    @Positive(message = "Image size must be greater than zero")
    @Column(nullable = false)
    private Long size;

    @Column(nullable = false)
    private boolean primaryImage;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
