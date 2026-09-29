package com.driftify.model.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserUpdateDTO {
    @Pattern(regexp = ".*\\S.*", message = "First name cannot be blank")
    @Size(min = 2, max = 50, message = "First name must be between 2 and 50 characters")
    private String firstName;

    @Pattern(regexp = ".*\\S.*", message = "Last name cannot be blank")
    @Size(min = 2, max = 50, message = "Last name must be between 2 and 50 characters")
    private String lastName;

    @Pattern(regexp = ".*\\S.*", message = "Phone number cannot be blank")
    @Size(min = 7, max = 20, message = "Phone number must be between 7 and 20 characters")
    private String phoneNumber;

    private String profilePictureURL;
}