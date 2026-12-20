package com.driftify.rental.repository.projection;

public interface RentalDashboardStats {

    Long getTotalRentals();

    Long getPendingRequests();

    Long getUpcomingRentals();

    Long getOngoingRentals();

    Long getAwaitingCompletion();

    Long getCompletedRentals();
}
