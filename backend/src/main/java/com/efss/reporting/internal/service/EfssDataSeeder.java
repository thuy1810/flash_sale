package com.efss.reporting.internal.service;

import com.efss.campaign.CampaignDto;
import com.efss.campaign.CampaignFacade;
import com.efss.product.ProductDto;
import com.efss.product.ProductFacade;
import com.efss.shared.Role;
import com.efss.user.UserDto;
import com.efss.user.UserFacade;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Seeds 5 RBAC role accounts, 20 realistic electronics/home-appliance products,
 * and 3 Flash Sale campaigns (ACTIVE, UPCOMING, ENDED) idempotently on startup.
 */
@Component
public class EfssDataSeeder implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(EfssDataSeeder.class);

    private final UserFacade userFacade;
    private final ProductFacade productFacade;
    private final CampaignFacade campaignFacade;

    public EfssDataSeeder(UserFacade userFacade, ProductFacade productFacade, CampaignFacade campaignFacade) {
        this.userFacade = userFacade;
        this.productFacade = productFacade;
        this.campaignFacade = campaignFacade;
    }

    @Override
    public void run(ApplicationArguments args) {
        // 1. Seed 5 RBAC Role Accounts + 2 extra buyers for TC11 & concurrency tests
        UserDto admin = userFacade.ensureSeedUser("admin@example.com", "password123", "Quản trị viên Hệ thống", Role.ADMIN, true);
        userFacade.ensureSeedUser("merchandiser@example.com", "password123", "NV Kinh doanh Flash Sale", Role.MERCHANDISER, true);
        userFacade.ensureSeedUser("support@example.com", "password123", "NV Hỗ trợ Bán hàng", Role.SALES_SUPPORT, true);
        userFacade.ensureSeedUser("ops@example.com", "password123", "NV Vận hành Kho & Đơn", Role.OPERATIONS, true);
        userFacade.ensureSeedUser("user@example.com", "password123", "Nguyễn Văn Khách", Role.BUYER, true);
        userFacade.ensureSeedUser("user2@example.com", "password123", "Trần Thị B", Role.BUYER, true);
        userFacade.ensureSeedUser("user3@example.com", "password123", "Lê Văn C", Role.BUYER, true);

        // 2. Seed 20 Products across 6 categories & 13 brands
        record SeedSpec(String sku, String name, String cat, String brand, String supCode, String supName,
                        long orig, long sale, long floor, int alloc, int sold, int maxPerUser,
                        String img, String desc, Map<String, String> specs, String rating, int reviews, String badge) {}

        List<SeedSpec> catalog = List.of(
                // Product #1: 100 available stock, 0 sold, high per-user limit so concurrency test (20x6=120 > 100) works out of box
                new SeedSpec("SKU-APL-IP16PM", "iPhone 16 Pro Max 256GB Titan Sa Mạc Chính Hãng VN/A", "Điện thoại & Tablet", "Apple",
                        "SUP-APPLE", "Apple Vietnam Authorized", 34990000, 29490000, 25000000, 100, 0, 100,
                        "/images/products/phone-iphone.jpg",
                        "Siêu phẩm flagship Apple với khung Titan, chip A18 Pro 3nm, camera Fusion 48MP 4K 120fps và nút Camera Control.",
                        Map.of("Màn hình", "6.9 inch Super Retina XDR 120Hz", "Chip", "Apple A18 Pro 3nm", "Bộ nhớ", "256GB", "Bảo hành", "12 tháng Apple VN"),
                        "4.9", 428, "FLASH SALE"),
                new SeedSpec("SKU-SAM-S25U", "Samsung Galaxy S25 Ultra 5G 12GB/256GB Titan Xám", "Điện thoại & Tablet", "Samsung",
                        "SUP-SAMSUNG", "Samsung Electronics VN", 33990000, 25990000, 22000000, 80, 46, 3,
                        "/images/products/phone-samsung.jpg",
                        "Galaxy AI thế hệ mới trên khung Titan cao cấp, bút S-Pen tích hợp, camera 200MP OIS và màn hình AMOLED 2X.",
                        Map.of("Màn hình", "6.9 inch Dynamic AMOLED 2X", "Chip", "Snapdragon 8 Elite", "RAM/ROM", "12GB / 256GB", "Pin", "5000 mAh sạc 45W"),
                        "4.9", 312, "GIẢM SỐC"),
                new SeedSpec("SKU-LG-OLED55", "Smart Tivi OLED LG 4K 55 inch 55C4PSA Thế Hệ Mới", "Điện máy & Tivi", "LG",
                        "SUP-LG", "LG Electronics Vietnam", 36900000, 24490000, 20000000, 40, 28, 2,
                        "/images/products/tv-oled.jpg",
                        "Màn hình OLED evo tự phát sáng, bộ xử lý AI α9 Gen 7, âm thanh Dolby Atmos chuẩn rạp chiếu phim.",
                        Map.of("Kích thước", "55 inch 4K OLED evo", "Tần số quét", "120Hz / 144Hz Gaming", "Âm thanh", "40W Dolby Atmos", "Bảo hành", "24 tháng tại nhà"),
                        "4.9", 186, "GIẢM 34%"),
                new SeedSpec("SKU-PHI-HD9650", "Nồi Chiên Không Dầu Philips HD9650/91 Size XXL 7.3 Lít", "Gia dụng nhà bếp", "Philips",
                        "SUP-PHILIPS", "Philips Domestic Appliances VN", 6990000, 4290000, 3500000, 120, 94, 3,
                        "/images/products/kitchen-airfryer.jpg",
                        "Công nghệ Twin TurboStar tách đến 90% chất béo thừa, dung tích XXL 7.3L chiên nguyên con gà 1.4kg.",
                        Map.of("Dung tích", "7.3 Lít XXL", "Công suất", "2225W", "Công nghệ", "Rapid Air Twin TurboStar", "Bảo hành", "24 tháng toàn cầu"),
                        "4.8", 540, "BÁN CHẠY"),
                new SeedSpec("SKU-APL-MBA15M3", "MacBook Air M3 15 inch 16GB/512GB Chính Hãng Apple", "Laptop & Công nghệ", "Apple",
                        "SUP-APPLE", "Apple Vietnam Authorized", 37990000, 31990000, 27500000, 50, 32, 2,
                        "/images/products/laptop-macbook.jpg",
                        "Thiết kế nhôm nguyên khối siêu mỏng 11.5mm, màn hình Liquid Retina 15.3 inch, chip M3 pin 18 giờ.",
                        Map.of("Màn hình", "15.3 inch Liquid Retina", "Chip", "Apple M3", "RAM/SSD", "16GB / 512GB", "Trọng lượng", "1.51 kg"),
                        "5.0", 219, "FLASH SALE"),
                new SeedSpec("SKU-SNY-XM5", "Tai Nghe Chụp Tai Chống Ồn Sony WH-1000XM5 Chính Hãng", "Âm thanh & Phụ kiện", "Sony",
                        "SUP-SONY", "Sony Electronics VN", 8490000, 6290000, 5200000, 90, 59, 3,
                        "/images/products/audio-headphone.svg",
                        "Chống ồn chủ động 8 micro + bộ xử lý kép QN1 & V1, Hi-Res LDAC, pin 30 giờ.",
                        Map.of("Chống ồn", "ANC 8 micro QN1 & V1", "Pin", "30 giờ ANC", "Kết nối", "Bluetooth 5.2 Multipoint", "Trọng lượng", "250g"),
                        "4.9", 375, "HOT DEAL"),
                new SeedSpec("SKU-ELX-W10KG", "Máy Giặt Cửa Trước Electrolux Inverter 10 Kg EWF1024P5SB", "Điện máy & Tivi", "Electrolux",
                        "SUP-ELECTROLUX", "Electrolux Vietnam", 13990000, 9490000, 8000000, 45, 26, 2,
                        "/images/products/appliance-washer.jpg",
                        "Công nghệ UltraMix giữ màu vải, giặt hơi nước HygienicCare diệt 99.9% vi khuẩn, động cơ EcoInverter.",
                        Map.of("Khối lượng", "10 Kg", "Động cơ", "EcoInverter", "Tốc độ vắt", "1200 vòng/phút", "Bảo hành", "24 tháng máy, 10 năm động cơ"),
                        "4.8", 264, "GIẢM 32%"),
                new SeedSpec("SKU-DKN-FTKB25", "Điều Hòa Daikin Inverter 1 Chiều 9.200 BTU FTKB25YVMV", "Điện máy & Tivi", "Daikin",
                        "SUP-DAIKIN", "Daikin Vietnam", 11490000, 8990000, 7500000, 60, 38, 2,
                        "/images/products/appliance-ac.jpg",
                        "Làm lạnh nhanh Powerful, luồng gió Coanda, phin lọc Enzyme Blue PM2.5, tiết kiệm điện chuẩn 5 sao.",
                        Map.of("Công suất", "1 HP - 9.200 BTU", "Lọc khí", "Enzyme Blue + PM2.5", "Gas", "R32", "Bảo hành", "5 năm máy nén"),
                        "4.8", 412, "FLASH SALE"),
                new SeedSpec("SKU-DLG-ECAM220", "Máy Pha Cà Phê Tự Động DeLonghi Magnifica Start ECAM220", "Gia dụng nhà bếp", "DeLonghi",
                        "SUP-DELONGHI", "DeLonghi Vietnam", 17990000, 12990000, 10500000, 35, 24, 2,
                        "/images/products/kitchen-coffee.jpg",
                        "Xay hạt trực tiếp cối thép 13 cấp độ, áp suất 15 bar chuẩn Espresso Ý, vòi đánh sữa Cappuccino.",
                        Map.of("Áp suất", "15 Bar", "Công suất", "1450W Thermoblock", "Bình nước", "1.8 Lít", "Bảo hành", "12 tháng"),
                        "4.9", 138, "GIẢM 28%"),
                new SeedSpec("SKU-DYS-TP10", "Máy Lọc Không Khí Dyson Purifier Cool Gen1 TP10", "Chăm sóc sức khỏe", "Dyson",
                        "SUP-DYSON", "Dyson Vietnam", 14590000, 10990000, 9000000, 40, 26, 2,
                        "/images/products/health-purifier.svg",
                        "Màng lọc HEPA H13 thu giữ 99.95% bụi siêu mịn 0.1 micron, quạt không cánh Air Multiplier an toàn.",
                        Map.of("Bộ lọc", "HEPA H13 + Than hoạt tính", "Góc xoay", "350 độ", "Cảm biến", "PM2.5 & PM10", "Bảo hành", "24 tháng"),
                        "4.9", 194, "CHÍNH HÃNG"),
                new SeedSpec("SKU-RBR-S8MAXV", "Robot Hút Bụi Lau Nhà Roborock S8 MaxV Ultra Trạm Tự Động", "Chăm sóc sức khỏe", "Roborock",
                        "SUP-ROBOROCK", "Roborock Vietnam", 31990000, 23990000, 19500000, 30, 22, 2,
                        "/images/products/health-robot.svg",
                        "Lực hút 10.000Pa, cánh tay FlexiArm, Reactive AI 2.0, trạm sạc tự giặt giẻ nước nóng 60°C và sấy khô.",
                        Map.of("Lực hút", "10.000 Pa HyperForce", "Trạm sạc", "Giặt nóng 60°C + sấy khô", "Pin", "5200 mAh", "Bảo hành", "24 tháng"),
                        "5.0", 287, "FLASH SALE"),
                new SeedSpec("SKU-MSH-STAN3", "Loa Bluetooth Marshall Stanmore III Chính Hãng ASH", "Âm thanh & Phụ kiện", "Marshall",
                        "SUP-MARSHALL", "ASH Audio Vietnam", 9990000, 7890000, 6500000, 70, 45, 3,
                        "/images/products/audio-speaker.svg",
                        "Thiết kế Rock 'n' Roll cổ điển, công suất 80W Class D uy lực, nút chỉnh Bass/Treble bằng đồng.",
                        Map.of("Công suất", "80W Class D", "Kết nối", "Bluetooth 5.2, RCA, AUX", "Trọng lượng", "4.25 kg", "Bảo hành", "12 tháng 1 đổi 1"),
                        "4.9", 332, "BÁN CHẠY"),
                new SeedSpec("SKU-ASU-ZEN14", "Laptop ASUS Zenbook 14 OLED UX3405MA Ultra 7 / 16GB / 512GB", "Laptop & Công nghệ", "ASUS",
                        "SUP-ASUS", "ASUS Vietnam", 29990000, 24990000, 21000000, 50, 22, 2,
                        "/images/products/laptop-macbook.jpg",
                        "Ultrabook 1.2kg chuẩn quân đội, màn hình Lumina OLED 3K 120Hz, chip Intel Core Ultra 7 AI Boost NPU.",
                        Map.of("CPU", "Intel Core Ultra 7 155H", "Màn hình", "14 inch 3K OLED 120Hz", "RAM/SSD", "16GB / 512GB", "Pin", "75Wh"),
                        "4.8", 154, "GIẢM 17%"),
                new SeedSpec("SKU-APL-IPADM4", "iPad Pro M4 11 inch WiFi 256GB Ultra Retina XDR", "Điện thoại & Tablet", "Apple",
                        "SUP-APPLE", "Apple Vietnam Authorized", 28990000, 25490000, 22000000, 45, 18, 2,
                        "/images/products/phone-iphone.jpg",
                        "Mỏng nhất lịch sử chỉ 5.3mm, màn hình Tandem OLED Ultra Retina XDR, chip Apple M4 siêu mạnh.",
                        Map.of("Màn hình", "11 inch Tandem OLED 120Hz", "Chip", "Apple M4", "Độ mỏng", "5.3 mm", "Bảo hành", "12 tháng Apple VN"),
                        "4.9", 176, "MỚI"),
                new SeedSpec("SKU-PHI-NA231", "Nồi Chiên Không Dầu Hơi Nước Philips NA231/00 6.2 Lít", "Gia dụng nhà bếp", "Philips",
                        "SUP-PHILIPS", "Philips Domestic Appliances VN", 3890000, 2590000, 2000000, 100, 52, 4,
                        "/images/products/kitchen-airfryer.jpg",
                        "Cửa sổ kính quan sát món ăn trực tiếp, công nghệ RapidAir với 13 chế độ nấu linh hoạt.",
                        Map.of("Dung tích", "6.2 Lít", "Công suất", "1700W", "Nhiệt độ", "60°C – 200°C", "Bảo hành", "24 tháng"),
                        "4.7", 289, "GIÁ TỐT"),
                new SeedSpec("SKU-DLG-EC685", "Máy Pha Cà Phê Espresso Bán Tự Động DeLonghi Dedica EC685", "Gia dụng nhà bếp", "DeLonghi",
                        "SUP-DELONGHI", "DeLonghi Vietnam", 7490000, 5490000, 4500000, 60, 25, 2,
                        "/images/products/kitchen-coffee.jpg",
                        "Thân thép không gỉ siêu gọn chỉ 15cm, gia nhiệt Thermoblock sẵn sàng pha trong 40 giây.",
                        Map.of("Áp suất", "15 Bar", "Công suất", "1300W", "Bề ngang", "15 cm", "Bảo hành", "12 tháng"),
                        "4.8", 221, "GIẢM 27%"),
                new SeedSpec("SKU-SAM-Q70D65", "Smart Tivi Samsung QLED 4K 65 inch QA65Q70D AirSlim", "Điện máy & Tivi", "Samsung",
                        "SUP-SAMSUNG", "Samsung Electronics VN", 22900000, 15990000, 13000000, 40, 24, 2,
                        "/images/products/tv-oled.jpg",
                        "Quantum Dot 100% dải màu, thiết kế AirSlim siêu mỏng, tần số quét 120Hz Motion Xcelerator.",
                        Map.of("Kích thước", "65 inch 4K QLED", "Tần số quét", "120Hz", "Hệ điều hành", "Tizen OS", "Bảo hành", "24 tháng"),
                        "4.8", 203, "GIẢM 30%"),
                new SeedSpec("SKU-XIA-AP4PRO", "Máy Lọc Không Khí Xiaomi Smart Air Purifier 4 Pro", "Chăm sóc sức khỏe", "Xiaomi",
                        "SUP-XIAOMI", "Digiworld Xiaomi VN", 5490000, 3990000, 3200000, 110, 68, 4,
                        "/images/products/health-purifier.svg",
                        "CADR 500m³/h cho phòng 35–60m², màn hình OLED PM2.5, điều khiển Mi Home & giọng nói.",
                        Map.of("Diện tích", "35 – 60 m²", "Bộ lọc", "HEPA 3 lớp + Ion âm", "Độ ồn", "33.7 dB", "Bảo hành", "12 tháng"),
                        "4.8", 495, "BÁN CHẠY"),
                new SeedSpec("SKU-APL-APMAX", "Tai Nghe Bluetooth Chống Ồn Apple AirPods Max USB-C", "Âm thanh & Phụ kiện", "Apple",
                        "SUP-APPLE", "Apple Vietnam Authorized", 13990000, 12490000, 10500000, 35, 14, 2,
                        "/images/products/audio-headphone.svg",
                        "Âm thanh không gian Spatial Audio, chống ồn chủ động gấp 2 lần, chế độ Xuyên Âm và cổng USB-C.",
                        Map.of("Chip", "Apple H1 kép", "Pin", "20 giờ ANC", "Cổng sạc", "USB-C", "Bảo hành", "12 tháng Apple VN"),
                        "4.9", 162, "CAO CẤP"),
                new SeedSpec("SKU-MSH-EMB3", "Loa Di Động Marshall Emberton III Chống Nước IP67", "Âm thanh & Phụ kiện", "Marshall",
                        "SUP-MARSHALL", "ASH Audio Vietnam", 5390000, 4190000, 3400000, 80, 51, 3,
                        "/images/products/audio-speaker.svg",
                        "Âm thanh đa hướng 360° True Stereophonic, chống nước IP67, pin 32+ giờ nghe liên tục.",
                        Map.of("Chống nước", "IP67", "Pin", "32+ giờ", "Kết nối", "Bluetooth 5.3 LE Audio", "Trọng lượng", "0.67 kg"),
                        "4.8", 247, "FLASH SALE")
        );

        List<ProductDto> seededProducts = new ArrayList<>();
        for (SeedSpec s : catalog) {
            seededProducts.add(productFacade.ensureSeedProduct(
                    s.sku(), s.name(), s.cat(), s.brand(), s.supCode(), s.supName(),
                    BigDecimal.valueOf(s.orig()), BigDecimal.valueOf(s.floor()), s.alloc() + 100,
                    s.img(), s.desc(), s.specs(), new BigDecimal(s.rating()), s.reviews(), s.badge()
            ));
        }

        // 3. Seed 3 Flash Sale Campaigns (ACTIVE, UPCOMING, ENDED)
        Instant now = Instant.now();
        CampaignDto activeCampaign = campaignFacade.ensureSeedCampaign(
                "flash-sale-sieu-hoi-cong-nghe",
                "Siêu Hội Flash Sale Công Nghệ & Điện Máy 2026",
                now.minus(1, ChronoUnit.HOURS),
                now.plus(7, ChronoUnit.DAYS),
                "ACTIVE",
                admin.id()
        );

        CampaignDto upcomingCampaign = campaignFacade.ensureSeedCampaign(
                "flash-sale-khung-gio-vang-20h",
                "Flash Sale Khung Giờ Vàng Đêm Nay (Giảm Tới 38%)",
                now.plus(3, ChronoUnit.HOURS),
                now.plus(9, ChronoUnit.HOURS),
                "UPCOMING",
                admin.id()
        );

        CampaignDto endedCampaign = campaignFacade.ensureSeedCampaign(
                "flash-sale-sang-hom-qua",
                "Flash Sale Chớp Nhoáng Đợt Trước (Đã Kết Thúc)",
                now.minus(12, ChronoUnit.HOURS),
                now.minus(4, ChronoUnit.HOURS),
                "ENDED",
                admin.id()
        );

        // Attach all 20 products to ACTIVE campaign
        for (int i = 0; i < catalog.size(); i++) {
            SeedSpec s = catalog.get(i);
            ProductDto p = seededProducts.get(i);
            campaignFacade.ensureSeedCampaignItem(
                    activeCampaign.id(), p.id(), BigDecimal.valueOf(s.sale()),
                    s.maxPerUser(), s.alloc(), s.sold()
            );
        }

        // Attach 6 items to UPCOMING campaign & 4 items to ENDED campaign
        for (int i = 0; i < 6; i++) {
            SeedSpec s = catalog.get(i);
            ProductDto p = seededProducts.get(i);
            campaignFacade.ensureSeedCampaignItem(
                    upcomingCampaign.id(), p.id(), BigDecimal.valueOf(s.sale()), 2, 30, 0
            );
        }
        for (int i = 6; i < 10; i++) {
            SeedSpec s = catalog.get(i);
            ProductDto p = seededProducts.get(i);
            campaignFacade.ensureSeedCampaignItem(
                    endedCampaign.id(), p.id(), BigDecimal.valueOf(s.sale()), 2, 20, 20
            );
        }

        log.info("EFSS DataSeeder ready: 5 RBAC roles, {} products, 3 campaigns (ACTIVE, UPCOMING, ENDED).", seededProducts.size());
    }
}
