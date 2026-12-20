package com.driftify.auth.email.service;

public interface EmailVerificationService {

    void verify(String rawToken);

    void resend(String email);
}
