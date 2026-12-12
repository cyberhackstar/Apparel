package com.ladiesapparel.serviceability;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ServiceabilityServiceTest {

    @Mock
    private ServiceablePincodeRepository repository;

    @InjectMocks
    private ServiceabilityService service;

    @Test
    void shouldFailClosedWhenNoDeliveryZonesAreConfigured() {
        when(repository.count()).thenReturn(0L);

        ServiceabilityResponse response = service.check("302001");

        assertFalse(response.isServiceable());
        assertFalse(response.isCodAvailable());
    }

    @Test
    void shouldRespectPincodeCodConfiguration() {
        ServiceablePincode pincode = ServiceablePincode.builder()
                .pincode("302001")
                .codAvailable(false)
                .estimatedDeliveryDays(3)
                .active(true)
                .build();
        when(repository.count()).thenReturn(1L);
        when(repository.findByPincodeAndActiveTrue("302001")).thenReturn(Optional.of(pincode));

        ServiceabilityResponse response = service.check("302001");

        assertTrue(response.isServiceable());
        assertFalse(response.isCodAvailable());
    }
}
