package com.driftify.model.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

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
    private UserReputationDTO reputation;
    private LocalDateTime memberSince;
}