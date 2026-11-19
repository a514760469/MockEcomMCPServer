package com.mock.ecom.mcpserver.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mock.ecom.mcpserver.entity.Product;
import com.mock.ecom.mcpserver.entity.ProductAttribute;
import com.mock.ecom.mcpserver.repository.ProductAttributeRepository;
import com.mock.ecom.mcpserver.repository.ProductRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.*;

@Service
@Slf4j
public class LlmProductGeneratorService {

    private final ProductRepository productRepository;
    private final ProductAttributeRepository productAttributeRepository;
    private final ObjectMapper objectMapper;

    @Value("${app.llm.api-key:}")
    private String apiKey;

    @Value("${app.llm.model:qwen3.8-27b}")
    private String model;

    private static final String DASHSCOPE_API_URL = "https://dashscope.aliyuncs.com/compatible-mode/v1/chat/completions";

    private final HttpClient httpClient;
    private final Random random = new Random();

    public LlmProductGeneratorService(ProductRepository productRepository,
                                       ProductAttributeRepository productAttributeRepository,
                                       ObjectMapper objectMapper) {
        this.productRepository = productRepository;
        this.productAttributeRepository = productAttributeRepository;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(30))
                .build();
    }

    public boolean isAvailable() {
        return apiKey != null && !apiKey.isBlank();
    }

    public List<Product> generateProducts(String category, String query, int count) {
        if (!isAvailable()) {
            log.warn("LLM API key not configured, skipping LLM product generation");
            return Collections.emptyList();
        }

        try {
            String prompt = buildPrompt(category, query, count);
            String responseText = callDashScopeApi(prompt);
            return parseAndSaveProducts(responseText);
        } catch (Exception e) {
            log.error("LLM product generation failed for query='{}', category='{}': {}", query, category, e.getMessage(), e);
            return Collections.emptyList();
        }
    }

    private String buildPrompt(String category, String query, int count) {
        return String.format("""
                生成 %d 个真实的中国市场电商商品，对应用户搜索词 "%s"，类目为 "%s"。

                只返回一个合法 JSON 数组（不要 markdown、不要解释），恰好 %d 个商品对象。
                每个商品对象必须包含以下字段：
                - title: 字符串（含品牌和型号的中文商品标题）
                - description: 字符串（2-3 句中文商品描述）
                - category: 字符串（只能是: ELECTRONICS, FASHION, GROCERY, BEAUTY, HOME）
                - subCategory: 字符串（中文子类目名）
                - brand: 字符串（在中国市场销售的真实品牌）
                - model: 字符串（型号）
                - imageUrl: 字符串（格式: https://picsum.photos/seed/PRODUCTNAME/400/400）
                - price: 数字（人民币售价，符合中国市场行情）
                - mrp: 数字（人民币划线价，必须 >= price）
                - currency: "CNY"
                - size: 字符串（尺码，不适用则 null）
                - color: 字符串（颜色，不适用则 null）
                - material: 字符串（材质，不适用则 null）
                - weight: 字符串（重量，不适用则 null）
                - stockQuantity: 整数（10 到 500）
                - attributes: 对象（中文键值的附加属性，如保修、处理器、内存；面料、版型等）

                使用真实国内品牌，如 华为、小米、荣耀、OPPO、vivo、海尔、美的、格力、联想、李宁、安踏、波司登、三只松鼠、良品铺子、伊利、蒙牛、百雀羚、珀莱雅、自然堂、全友、顾家、苏泊尔、九阳 等。
                价格用人民币，price 小于 mrp，折扣合理。
                商品要多样且贴合搜索词。

                只返回 JSON 数组，以 [ 开始、以 ] 结束。
                """, count, query, category, count);
    }

    private String callDashScopeApi(String prompt) throws Exception {
        Map<String, Object> requestBody = new LinkedHashMap<>();
        requestBody.put("model", model);
        requestBody.put("max_tokens", 4096);
        requestBody.put("enable_thinking", false);
        requestBody.put("messages", List.of(
                Map.of("role", "user", "content", prompt)
        ));

        String requestJson = objectMapper.writeValueAsString(requestBody);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(DASHSCOPE_API_URL))
                .timeout(Duration.ofSeconds(120))
                .header("Authorization", "Bearer " + apiKey)
                .header("content-type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(requestJson))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() != 200) {
            throw new RuntimeException("DashScope API returned status " + response.statusCode() + ": " + response.body());
        }

        JsonNode root = objectMapper.readTree(response.body());
        JsonNode choices = root.path("choices");
        if (choices.isEmpty()) {
            throw new RuntimeException("Empty choices in DashScope API response");
        }
        return choices.get(0).path("message").path("content").asText();
    }

    private List<Product> parseAndSaveProducts(String jsonText) throws Exception {
        // Extract JSON array from response (handle potential markdown code blocks)
        String cleanJson = jsonText.trim();
        int startIdx = cleanJson.indexOf('[');
        int endIdx = cleanJson.lastIndexOf(']');
        if (startIdx >= 0 && endIdx > startIdx) {
            cleanJson = cleanJson.substring(startIdx, endIdx + 1);
        }

        JsonNode productsArray = objectMapper.readTree(cleanJson);
        if (!productsArray.isArray()) {
            throw new RuntimeException("Expected JSON array from LLM, got: " + productsArray.getNodeType());
        }

        List<Product> savedProducts = new ArrayList<>();

        for (JsonNode node : productsArray) {
            try {
                Product product = buildProductFromNode(node);
                Product saved = productRepository.save(product);

                // Save attributes
                JsonNode attrsNode = node.path("attributes");
                if (attrsNode.isObject()) {
                    List<ProductAttribute> attrs = new ArrayList<>();
                    attrsNode.fields().forEachRemaining(entry -> {
                        attrs.add(ProductAttribute.builder()
                                .product(saved)
                                .name(entry.getKey())
                                .value(entry.getValue().asText())
                                .build());
                    });
                    productAttributeRepository.saveAll(attrs);
                }

                savedProducts.add(saved);
                log.debug("LLM: saved product '{}'", saved.getTitle());
            } catch (Exception e) {
                log.warn("Failed to save LLM-generated product: {}", e.getMessage());
            }
        }

        log.info("LLM: generated and saved {} products", savedProducts.size());
        return savedProducts;
    }

    private Product buildProductFromNode(JsonNode node) {
        String title = node.path("title").asText("Unknown Product");
        String category = node.path("category").asText("ELECTRONICS");

        // Generate unique searchKey
        String searchKeyBase = category.toLowerCase() + "_" + title.toLowerCase().replaceAll("[^a-z0-9\\u4e00-\\u9fa5]", "_");
        String searchKey = searchKeyBase + "_" + UUID.randomUUID().toString().replace("-", "").substring(0, 8);

        double price = node.path("price").asDouble(999.0);
        double mrp = node.path("mrp").asDouble(price * 1.2);
        if (mrp < price) mrp = price;

        // Random rating between 3.5 and 4.8
        double rating = Math.round((3.5 + random.nextDouble() * 1.3) * 10.0) / 10.0;
        // Random review count between 50 and 5000
        int reviewCount = 50 + random.nextInt(4951);

        String imageUrl = node.path("imageUrl").asText(null);
        if (imageUrl == null || imageUrl.isBlank()) {
            String urlSlug = title.toLowerCase().replaceAll("[^a-z0-9]", "-").replaceAll("-+", "-");
            if (urlSlug.replace("-", "").isEmpty()) {
                urlSlug = Integer.toHexString(title.hashCode());
            }
            imageUrl = "https://picsum.photos/seed/" + urlSlug + "/400/400";
        }

        return Product.builder()
                .title(title)
                .description(node.path("description").asText(null))
                .category(category)
                .subCategory(node.path("subCategory").asText(null))
                .brand(node.path("brand").asText(null))
                .model(node.path("model").asText(null))
                .imageUrl(imageUrl)
                .price(BigDecimal.valueOf(price))
                .mrp(BigDecimal.valueOf(mrp))
                .currency(node.path("currency").asText("CNY"))
                .size(nullIfBlank(node.path("size").asText(null)))
                .color(nullIfBlank(node.path("color").asText(null)))
                .material(nullIfBlank(node.path("material").asText(null)))
                .weight(nullIfBlank(node.path("weight").asText(null)))
                .stockQuantity(node.path("stockQuantity").asInt(100))
                .searchKey(searchKey)
                .averageRating(rating)
                .reviewCount(reviewCount)
                .build();
    }

    private String nullIfBlank(String s) {
        return (s == null || s.isBlank() || s.equalsIgnoreCase("null")) ? null : s;
    }
}
