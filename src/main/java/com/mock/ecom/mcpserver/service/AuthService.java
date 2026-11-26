package com.mock.ecom.mcpserver.service;

import com.mock.ecom.mcpserver.config.AppProperties;
import com.mock.ecom.mcpserver.entity.Customer;
import com.mock.ecom.mcpserver.entity.Session;
import com.mock.ecom.mcpserver.repository.CustomerRepository;
import com.mock.ecom.mcpserver.repository.SessionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
@Slf4j
@RequiredArgsConstructor
public class AuthService {

    private final CustomerRepository customerRepository;
    private final SessionRepository sessionRepository;
    private final AppProperties appProperties;

    @Transactional
    public Session serverToServerLogin(String phoneNumber, String platform, String secret) {
        if (!appProperties.getMock().getPlatformSecret().equals(secret)) {
            throw new IllegalArgumentException("Invalid platform secret");
        }
        Customer customer = customerRepository.findByPhoneNumber(phoneNumber)
            .orElseGet(() -> customerRepository.save(Customer.builder()
                .phoneNumber(phoneNumber)
                .name(generateName(phoneNumber))
                .build()));
        Session session = Session.builder()
            .customer(customer)
            .phoneNumber(phoneNumber)
            .platform(platform)
            .active(true)
            .expiresAt(LocalDateTime.now().plusHours(appProperties.getSession().getTtlHours()))
            .build();
        return sessionRepository.save(session);
    }

    @Transactional(readOnly = true, noRollbackFor = Exception.class)
    public Session validateSession(String sessionId) {
        UUID sid;
        try { sid = UUID.fromString(sessionId); }
        catch (Exception e) { throw new IllegalArgumentException("Invalid session ID format"); }
        return sessionRepository.findByIdAndActiveTrueAndExpiresAtAfter(sid, LocalDateTime.now())
            .orElseThrow(() -> new IllegalArgumentException("Session not found or expired. Please login again."));
    }

    @Transactional(readOnly = true, noRollbackFor = Exception.class)
    public Customer getCustomerFromSession(String sessionId) {
        return validateSession(sessionId).getCustomer();
    }

    /** 事务内解引用懒加载 Customer，返回可安全跨事务使用的手机号字符串 */
    @Transactional(readOnly = true, noRollbackFor = Exception.class)
    public String getPhoneFromSession(String sessionId) {
        return validateSession(sessionId).getCustomer().getPhoneNumber();
    }

    private String generateName(String phone) {
        String[] surnames = {"王","李","张","刘","陈","杨","赵","黄","周","吴"};
        String[] givenNames = {"伟","芳","娜","敏","静","磊","洋","勇","艳","杰"};
        return surnames[Math.abs(phone.hashCode()) % surnames.length]
             + givenNames[Math.abs(phone.hashCode() / 7) % givenNames.length];
    }
}
