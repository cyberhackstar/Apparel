package com.ladiesapparel.auth;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class RefreshTokenServiceTest {

    @Mock private RefreshTokenRepository repository;

    @Test
    void successfulRefreshRevokesPresentedTokenAndReturnsReplacement() {
        RefreshTokenService service = new RefreshTokenService(repository);
        ReflectionTestUtils.setField(service, "refreshTokenExpirationMs", 604800000L);

        User user = new User();
        user.setId(4L);
        user.setEmail("customer@example.invalid");

        RefreshToken presented = new RefreshToken();
        presented.setId(9L);
        presented.setUser(user);
        presented.setToken("presented-refresh-token");
        presented.setExpiryDate(Instant.now().plusSeconds(600));
        presented.setRevoked(false);

        when(repository.findByTokenForUpdate("presented-refresh-token"))
                .thenReturn(Optional.of(presented));
        when(repository.save(any(RefreshToken.class))).thenAnswer(invocation -> invocation.getArgument(0));

        RefreshTokenService.Rotation rotation = service.verifyAndRotate("presented-refresh-token");

        assertTrue(presented.isRevoked());
        assertNotEquals("presented-refresh-token", rotation.refreshToken());
        ArgumentCaptor<RefreshToken> captor = ArgumentCaptor.forClass(RefreshToken.class);
        verify(repository, org.mockito.Mockito.times(2)).save(captor.capture());
        RefreshToken replacement = captor.getAllValues().get(1);
        assertTrue(!replacement.isRevoked());
        assertNotEquals(presented.getToken(), replacement.getToken());
        assertTrue(replacement.getExpiryDate().isAfter(Instant.now().plusSeconds(600000)));
    }
}
