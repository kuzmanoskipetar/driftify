package com.driftify.repository;

import com.driftify.model.Rental;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RentalRepository extends JpaRepository<Rental, Long> {

    @EntityGraph(attributePaths = {"car", "renter"})
    List<Rental> findByRenterId(Long userId);

    @EntityGraph(attributePaths = {"car", "renter"})
    List<Rental> findByCarOwnerId(Long ownerId);

    long countByCarOwnerIdAndStatus(Long ownerId, RentalStatus status);

}
