package com.driftify.model.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserUpdateDTO {
    @Schema(
            description = "Updated first name, from 2 to 50 characters",
            example = "Rachel",
            minLength = 2,
            maxLength = 50
    )
    @Pattern(regexp = ".*\\S.*", message = "First name cannot be blank")
    @Size(min = 2, max = 50, message = "First name must be between 2 and 50 characters")
    private String firstName;

    @Schema(
            description = "Updated last name, from 2 to 50 characters",
            example = "Miller",
            minLength = 2,
            maxLength = 50
    )
    @Pattern(regexp = ".*\\S.*", message = "Last name cannot be blank")
    @Size(min = 2, max = 50, message = "Last name must be between 2 and 50 characters")
    private String lastName;

    @Schema(
            description = "Optional updated phone number in international format; blank removes it",
            example = "+38970123456",
            maxLength = 30
    )
    @Size(max = 30, message = "Phone number must not exceed 30 characters")
    private String phoneNumber;

    @Schema(
            description = "URL of the user's profile picture",
            example = "https://example.com/profiles/21.jpg"
    )
    private String profilePictureURL;
}
