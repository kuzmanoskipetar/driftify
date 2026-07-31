package com.driftify.model.dto;

import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DashboardResponseDTO {

    private UserResponseDTO profile;
    private OwnerStats asOwner;
    private RenterStats asRenter;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class OwnerStats {
        private long totalListings;
        private long pendingRequests;
        private long upcomingRentals;
        private long ongoingRentals;
        private long awaitingCompletion;
        private long completedRentals;
        private BigDecimal totalRevenue;
        private Double averageRating;
        private long reviewCount;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class RenterStats {
        private long totalRentalRequests;
        private long pendingRequests;
        private long upcomingRentals;
        private long ongoingRentals;
        private long awaitingCompletion;
        private long completedRentals;
        private BigDecimal totalSpent;
        private Double averageRating;
        private long reviewCount;
    }
}