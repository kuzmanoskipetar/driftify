package com.driftify.model.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserResponseDTO {
    private Long id;
    private String username;
    private String firstName;
    private String lastName;
    private String email;
    private String phoneNumber;
    private String profilePictureURL;
    private boolean emailVerified;
    private boolean phoneNumberVerified;
    private LocalDateTime createdAt;
}