package com.mock.ecom.mcpserver.service;

import com.mock.ecom.mcpserver.entity.Product;
import com.mock.ecom.mcpserver.entity.ProductAttribute;
import com.mock.ecom.mcpserver.repository.ProductAttributeRepository;
import com.mock.ecom.mcpserver.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

@Service
@Slf4j
@RequiredArgsConstructor
public class MockDataGeneratorService {

    private final ProductRepository productRepository;
    private final ProductAttributeRepository productAttributeRepository;

    private static final Map<String, String[]> CATEGORY_KEYWORDS = new LinkedHashMap<>();
    private static final Map<String, String[]> CATEGORY_BRANDS = new HashMap<>();
    private static final Map<String, long[]> CATEGORY_PRICE_RANGES = new HashMap<>();
    private static final Map<String, String[]> CATEGORY_SUBCATEGORIES = new HashMap<>();
    private static final Map<String, String[]> CATEGORY_DESCRIPTORS = new HashMap<>();
    private static final Map<String, List<String[]>> CATEGORY_ATTRIBUTES = new HashMap<>();

    static {
        CATEGORY_KEYWORDS.put("GROCERY", new String[]{"rice","dal","flour","atta","oil","ghee","sugar","salt","tea","coffee","biscuit","bread","milk","paneer","butter","spice","masala","pickle","sauce","noodle","pasta","cereal","oats","honey","jam","pulses","lentil","wheat","basmati","mustard","coconut","大米","面粉","食用油","白糖","食盐","茶叶","咖啡","饼干","面包","牛奶","黄油","香料","酱料","面条","麦片","燕麦","蜂蜜","坚果","零食","粮油","调味","酸奶","奶粉"});
        CATEGORY_KEYWORDS.put("ELECTRONICS", new String[]{"phone","mobile","laptop","computer","tablet","tv","television","camera","headphone","earphone","speaker","bluetooth","charger","router","keyboard","mouse","monitor","printer","watch","smartwatch","refrigerator","fridge","washing","microwave","ac","fan","iron","gaming","ssd","pendrive","手机","电脑","笔记本","平板","电视","相机","耳机","音箱","蓝牙","充电器","路由器","键盘","鼠标","显示器","打印机","手表","手环","冰箱","洗衣机","微波炉","空调","风扇","游戏","固态","硬盘","手机壳"});
        CATEGORY_KEYWORDS.put("FASHION", new String[]{"shirt","tshirt","trouser","pant","jeans","dress","saree","kurta","lehenga","suit","blazer","jacket","coat","shoes","sandal","slipper","boot","socks","underwear","bra","belt","wallet","bag","purse","handbag","backpack","cap","hat","scarf","dupatta","legging","shorts","skirt","kurti","ethnic","sneaker","衬衫","T恤","裤子","牛仔裤","连衣裙","西装","外套","夹克","大衣","运动鞋","凉鞋","拖鞋","靴子","袜子","内衣","皮带","钱包","背包","帽子","围巾","打底裤","短裤","半身裙","卫衣","女装","男装"});
        CATEGORY_KEYWORDS.put("BEAUTY", new String[]{"cream","lotion","moisturizer","sunscreen","serum","toner","facewash","shampoo","conditioner","hairoil","lipstick","foundation","concealer","mascara","eyeliner","kajal","blush","perfume","deodorant","bodywash","soap","facemask","scrub","nailpolish","makeup","skincare","haircare","面霜","乳液","保湿","防晒","精华","爽肤水","洗面奶","洗发水","护发素","护发精油","口红","粉底","遮瑕","睫毛膏","眼线","腮红","香水","沐浴露","香皂","面膜","磨砂","指甲油","化妆","护肤","护发"});
        CATEGORY_KEYWORDS.put("HOME", new String[]{"pillow","bedsheet","blanket","curtain","carpet","mat","towel","container","bottle","plate","bowl","pan","pot","cooker","mixer","grinder","lamp","bulb","sofa","chair","table","shelf","rack","mirror","clock","vase","storage","organizer","cleaning","mop","枕头","床单","被子","窗帘","地毯","毛巾","收纳","水杯","盘子","碗","炒锅","汤锅","压力锅","电饭煲","料理机","台灯","灯泡","沙发","椅子","桌子","置物架","镜子","挂钟","花瓶","储物","清洁","拖把","四件套"});

        CATEGORY_BRANDS.put("GROCERY", new String[]{"中粮","福临门","金龙鱼","鲁花","伊利","蒙牛","光明","三只松鼠","良品铺子","百草味","洽洽","旺旺","康师傅","统一","农夫山泉","海天","李锦记","太太乐","五芳斋","稻香村"});
        CATEGORY_BRANDS.put("ELECTRONICS", new String[]{"华为","小米","荣耀","OPPO","vivo","一加","realme","联想","惠普","戴尔","华硕","海尔","美的","格力","海信","TCL","创维","苏泊尔","九阳","飞利浦","索尼","苹果","佳能","漫步者","安克"});
        CATEGORY_BRANDS.put("FASHION", new String[]{"李宁","安踏","特步","361°","鸿星尔克","波司登","海澜之家","太平鸟","森马","以纯","美特斯邦威","回力","飞跃","百丽","他她","天美意","迪卡侬","耐克","阿迪达斯","优衣库"});
        CATEGORY_BRANDS.put("BEAUTY", new String[]{"百雀羚","珀莱雅","自然堂","薇诺娜","玉泽","润百颜","夸迪","花西子","完美日记","橘朵","卡姿兰","毛戈平","相宜本草","佰草集","欧诗漫","韩束","丸美","大宝","郁美净","蜂花"});
        CATEGORY_BRANDS.put("HOME", new String[]{"全友","顾家","林氏木业","源氏木语","喜临门","慕思","富安娜","罗莱","水星","梦洁","苏泊尔","九阳","美的","海尔","宜家","网易严选","京东京造","小米","华为","飞利浦"});

        CATEGORY_PRICE_RANGES.put("GROCERY", new long[]{9, 300});
        CATEGORY_PRICE_RANGES.put("ELECTRONICS", new long[]{99, 15000});
        CATEGORY_PRICE_RANGES.put("FASHION", new long[]{39, 2000});
        CATEGORY_PRICE_RANGES.put("BEAUTY", new long[]{19, 800});
        CATEGORY_PRICE_RANGES.put("HOME", new long[]{19, 8000});

        CATEGORY_SUBCATEGORIES.put("GROCERY", new String[]{"米面粮油","乳品蛋品","烘焙","饮料","休闲零食","调味酱料","速食","有机","方便食品","坚果干果"});
        CATEGORY_SUBCATEGORIES.put("ELECTRONICS", new String[]{"手机","笔记本","电视","音频耳机","相机","穿戴","配件","大家电","厨房电器","平板","游戏"});
        CATEGORY_SUBCATEGORIES.put("FASHION", new String[]{"男装","女装","童装","鞋靴","配饰","民族服饰","运动","内衣","箱包","手表"});
        CATEGORY_SUBCATEGORIES.put("BEAUTY", new String[]{"护肤","护发","彩妆","香水","身体护理","男士护理","美甲","美妆工具","天然有机","防晒"});
        CATEGORY_SUBCATEGORIES.put("HOME", new String[]{"床品","卫浴","厨房餐饮","家具","灯具","家居装饰","收纳","清洁","园艺户外"});

        CATEGORY_DESCRIPTORS.put("GROCERY", new String[]{"优质精选","纯天然","有机认证","产地直采","传统工艺","地道风味","营养丰富"});
        CATEGORY_DESCRIPTORS.put("ELECTRONICS", new String[]{"Pro 系列","超高清","5G 全网通","AI 智能","智能系列","旗舰版","电竞版","轻薄版","增强版"});
        CATEGORY_DESCRIPTORS.put("FASHION", new String[]{"经典版型","修身版型","常规版型","高端系列","休闲","商务","节日系列","日常百搭"});
        CATEGORY_DESCRIPTORS.put("BEAUTY", new String[]{"保湿配方","抗衰老","SPF50+","维C精华","无添加","皮肤科测试","天然成分","进阶配方"});
        CATEGORY_DESCRIPTORS.put("HOME", new String[]{"优质精选","耐用设计","节省空间","现代简约","环保材质","多功能","加重耐用"});

        CATEGORY_ATTRIBUTES.put("GROCERY", List.of(
            new String[]{"重量","250g","500g","1kg","2kg","5kg"},
            new String[]{"规格","1袋","2袋","5袋"},
            new String[]{"类型","优质","标准","有机","经典"},
            new String[]{"产地","中国"}));
        CATEGORY_ATTRIBUTES.put("ELECTRONICS", List.of(
            new String[]{"颜色","黑色","白色","银色","金色","蓝色"},
            new String[]{"保修","1年","2年","6个月"},
            new String[]{"包装清单","主机×1、说明书、保修卡"},
            new String[]{"产地","中国"}));
        CATEGORY_ATTRIBUTES.put("FASHION", List.of(
            new String[]{"尺码","XS","S","M","L","XL","XXL"},
            new String[]{"颜色","黑色","白色","蓝色","红色","绿色","灰色","棕色"},
            new String[]{"材质","棉","聚酯纤维","棉混纺","亚麻","人造丝"},
            new String[]{"版型","常规","修身","宽松","舒适"},
            new String[]{"洗涤","机洗","仅手洗","仅干洗"}));
        CATEGORY_ATTRIBUTES.put("BEAUTY", List.of(
            new String[]{"肤质","所有肤质","油性","干性","敏感"},
            new String[]{"容量","50ml","100ml","150ml","200ml","50g","100g"},
            new String[]{"核心成分","玻尿酸","维C","烟酰胺","视黄醇","SPF50"},
            new String[]{"质地","凝胶","霜","精华","乳液","油"},
            new String[]{"适用","男女","女","男"}));
        CATEGORY_ATTRIBUTES.put("HOME", List.of(
            new String[]{"材质","不锈钢","塑料","木","铝","棉"},
            new String[]{"颜色","白色","黑色","灰色","棕色","米色","蓝色"},
            new String[]{"尺寸","30x20x10 cm","45x30x15 cm","60x40x20 cm"},
            new String[]{"保修","6个月","1年","2年"}));
    }

    public String detectCategory(String query) {
        if (query == null || query.isBlank()) return "ELECTRONICS";
        String lower = query.toLowerCase().replaceAll("\\s+", "");
        int maxScore = 0;
        String detected = "ELECTRONICS";
        for (Map.Entry<String, String[]> entry : CATEGORY_KEYWORDS.entrySet()) {
            int score = 0;
            for (String kw : entry.getValue()) {
                if (lower.contains(kw)) score += kw.length();
            }
            if (score > maxScore) { maxScore = score; detected = entry.getKey(); }
        }
        return detected;
    }

    public String normalizeSearchKey(String query) {
        return query.toLowerCase().trim().replaceAll("[^a-z0-9\\u4e00-\\u9fa5\\s]", "").replaceAll("\\s+", "_");
    }

    private <T> T pick(T[] arr, long seed) { return arr[(int)(Math.abs(seed) % arr.length)]; }

    public Product generateProduct(String searchKey, String query) {
        long seed = Math.abs(searchKey.hashCode());
        String category = detectCategory(query);
        String brand    = pick(CATEGORY_BRANDS.get(category), seed);
        String subCat   = pick(CATEGORY_SUBCATEGORIES.get(category), seed + 1);
        String desc_    = pick(CATEGORY_DESCRIPTORS.get(category), seed + 2);
        String model    = generateModel(seed);
        long[] pr = CATEGORY_PRICE_RANGES.get(category);
        long rawPrice = pr[0] + Math.abs(seed * 7919L) % (pr[1] - pr[0]);
        rawPrice = rawPrice > 1000 ? (rawPrice / 100) * 100 + 99 : rawPrice > 100 ? (rawPrice / 10) * 10 + 9 : rawPrice;
        BigDecimal price = BigDecimal.valueOf(rawPrice);
        BigDecimal mrp   = price.multiply(BigDecimal.valueOf(1.1 + (seed % 30) / 100.0)).setScale(0, RoundingMode.CEILING);
        String title = brand + " " + capitalize(query) + " " + desc_ + " " + model;
        String description = generateDescription(query, category, brand, desc_);
        double rating = Math.round((3.5 + (seed % 15) / 10.0) * 10.0) / 10.0;
        int reviewCount = (int)(seed % 5000 + 10);
        int stock = (int)(seed % 990 + 10);
        return Product.builder()
            .title(title).description(description).category(category).subCategory(subCat)
            .brand(brand).model(model)
            .imageUrl("https://picsum.photos/seed/" + searchKey + "/400/400")
            .additionalImages("[\"https://picsum.photos/seed/" + searchKey + "a/400/400\",\"https://picsum.photos/seed/" + searchKey + "b/400/400\"]")
            .price(price).mrp(mrp).currency("CNY").searchKey(searchKey)
            .averageRating(rating).reviewCount(reviewCount).stockQuantity(stock)
            .build();
    }

    private String generateModel(long seed) {
        String[] formats = {"PRO-" + (2022 + seed % 3) + "-X","ULTRA-" + (char)('A' + seed % 26) + (seed % 9 + 1),"PLUS-" + (100 + seed % 900),"ELITE-" + (char)('A' + seed % 10) + (seed % 99)};
        return formats[(int)(Math.abs(seed) % formats.length)];
    }

    private String generateDescription(String query, String category, String brand, String descriptor) {
        Map<String, String> templates = new HashMap<>();
        templates.put("GROCERY",  brand + " " + capitalize(query) + "（" + descriptor + "）精选优质原料，风味地道、品质上乘。产地直采、精细加工，保留更多营养。无人工添加剂，适合日常健康饮食。");
        templates.put("ELECTRONICS", brand + " " + capitalize(query) + " " + descriptor + " 采用前沿技术，性能强劲。做工扎实、连接智能，体验流畅。享 " + brand + " 全国联保与 " + (new long[]{1, 2}[(int)(Math.abs(query.hashCode()) % 2)]) + " 年质保。");
        templates.put("FASHION",   brand + " " + capitalize(query) + "（" + descriptor + "）选用优质面料，舒适有型。休闲与通勤皆宜，百搭耐穿。支持机洗，打理省心。");
        templates.put("BEAUTY",    brand + " " + capitalize(query) + "（" + descriptor + "）配方科学温和，滋养修护。经皮肤科测试，适合多种肤质。无添加、无动物实验，坚持使用可见改善。");
        templates.put("HOME",      brand + " " + capitalize(query) + "（" + descriptor + "）兼顾实用与美观。材质耐用、做工精细。为居家空间提升质感与便利。");
        return templates.getOrDefault(category, templates.get("ELECTRONICS"));
    }

    private String capitalize(String s) {
        if (s == null || s.isEmpty()) return s;
        return Character.toUpperCase(s.charAt(0)) + s.substring(1).toLowerCase();
    }

    public List<ProductAttribute> generateAttributes(String category, Product product) {
        List<ProductAttribute> attrs = new ArrayList<>();
        long seed = Math.abs(product.getSearchKey().hashCode());
        List<String[]> groups = CATEGORY_ATTRIBUTES.getOrDefault(category, CATEGORY_ATTRIBUTES.get("ELECTRONICS"));
        int s = (int) seed;
        for (String[] g : groups) {
            String value = g.length == 2 ? g[1] : g[1 + (int)(Math.abs(s++) % (g.length - 1))];
            attrs.add(ProductAttribute.builder().product(product).name(g[0]).value(value).build());
        }
        return attrs;
    }

    public Product getOrCreateProduct(String searchKey, String query) {
        return productRepository.findBySearchKey(searchKey).orElseGet(() -> {
            Product saved = productRepository.save(generateProduct(searchKey, query));
            List<ProductAttribute> attrs = generateAttributes(saved.getCategory(), saved);
            productAttributeRepository.saveAll(attrs);
            return saved;
        });
    }

    public List<Product> generateProductList(String query, int count) {
        List<Product> products = new ArrayList<>();
        String base = normalizeSearchKey(query);
        for (int i = 0; i < count; i++) {
            final int idx = i;
            final String key = base + (idx == 0 ? "" : "_v" + idx);
            products.add(productRepository.findBySearchKey(key).orElseGet(() -> generateProduct(key, query + (idx > 0 ? " 款" + idx : ""))));
        }
        saveProductsAsync(products);
        return products;
    }

    @Async("asyncExecutor")
    public void saveProductsAsync(List<Product> products) {
        for (Product p : products) {
            if (p.getId() == null) {
                try {
                    Product saved = productRepository.save(p);
                    List<ProductAttribute> attrs = generateAttributes(saved.getCategory(), saved);
                    attrs.forEach(a -> a.setProduct(saved));
                    productAttributeRepository.saveAll(attrs);
                } catch (Exception e) {
                    log.warn("Async save failed for {}: {}", p.getSearchKey(), e.getMessage());
                }
            }
        }
    }
}