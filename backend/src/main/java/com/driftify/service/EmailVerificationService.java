package com.driftify.service;

public interface EmailVerificationService {

    void verify(String rawToken);

    void resend(String email);
}
