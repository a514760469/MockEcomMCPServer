package com.mock.ecom.mcpserver.config;

import org.springframework.boot.web.embedded.tomcat.TomcatServletWebServerFactory;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;

@Configuration
@EnableAsync
public class AsyncConfig {

    @Bean(name = "asyncExecutor")
    public Executor asyncExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(5);
        executor.setMaxPoolSize(20);
        executor.setQueueCapacity(100);
        executor.setThreadNamePrefix("MockEcom-Async-");
        executor.initialize();
        return executor;
    }

    // Functional SSE bypasses spring.mvc.async.request-timeout; Request.startAsync seeds it from Connector (default 30s), killing MCP /sse. -1 = no timeout.
    @Bean
    public WebServerFactoryCustomizer<TomcatServletWebServerFactory> mcpSseAsyncTimeoutCustomizer() {
        return factory -> factory.addConnectorCustomizers(connector -> connector.setAsyncTimeout(-1));
    }
}
