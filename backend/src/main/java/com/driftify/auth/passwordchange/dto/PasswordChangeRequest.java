package com.driftify.auth.passwordchange.dto;

import com.driftify.auth.validation.annotation.StrongPassword;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PasswordChangeRequest {

    @NotBlank(message = "Current password is required")
    private String currentPassword;

    @NotBlank(message = "New password is required")
    @StrongPassword(message = "New password must be between 8 and 128 characters long and include uppercase, lowercase, number, and special characters")
    private String newPassword;

    @NotBlank(message = "New password confirmation is required")
    private String confirmNewPassword;
}
