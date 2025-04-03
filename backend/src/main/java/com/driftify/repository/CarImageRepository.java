package com.driftify.repository;

import com.driftify.model.CarImage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CarImageRepository extends JpaRepository<CarImage, Long> {
    int countByCarId(Long carId);

    List<CarImage> findByCarId(Long carId);

    Optional<CarImage> findByCarIdAndPrimaryImageTrue(Long carId);
}
