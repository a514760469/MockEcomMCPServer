package com.mock.ecom.mcpserver.service;

import com.mock.ecom.mcpserver.entity.Address;
import com.mock.ecom.mcpserver.entity.Customer;
import com.mock.ecom.mcpserver.repository.AddressRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@Slf4j
@RequiredArgsConstructor
public class AddressService {

    private final AddressRepository addressRepository;
    private final AuthService authService;

    @Transactional
    public List<Address> getAddresses(String sessionId) {
        Customer customer = authService.getCustomerFromSession(sessionId);
        List<Address> existing = addressRepository.findByCustomer(customer);
        if (existing.isEmpty()) {
            return generateMockAddresses(customer);
        }
        return existing;
    }

    @Transactional
    public List<Address> generateMockAddresses(Customer customer) {
        long seed = Math.abs(customer.getPhoneNumber().hashCode());
        String[][] cities = {
            {"北京","北京市","100000"},{"上海","上海市","200000"},
            {"广州","广东省","510000"},{"深圳","广东省","518000"},
            {"杭州","浙江省","310000"},{"成都","四川省","610000"},
            {"武汉","湖北省","430000"},{"南京","江苏省","210000"}
        };
        String[] city1 = cities[(int)(seed % cities.length)];
        String[] city2 = cities[(int)((seed + 3) % cities.length)];
        Address home = addressRepository.save(Address.builder()
            .customer(customer)
            .recipientName(customer.getName() != null ? customer.getName() : "顾客")
            .phoneNumber(customer.getPhoneNumber())
            .addressLine1(new String[]{"人民路","中山路","解放路","建设路","和平路"}[(int)(seed % 5)] + (10 + seed % 990) + "号")
            .city(city1[0]).state(city1[1]).pincode(city1[2])
            .type(Address.AddressType.HOME).isDefault(true).build());
        Address work = addressRepository.save(Address.builder()
            .customer(customer)
            .recipientName(customer.getName() != null ? customer.getName() : "顾客")
            .phoneNumber(customer.getPhoneNumber())
            .addressLine1(new String[]{"科技园区","金融中心","创业大厦","软件园"}[(int)((seed + 1) % 4)] + (seed % 99 + 1) + "室")
            .city(city2[0]).state(city2[1]).pincode(city2[2])
            .type(Address.AddressType.WORK).isDefault(false).build());
        return List.of(home, work);
    }

    @Transactional(readOnly = true, noRollbackFor = Exception.class)
    public Address getAddress(UUID addressId, String sessionId) {
        Customer customer = authService.getCustomerFromSession(sessionId);
        return addressRepository.findById(addressId)
            .filter(a -> a.getCustomer().getId().equals(customer.getId()))
            .orElseThrow(() -> new IllegalArgumentException("Address not found"));
    }
}
