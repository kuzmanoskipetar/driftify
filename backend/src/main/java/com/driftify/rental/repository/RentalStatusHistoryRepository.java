package com.driftify.rental.repository;

import com.driftify.rental.model.RentalStatusHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RentalStatusHistoryRepository extends JpaRepository<RentalStatusHistory, Long> {

    List<RentalStatusHistory> findByRentalIdOrderByTransitionedAtAscIdAsc(Long rentalId);
}
