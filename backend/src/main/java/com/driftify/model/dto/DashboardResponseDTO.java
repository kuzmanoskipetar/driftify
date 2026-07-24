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
        private long activeListings;
        private long pendingRequests;
        private long activeRentals;
        private long completedRentals;
        private BigDecimal totalRevenue;
        private Double averageRating;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class RenterStats {
        private long activeRentals;
        private long totalRentals;
        private BigDecimal totalSpent;
    }
}