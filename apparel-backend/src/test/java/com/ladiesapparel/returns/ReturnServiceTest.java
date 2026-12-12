package com.ladiesapparel.returns;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Optional;

import com.ladiesapparel.auth.AuthenticatedUserProvider;
import com.ladiesapparel.common.ApiException;
import com.ladiesapparel.notification.NotificationService;
import com.ladiesapparel.order.Order;
import com.ladiesapparel.order.OrderStatus;
import com.ladiesapparel.order.PaymentMethod;
import com.ladiesapparel.order.PaymentStatus;
import com.ladiesapparel.payment.PaymentService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ReturnServiceTest {

    @Mock private ReturnRequestRepository returnRequestRepository;
    @Mock private com.ladiesapparel.order.OrderRepository orderRepository;
    @Mock private AuthenticatedUserProvider authenticatedUserProvider;
    @Mock private PaymentService paymentService;
    @Mock private NotificationService notificationService;

    @Test
    void failedGatewayRefundMustNotCompleteReturnOrChangeOrder() {
        ReturnService service = new ReturnService(
                returnRequestRepository, orderRepository, authenticatedUserProvider,
                paymentService, notificationService);

        Order order = new Order();
        order.setOrderNumber("ORD-RETURN-1");
        order.setStatus(OrderStatus.DELIVERED);
        order.setPaymentStatus(PaymentStatus.PAID);
        order.setPaymentMethod(PaymentMethod.RAZORPAY);
        order.setGrandTotal(new BigDecimal("1250.00"));

        ReturnRequest request = new ReturnRequest();
        request.setId(7L);
        request.setOrder(order);
        request.setStatus(ReturnStatus.APPROVED);

        when(returnRequestRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(request));
        doThrow(ApiException.badRequest("Gateway unavailable"))
                .when(paymentService).refundOrder(eq("ORD-RETURN-1"), any(BigDecimal.class));

        assertThrows(ApiException.class,
                () -> service.complete(7L, "Refund retry required", new BigDecimal("1250.00")));

        assertEquals(ReturnStatus.APPROVED, request.getStatus());
        assertEquals(OrderStatus.DELIVERED, order.getStatus());
        verify(orderRepository, never()).save(any());
        verify(returnRequestRepository, never()).save(any());
        verify(notificationService, never()).create(any(), any(), any(), any(), any());
    }
}
