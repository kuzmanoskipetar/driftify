package com.driftify.auth.passwordreset.dto;

import com.driftify.auth.validation.annotation.StrongPassword;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PasswordResetConfirmRequest {

    @NotBlank(message = "Password reset token is required")
    private String token;

    @NotBlank(message = "New password is required")
    @StrongPassword(message = "New password must be between 8 and 128 characters long and include uppercase, lowercase, number, and special characters")
    private String newPassword;

    @NotBlank(message = "New password confirmation is required")
    private String confirmNewPassword;
}
