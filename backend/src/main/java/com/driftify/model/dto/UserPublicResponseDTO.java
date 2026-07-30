package com.driftify.model.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserPublicResponseDTO {
    private Long id;
    private String username;
    private String firstName;
    private String lastName;
    private String profilePictureURL;
    private Double averageRatingAsOwner;
    private long reviewCountAsOwner;
    private long completedRentalsAsOwner;
    private LocalDateTime memberSince;
}