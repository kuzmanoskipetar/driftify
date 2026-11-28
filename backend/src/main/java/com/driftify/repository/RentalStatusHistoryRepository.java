package com.driftify.repository;

import com.driftify.model.RentalStatusHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface RentalStatusHistoryRepository extends JpaRepository<RentalStatusHistory, Long> {
}
