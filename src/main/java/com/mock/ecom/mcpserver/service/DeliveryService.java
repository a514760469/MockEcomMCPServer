package com.mock.ecom.mcpserver.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.*;

@Service
@Slf4j
@RequiredArgsConstructor
public class DeliveryService {

    private static final Set<String> METRO_PREFIXES = Set.of("100","200","510","518","310","610","430","210","300","400");
    private static final Set<String> TIER2_PREFIXES = Set.of("710","410","450","250","266","116","350","361","530","650","230","330","110","130","150","050","030","010","730","810","750","830","850","570","550");
    private static final String[] CARRIERS = {"顺丰速运","京东物流","中通快递","圆通速递","韵达快递","邮政EMS"};

    public Map<String, Object> getDeliveryTime(String productId, String pincode) {
        String prefix = pincode != null && pincode.length() >= 3 ? pincode.substring(0, 3) : "999";
        int standardDays = METRO_PREFIXES.contains(prefix) ? 2 : TIER2_PREFIXES.contains(prefix) ? 4 : 6;
        int expressDays  = Math.max(1, standardDays - 1);
        String carrier = CARRIERS[Math.abs(pincode != null ? pincode.hashCode() : 0) % CARRIERS.length];
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("productId", productId);
        result.put("pincode", pincode);
        result.put("freeDeliveryThreshold", 499);
        result.put("deliveryOptions", List.of(
            Map.of("type","STANDARD","estimatedDays",standardDays,"estimatedDate",LocalDate.now().plusDays(standardDays).toString(),"charge",0,"carrier",carrier),
            Map.of("type","EXPRESS","estimatedDays",expressDays,"estimatedDate",LocalDate.now().plusDays(expressDays).toString(),"charge",expressDays<=1?99:49,"carrier","顺丰速运")
        ));
        return result;
    }
}
