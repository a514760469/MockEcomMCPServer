package com.mock.ecom.mcpserver.config;

import com.mock.ecom.mcpserver.tools.*;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.ai.tool.metadata.ToolMetadata;
import org.springframework.ai.tool.method.MethodToolCallback;
import org.springframework.ai.tool.util.ToolUtils;
import org.springframework.aop.support.AopUtils;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.ReflectionUtils;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

@Configuration
public class McpToolsConfig {

    @Bean
    public ToolCallbackProvider mcpTools(
            ProductSearchTools productSearchTools,
            ProductDetailTools productDetailTools,
            DeliveryTools deliveryTools,
            AuthTools authTools,
            CartTools cartTools,
            AddressTools addressTools,
            PaymentTools paymentTools,
            OrderTools orderTools,
            ShipmentTools shipmentTools,
            TicketTools ticketTools,
            ReviewTools reviewTools,
            WishlistTools wishlistTools,
            RestaurantTools restaurantTools,
            ScraperControlTools scraperControlTools) {

        List<Object> toolObjects = List.of(
                productSearchTools,
                productDetailTools,
                deliveryTools,
                authTools,
                cartTools,
                addressTools,
                paymentTools,
                orderTools,
                shipmentTools,
                ticketTools,
                reviewTools,
                wishlistTools,
                restaurantTools,
                scraperControlTools);

        // Spring AI 1.0.0-M6 的 MethodToolCallbackProvider 直接扫描 bean.getClass()，
        // @Transactional 的 CGLIB 代理子类方法上没有 @Tool 注解，会导致整类工具静默丢失。
        // 这里 backport 1.1.x 的修复：用目标类扫描注解，toolObject 仍保留代理对象，
        // Method.invoke 虚分发保证事务 Advice 链正常执行。
        List<ToolCallback> callbacks = new ArrayList<>();
        for (Object bean : toolObjects) {
            Class<?> userClass = AopUtils.isAopProxy(bean)
                    ? AopUtils.getTargetClass(bean) : bean.getClass();
            for (Method method : ReflectionUtils.getDeclaredMethods(userClass)) {
                if (!method.isAnnotationPresent(Tool.class)) {
                    continue;
                }
                callbacks.add(MethodToolCallback.builder()
                        .toolDefinition(ToolDefinition.from(method))
                        .toolMetadata(ToolMetadata.from(method))
                        .toolMethod(method)
                        .toolObject(bean)
                        .toolCallResultConverter(ToolUtils.getToolCallResultConverter(method))
                        .build());
            }
        }
        return () -> callbacks.toArray(new ToolCallback[0]);
    }
}