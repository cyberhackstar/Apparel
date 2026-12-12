package com.ladiesapparel.payment;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Optional;

import com.ladiesapparel.auth.AuthenticatedUserProvider;
import com.ladiesapparel.common.ApiException;
import com.ladiesapparel.order.Order;
import com.ladiesapparel.order.OrderRepository;
import com.ladiesapparel.order.PaymentStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    @Mock private PaymentRepository paymentRepository;
    @Mock private OrderRepository orderRepository;
    @Mock private RazorpayService razorpayService;
    @Mock private AuthenticatedUserProvider authenticatedUserProvider;

    private PaymentService service;
    private Order paidOrder;
    private Payment capturedPayment;

    @BeforeEach
    void setUp() {
        service = new PaymentService(paymentRepository, orderRepository, razorpayService, authenticatedUserProvider);
        paidOrder = new Order();
        paidOrder.setOrderNumber("ORD-TEST-1");
        paidOrder.setPaymentStatus(PaymentStatus.PAID);

        capturedPayment = new Payment();
        capturedPayment.setAmount(new BigDecimal("100.00"));
        capturedPayment.setRazorpayPaymentId("pay_test_123");
        capturedPayment.setStatus(PaymentTransactionStatus.SUCCESS);
    }

    @Test
    void rejectsPartialRefundUntilRefundLedgerIsAvailable() {
        when(orderRepository.findByOrderNumberForUpdate("ORD-TEST-1")).thenReturn(Optional.of(paidOrder));
        when(paymentRepository.findTopByOrderOrderNumberAndStatusOrderByCreatedAtDesc(
                "ORD-TEST-1", PaymentTransactionStatus.SUCCESS)).thenReturn(Optional.of(capturedPayment));

        assertThrows(ApiException.class,
                () -> service.refundOrder("ORD-TEST-1", new BigDecimal("40.00")));

        verify(razorpayService, never()).refundPayment(any(), any());
    }

    @Test
    void refundsExactlyTheCapturedPaymentAmount() {
        when(orderRepository.findByOrderNumberForUpdate("ORD-TEST-1")).thenReturn(Optional.of(paidOrder));
        when(paymentRepository.findTopByOrderOrderNumberAndStatusOrderByCreatedAtDesc(
                "ORD-TEST-1", PaymentTransactionStatus.SUCCESS)).thenReturn(Optional.of(capturedPayment));
        when(razorpayService.refundPayment(eq("pay_test_123"), eq(new BigDecimal("100.00"))))
                .thenReturn("rfnd_test_123");

        service.refundOrder("ORD-TEST-1", new BigDecimal("100.00"));

        verify(razorpayService).refundPayment("pay_test_123", new BigDecimal("100.00"));
        verify(paymentRepository).save(capturedPayment);
        verify(orderRepository).save(paidOrder);
        org.junit.jupiter.api.Assertions.assertEquals(PaymentStatus.REFUNDED, paidOrder.getPaymentStatus());
    }
}
