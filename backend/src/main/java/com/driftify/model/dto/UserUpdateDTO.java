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
            description = "Updated phone number; changing it resets phone verification",
            example = "+38970123456",
            minLength = 7,
            maxLength = 20
    )
    @Pattern(regexp = ".*\\S.*", message = "Phone number cannot be blank")
    @Size(min = 7, max = 20, message = "Phone number must be between 7 and 20 characters")
    private String phoneNumber;

    @Schema(
            description = "URL of the user's profile picture",
            example = "https://example.com/profiles/21.jpg"
    )
    private String profilePictureURL;
}
