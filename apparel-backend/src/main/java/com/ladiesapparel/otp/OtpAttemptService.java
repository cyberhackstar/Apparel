package com.ladiesapparel.otp;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class OtpAttemptService {

    private final OtpVerificationRepository otpRepository;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordFailedAttempt(Long otpId) {
        OtpVerification otp = otpRepository.findById(otpId)
                .orElseThrow(() -> new IllegalStateException("OTP record disappeared during validation"));
        otp.setAttemptCount(otp.getAttemptCount() + 1);
        otpRepository.save(otp);
    }
}
