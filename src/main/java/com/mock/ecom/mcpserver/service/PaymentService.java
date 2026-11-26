package com.mock.ecom.mcpserver.service;

import com.mock.ecom.mcpserver.entity.*;
import com.mock.ecom.mcpserver.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

@Service
@Slf4j
@RequiredArgsConstructor
public class PaymentService {

    /** 测试场景手机号：13000000000 慢响应（facade 层 sleep，模拟"已执行但响应丢失"） */
    public static final String PHONE_SLOW = "13000000000";
    /** 测试场景手机号：13000000001 网关拒付（确定性失败，不产生任何数据） */
    public static final String PHONE_DECLINED = "13000000001";
    /** 测试场景手机号：13000000002 支付卡在 PROCESSING（不建订单，getPaymentStatus 永远处理中） */
    public static final String PHONE_STUCK = "13000000002";

    private final PaymentRepository paymentRepository;
    private final CheckoutRepository checkoutRepository;
    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final ShipmentRepository shipmentRepository;
    private final CartItemRepository cartItemRepository;
    private final CheckoutService checkoutService;
    private final AuthService authService;

    @Transactional
    public Payment initiatePayment(String checkoutId, String paymentMethod, String sessionId) {
        Customer customer = authService.getCustomerFromSession(sessionId);
        Checkout checkout = checkoutService.getCheckout(UUID.fromString(checkoutId), sessionId);
        if (checkout.getStatus() != Checkout.CheckoutStatus.ADDRESS_SELECTED)
            throw new IllegalArgumentException("Please select address before payment");

        // 测试场景：网关拒付——确定性失败，先于一切状态变更，可安全同参重试
        if (PHONE_DECLINED.equals(customer.getPhoneNumber())) {
            throw new IllegalArgumentException("Payment declined by gateway: RISK_REJECT (mock test scenario)");
        }
        // 测试场景：支付卡在 PROCESSING——落 PROCESSING 流水与状态，不建订单，供对账用例使用
        if (PHONE_STUCK.equals(customer.getPhoneNumber())) {
            checkout.setStatus(Checkout.CheckoutStatus.PAYMENT_INITIATED);
            checkoutRepository.save(checkout);
            return paymentRepository.save(Payment.builder()
                .checkout(checkout).customer(customer)
                .amount(checkout.getGrandTotal())
                .status(Payment.PaymentStatus.PROCESSING)
                .paymentMethod(paymentMethod)
                .transactionId("TXN" + System.currentTimeMillis())
                .build());
        }

        checkout.setStatus(Checkout.CheckoutStatus.PAYMENT_INITIATED);
        checkoutRepository.save(checkout);
        Payment payment = Payment.builder()
            .checkout(checkout).customer(customer)
            .amount(checkout.getGrandTotal())
            .status(Payment.PaymentStatus.PROCESSING)
            .paymentMethod(paymentMethod)
            .transactionId("TXN" + System.currentTimeMillis())
            .build();
        payment = paymentRepository.save(payment);
        // Mock: COD always succeeds, others simulate success
        Order order = createOrderFromCheckout(checkout, payment);
        payment.setStatus(Payment.PaymentStatus.SUCCESS);
        payment.setOrder(order);
        paymentRepository.save(payment);
        checkout.setStatus(Checkout.CheckoutStatus.COMPLETED);
        checkoutRepository.save(checkout);
        return payment;
    }

    @Transactional(readOnly = true, noRollbackFor = Exception.class)
    public Map<String, Object> getPaymentStatus(String paymentId, String sessionId) {
        authService.validateSession(sessionId);
        Payment payment = paymentRepository.findById(UUID.fromString(paymentId))
            .orElseThrow(() -> new IllegalArgumentException("Payment not found"));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("paymentId", payment.getId().toString());
        result.put("status", payment.getStatus().name());
        result.put("amount", payment.getAmount());
        result.put("paymentMethod", payment.getPaymentMethod());
        result.put("transactionId", payment.getTransactionId());
        if (payment.getOrder() != null) result.put("orderId", payment.getOrder().getId().toString());
        return result;
    }

    /** 对账场景：超时/断连后 paymentId 已丢失，只有 checkoutId 也能查回全部支付流水 */
    @Transactional(readOnly = true, noRollbackFor = Exception.class)
    public List<Map<String, Object>> getPaymentsByCheckout(String checkoutId, String sessionId) {
        Checkout checkout = checkoutService.getCheckout(UUID.fromString(checkoutId), sessionId);
        List<Payment> payments = paymentRepository.findByCheckout(checkout);
        if (payments.isEmpty()) throw new IllegalArgumentException("No payment attempt found for this checkout");
        List<Map<String, Object>> result = new ArrayList<>();
        for (Payment p : payments) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("paymentId", p.getId().toString());
            m.put("checkoutId", checkoutId);
            m.put("status", p.getStatus().name());
            m.put("amount", p.getAmount());
            m.put("paymentMethod", p.getPaymentMethod());
            m.put("transactionId", p.getTransactionId());
            if (p.getOrder() != null) m.put("orderId", p.getOrder().getId().toString());
            result.add(m);
        }
        return result;
    }

    private Order createOrderFromCheckout(Checkout checkout, Payment payment) {
        String orderNum = "ORD" + System.currentTimeMillis();
        Address addr = checkout.getAddress();
        String addrSnap = addr != null ? addr.getAddressLine1() + ", " + addr.getCity() + " " + addr.getPincode() : "";
        Order order = orderRepository.save(Order.builder()
            .checkout(checkout).customer(checkout.getCustomer())
            .orderNumber(orderNum).status(Order.OrderStatus.PLACED)
            .totalAmount(checkout.getGrandTotal())
            .deliveryAddress(addrSnap).build());
        List<CartItem> cartItems = cartItemRepository.findByCart(checkout.getCart());
        Shipment shipment = shipmentRepository.save(Shipment.builder()
            .order(order)
            .trackingNumber("TRK" + System.currentTimeMillis())
            .carrierName(pickCarrier(addr != null ? addr.getPincode() : "100000"))
            .status(Shipment.ShipmentStatus.PENDING)
            .estimatedDeliveryDate(estimateDelivery(addr != null ? addr.getPincode() : "100000"))
            .deliveryPincode(addr != null ? addr.getPincode() : "100000")
            .build());
        for (CartItem ci : cartItems) {
            orderItemRepository.save(OrderItem.builder()
                .order(order).product(ci.getProduct())
                .quantity(ci.getQuantity()).unitPrice(ci.getUnitPrice())
                .totalPrice(ci.getTotalPrice()).status(OrderItem.OrderItemStatus.ORDERED)
                .shipment(shipment).build());
        }
        return order;
    }

    private String pickCarrier(String pincode) {
        String[] carriers = {"顺丰速运","京东物流","中通快递","圆通速递","韵达快递","邮政EMS"};
        return carriers[Math.abs(pincode.hashCode()) % carriers.length];
    }

    private LocalDate estimateDelivery(String pincode) {
        Set<String> metro = Set.of("100","200","510","518","310","610","430","210","300","400");
        Set<String> tier2 = Set.of("710","410","450","250","266","116","350","361","530","650","230","330","110","130","150","050","030","010","730","810","750","830","850","570","550");
        String prefix = pincode.length() >= 3 ? pincode.substring(0, 3) : "999";
        int days = metro.contains(prefix) ? 2 : tier2.contains(prefix) ? 4 : 6;
        return LocalDate.now().plusDays(days);
    }
}
