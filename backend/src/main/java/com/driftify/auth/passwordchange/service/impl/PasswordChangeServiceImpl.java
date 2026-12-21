package com.driftify.auth.passwordchange.service.impl;

import com.driftify.auth.passwordchange.exception.IncorrectCurrentPasswordException;
import com.driftify.exception.InvalidOperationException;
import com.driftify.auth.exception.NewPasswordDoesNotMatchException;
import com.driftify.user.exception.UserNotFoundException;
import com.driftify.user.model.User;
import com.driftify.auth.passwordchange.dto.PasswordChangeRequest;
import com.driftify.auth.refreshtoken.model.enumeration.RefreshTokenRevocationReason;
import com.driftify.auth.refreshtoken.repository.RefreshTokenRepository;
import com.driftify.user.repository.UserRepository;
import com.driftify.auth.passwordchange.service.PasswordChangeService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class PasswordChangeServiceImpl implements PasswordChangeService {

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    @Override
    @Transactional
    public void changePassword(Long userId, PasswordChangeRequest request) {
        User user = userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new UserNotFoundException("User not found"));

        validatePasswordChange(user, request);

        user.setPassword(passwordEncoder.encode(request.getNewPassword()));

        LocalDateTime revokedAt = LocalDateTime.now(clock);
        refreshTokenRepository.lockActiveUserTokens(userId);
        refreshTokenRepository.revokeActiveUserTokens(
                userId,
                revokedAt,
                RefreshTokenRevocationReason.PASSWORD_CHANGED
        );
    }

    private void validatePasswordChange(User user, PasswordChangeRequest request) {
        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPassword())) {
            throw new IncorrectCurrentPasswordException("The current password provided is incorrect");
        }

        if (!request.getNewPassword().equals(request.getConfirmNewPassword())) {
            throw new NewPasswordDoesNotMatchException("The new password and confirmation do not match");
        }

        if (passwordEncoder.matches(request.getNewPassword(), user.getPassword())) {
            throw new InvalidOperationException("The new password must be different from the current password");
        }
    }
}
