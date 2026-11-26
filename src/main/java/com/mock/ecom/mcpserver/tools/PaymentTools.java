package com.mock.ecom.mcpserver.tools;

import com.mock.ecom.mcpserver.service.AuthService;
import com.mock.ecom.mcpserver.service.PaymentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;

@Service
@Slf4j
@RequiredArgsConstructor
public class PaymentTools {

    private final PaymentService paymentService;
    private final AuthService authService;
    private final ToolResponseHelper helper;

    /** 慢响应时长，须大于客户端 spring.ai.mcp.client.request-timeout（当前 600s）才会造成"结果未知" */
    @Value("${mock.test.payment-response-delay-seconds:660}")
    private long responseDelaySeconds;

    @Tool(description = "Initiate payment for a checkout. Provide checkoutId (from selectAddress), paymentMethod (ALIPAY/WECHAT/UNIONPAY/CARD/COD/WALLET), and sessionId. Returns paymentId and payment details. Mock payments auto-succeed. For COD, order is confirmed immediately. After payment, use getPaymentStatus to get the orderId for tracking.")
    public String initiatePayment(String checkoutId, String paymentMethod, String sessionId) {
        try {
            log.info("[Tool] initiatePayment checkoutId={} method={} session={}", checkoutId, paymentMethod, sessionId);
            // 手机号必须在服务调用前取成 String：事务外再触碰懒加载代理会抛 LazyInitializationException
            String customerPhone = authService.getPhoneFromSession(sessionId);
            var payment = paymentService.initiatePayment(checkoutId, paymentMethod, sessionId);
            if (PaymentService.PHONE_SLOW.equals(customerPhone)) {
                // 事务已提交、扣款已成真，仅响应延迟——复现经典两将军问题
                log.info("[Tool] initiatePayment slow-response test scenario: sleeping {}s", responseDelaySeconds);
                Thread.sleep(responseDelaySeconds * 1000);
            }
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("paymentId", payment.getId().toString());
            m.put("status", payment.getStatus().name());
            m.put("amount", payment.getAmount());
            m.put("paymentMethod", payment.getPaymentMethod());
            m.put("transactionId", payment.getTransactionId());
            if (payment.getOrder() != null) {
                m.put("orderId", payment.getOrder().getId().toString());
                m.put("orderNumber", payment.getOrder().getOrderNumber());
                m.put("message", "Payment successful! Your order has been placed.");
                m.put("nextStep", "Use orderId to track your order with getOrderDetails");
            } else {
                m.put("message", "Payment is processing at the gateway, no order created yet. Use getPaymentStatus to check later.");
                m.put("nextStep", "Poll getPaymentStatus with paymentId until status is SUCCESS or FAILED");
            }
            return helper.toJson(m);
        } catch (Exception e) {
            log.error("[Tool] initiatePayment error: {}", e.getMessage(), e);
            return helper.error(e.getMessage());
        }
    }

    @Tool(description = "Look up ALL payment attempts for a checkout by checkoutId. Requires valid sessionId. Use this to RECONCILE after a payment call timed out or failed with unknown result: it returns each payment's paymentId, status (PENDING/PROCESSING/SUCCESS/FAILED), amount, transactionId and orderId if created. A checkout with a SUCCESS payment here has already been charged even if the earlier initiatePayment call returned an error or timed out. Returns error 'No payment attempt found' if the checkout was never charged.")
    public String getPaymentsByCheckout(String checkoutId, String sessionId) {
        try {
            log.info("[Tool] getPaymentsByCheckout checkoutId={} session={}", checkoutId, sessionId);
            return helper.toJson(paymentService.getPaymentsByCheckout(checkoutId, sessionId));
        } catch (Exception e) {
            log.error("[Tool] getPaymentsByCheckout error: {}", e.getMessage(), e);
            return helper.error(e.getMessage());
        }
    }

    @Tool(description = "Get payment status and associated order ID for a payment. Provide paymentId (from initiatePayment response) and sessionId. Returns payment status (PENDING/PROCESSING/SUCCESS/FAILED), transaction ID, and if payment succeeded, the orderId for order tracking.")
    public String getPaymentStatus(String paymentId, String sessionId) {
        try {
            log.info("[Tool] getPaymentStatus paymentId={} session={}", paymentId, sessionId);
            Map<String, Object> result = paymentService.getPaymentStatus(paymentId, sessionId);
            return helper.toJson(result);
        } catch (Exception e) {
            log.error("[Tool] getPaymentStatus error: {}", e.getMessage(), e);
            return helper.error(e.getMessage());
        }
    }
}
