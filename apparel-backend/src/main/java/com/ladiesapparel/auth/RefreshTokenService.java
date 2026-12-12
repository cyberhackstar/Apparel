package com.ladiesapparel.auth;

import com.ladiesapparel.common.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class RefreshTokenService {

    private final RefreshTokenRepository refreshTokenRepository;

    @Value("${app.jwt.refresh-token-expiration-ms:604800000}")
    private long refreshTokenExpirationMs;

    public record Rotation(User user, String refreshToken) { }

    @Transactional
    public String createRefreshToken(User user) {
        refreshTokenRepository.revokeAllForUser(user.getId());
        RefreshToken token = new RefreshToken();
        token.setUser(user);
        token.setToken(UUID.randomUUID().toString());
        token.setExpiryDate(Instant.now().plusMillis(refreshTokenExpirationMs));
        token.setRevoked(false);
        refreshTokenRepository.save(token);
        return token.getToken();
    }

    @Transactional
    public Rotation verifyAndRotate(String rawToken) {
        RefreshToken token = refreshTokenRepository.findByTokenForUpdate(rawToken)
                .orElseThrow(() -> ApiException.unauthorized("Invalid or expired session. Please log in again."));

        if (token.isRevoked()) {
            throw ApiException.unauthorized("This session has been revoked. Please log in again.");
        }
        if (!Instant.now().isBefore(token.getExpiryDate())) {
            token.setRevoked(true);
            refreshTokenRepository.save(token);
            throw ApiException.unauthorized("Your session has expired. Please log in again.");
        }

        token.setRevoked(true);
        refreshTokenRepository.save(token);

        RefreshToken replacement = new RefreshToken();
        replacement.setUser(token.getUser());
        replacement.setToken(UUID.randomUUID().toString());
        replacement.setExpiryDate(Instant.now().plusMillis(refreshTokenExpirationMs));
        replacement.setRevoked(false);
        refreshTokenRepository.save(replacement);
        return new Rotation(token.getUser(), replacement.getToken());
    }

    @Transactional
    public void revokeAllForUser(Long userId) {
        refreshTokenRepository.revokeAllForUser(userId);
    }
}
