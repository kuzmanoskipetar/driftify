package com.driftify.car.image.repository;

import com.driftify.car.image.model.CarImage;
import com.driftify.car.image.repository.projection.CarImageMetadataProjection;
import com.driftify.car.image.repository.projection.CarPrimaryImageProjection;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface CarImageRepository extends JpaRepository<CarImage, Long> {
    int countByCarId(Long carId);

    @Query("""
            SELECT image.car.id AS carId,
                   image.id AS imageId,
                   image.url AS imageUrl
            FROM CarImage image
            WHERE image.primaryImage = true
              AND image.car.id = :carId
            """)
    Optional<CarPrimaryImageProjection> findPrimaryImageByCarId(@Param("carId") Long carId);

    @Query("""
            SELECT image.car.id AS carId,
                   image.id AS imageId,
                   image.url AS imageUrl
            FROM CarImage image
            WHERE image.primaryImage = true
              AND image.car.id IN :carIds
            """)
    List<CarPrimaryImageProjection> findPrimaryImagesByCarIds(@Param("carIds") Collection<Long> carIds);

    @Modifying(flushAutomatically = true)
    @Query("""
            UPDATE CarImage image
            SET image.primaryImage = false
            WHERE image.car.id = :carId
              AND image.primaryImage = true
            """)
    void demotePrimaryImageByCarId(@Param("carId") Long carId);

    @Query("""
            SELECT MIN(image.id)
            FROM CarImage image
            WHERE image.car.id = :carId
              AND image.id <> :excludedImageId
            """)
    Optional<Long> findReplacementImageId(@Param("carId") Long carId, @Param("excludedImageId") Long excludedImageId);

    @Modifying(flushAutomatically = true)
    @Query("""
            UPDATE CarImage image
            SET image.primaryImage = true
            WHERE image.id = :imageId
              AND image.car.id = :carId
            """)
    void promoteImageToPrimary(@Param("carId") Long carId, @Param("imageId") Long imageId);

    @Query("""
            SELECT image.id AS id,
                   image.url AS url,
                   image.contentType AS contentType,
                   image.size AS size,
                   image.primaryImage AS primaryImage,
                   image.createdAt AS createdAt
            FROM CarImage image
            WHERE image.car.id = :carId
            ORDER BY image.primaryImage DESC,
                     image.createdAt ASC,
                     image.id ASC
            """)
    List<CarImageMetadataProjection> findImageMetadataByCarId(@Param("carId") Long carId);
}
