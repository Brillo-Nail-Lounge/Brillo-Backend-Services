package com.brillo.catalog.config;

import com.brillo.catalog.entity.CatalogMeta;
import com.brillo.catalog.entity.CatalogOffer;
import com.brillo.catalog.entity.Category;
import com.brillo.catalog.entity.ServiceItem;
import com.brillo.catalog.entity.StudioProfile;
import com.brillo.catalog.repository.CatalogMetaRepository;
import com.brillo.catalog.repository.CatalogOfferRepository;
import com.brillo.catalog.repository.CategoryRepository;
import com.brillo.catalog.repository.ServiceItemRepository;
import com.brillo.catalog.repository.StudioProfileRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Seeds the Luxe Prism Studio brochure catalog once: every bookable variant is
 * a MAIN row grouped by groupKey, included/paid products are ADD_ON rows, and
 * offers/studio live in their own editable tables. A catalog_meta marker
 * prevents seeding from overwriting owner-managed changes after restarts.
 */
@Configuration
public class DataSeeder {

    private static final String STYLIST = "Smriti Bhaskaram";
    private static final String SEEDED_KEY = "brochure-catalog";
    private static final String SEEDED_VALUE = "v1";

    @Bean
    CommandLineRunner initDatabase(
            CategoryRepository categoryRepository,
            ServiceItemRepository serviceItemRepository,
            CatalogOfferRepository offerRepository,
            StudioProfileRepository studioRepository,
            CatalogMetaRepository metaRepository) {
        return args -> {
            if (metaRepository.existsById(SEEDED_KEY)) {
                return;
            }

            boolean hasCategories = categoryRepository.count() > 0;
            boolean hasItems = serviceItemRepository.count() > 0;

            // Fresh database: insert the full brochure catalog. Existing
            // pre-admin databases already hold these rows, so keep them intact
            // and only backfill the newly added offers and studio tables.
            if (!hasCategories && !hasItems) {
                SeedBuilder seed = new SeedBuilder();
                seed.brochure();
                categoryRepository.saveAll(seed.categories.values());
                serviceItemRepository.saveAll(seed.items);
            }

            if (offerRepository.count() == 0) {
                seedOffers(offerRepository);
            }
            if (studioRepository.count() == 0) {
                seedStudio(studioRepository);
            }
            metaRepository.save(CatalogMeta.builder()
                    .metaKey(SEEDED_KEY)
                    .metaValue(SEEDED_VALUE)
                    .build());
        };
    }

    private static void seedOffers(CatalogOfferRepository offerRepository) {
        offerRepository.saveAll(List.of(
                CatalogOffer.builder()
                        .badge("5% OFF")
                        .title("First Booking")
                        .description("Get 5% off your first booking on any single main service over ₹2,000.")
                        .discountPercent(5.0)
                        .minServices(1)
                        .minOrderAmount(2000.0)
                        .firstBookingOnly(true)
                        .categoryKeys("")
                        .active(true)
                        .sortOrder(1)
                        .build(),
                CatalogOffer.builder()
                        .badge("5% OFF")
                        .title("Two-Service Combo")
                        .description("Get 5% off any two main service combo on the final price. Add-ons not included.")
                        .discountPercent(5.0)
                        .minServices(2)
                        .minOrderAmount(0.0)
                        .firstBookingOnly(false)
                        .categoryKeys("")
                        .active(true)
                        .sortOrder(2)
                        .build(),
                CatalogOffer.builder()
                        .badge("10% OFF")
                        .title("Three-Service Combo")
                        .description("Get 10% off any three main service combo on the final price (Make-up + Nail + Hair).")
                        .discountPercent(10.0)
                        .minServices(3)
                        .minOrderAmount(0.0)
                        .firstBookingOnly(false)
                        .categoryKeys("")
                        .active(true)
                        .sortOrder(3)
                        .build()));
    }

    private static void seedStudio(StudioProfileRepository studioRepository) {
        studioRepository.save(StudioProfile.builder()
                .id(1L)
                .name("Luxe Prism Studio")
                .tagline("Door Step Luxury Services")
                .artist("Smriti Bhaskaram")
                .phone("+91 9102430234")
                .instagram("@luxeprismstudio.hyd")
                .specialties(String.join(",",
                        "Bridal Makeup",
                        "Reception Looks",
                        "Party Makeup",
                        "Engagement Glam",
                        "Editorial & Fashion",
                        "Occasion Styling"))
                .build());
    }

    private static class SeedBuilder {

        private final Map<String, Category> categories = new LinkedHashMap<>();
        private final List<ServiceItem> items = new ArrayList<>();
        private int order = 0;

        void brochure() {
            Category makeup = category(
                    "makeup",
                    "Make-up",
                    "Professional make-up services for every occasion.",
                    "service_makeup");
            seedMakeup(makeup);

            Category nailExtensions = category(
                    "nail-extensions",
                    "Nail Extensions",
                    "Acrylic, gel, press-on and tip extensions in any shape or length.",
                    "service_acrylic_extensions");
            seedNailExtensions(nailExtensions);

            Category nailArt = category(
                    "nail-art",
                    "Nail Art",
                    "From minimal accents to full 3D charm sets.",
                    "service_nail_art");
            seedNailArt(nailArt);

            Category hair = category(
                    "hair",
                    "Hair Styling",
                    "Buns, braids, curls, straightening and finishing add-ons.",
                    "service_hair");
            seedHair(hair);

            Category saree = category(
                    "saree",
                    "Saree Draping",
                    "Saree draping, dupatta setting and accessory styling.",
                    "service_saree");
            seedSaree(saree);
        }

        private Category category(String key, String name, String description, String imageUrl) {
            Category category = Category.builder()
                    .categoryKey(key)
                    .name(name)
                    .description(description)
                    .imageUrl(imageUrl)
                    .sortOrder(categories.size() + 1)
                    .build();
            categories.put(key, category);
            return category;
        }

        private void seedMakeup(Category cat) {
            String image = "service_makeup";
            int duration = 60;

            group(cat, "makeup-glamour", "Glamour Look",
                    "Soft, luminous glamour make-up tailored to your outfit and occasion.",
                    image, duration,
                    variant("Light Eye & Lip", 2199),
                    variant("Bold Eye & Lip", 2399));
            group(cat, "makeup-western", "Western Look",
                    "Contemporary western finish with sculpted eyes and a polished lip.",
                    image, duration,
                    variant("Light Eye & Lip", 2499),
                    variant("Bold Eye & Lip", 2799));
            group(cat, "makeup-hd", "HD Makeup",
                    "Camera-ready HD base that looks flawless in person and on film.",
                    image, duration,
                    variant("Light Eye & Lip", 3299),
                    variant("Bold Eye & Lip", 3599));
            group(cat, "makeup-matt", "Matt Makeup",
                    "Oil-free matte finish designed to stay fresh through long events.",
                    image, duration,
                    variant("Light Eye & Lip", 3899),
                    variant("Bold Eye & Lip", 4199));
            group(cat, "makeup-glow-dewy", "Glow/Dewy Makeup",
                    "Lit-from-within dewy skin with luminous highlights.",
                    image, duration,
                    variant("Light Eye & Lip", 4099),
                    variant("Bold Eye & Lip", 4299));
            group(cat, "makeup-no-makeup", "No Makeup Look",
                    "Barely-there enhancement that lets your natural features shine.",
                    image, duration,
                    variant("Light Eye & Lip", 4499),
                    variant("Bold Eye & Lip", 4699));
            group(cat, "makeup-party", "Party Makeup",
                    "Statement eyes, glowing skin and a bold finish for every celebration.",
                    image, duration,
                    variant("Light Eye & Lip", 4899),
                    variant("Bold Eye & Lip", 5099));
            group(cat, "makeup-sangeet", "Sangeet Makeup",
                    "Dance-proof glam with long-wear eyes and a sweat-resistant base.",
                    image, 90,
                    variant("Light Eye & Lip", 8099),
                    variant("Bold Eye & Lip", 8499));
            group(cat, "makeup-haldi-mehendi", "Haldi/Mehendi Makeup",
                    "Fresh, vibrant daytime artistry for haldi and mehendi celebrations.",
                    image, 90,
                    variant("Light Eye & Lip", 9499),
                    variant("Bold Eye & Lip", 9899));
            group(cat, "makeup-engagement", "Engagement Makeup",
                    "Radiant engagement glam with soft definition and timeless elegance.",
                    image, 120,
                    variant("Light Eye & Lip", 12499),
                    variant("Bold Eye & Lip", 13599));
            group(cat, "makeup-reception", "Reception Makeup",
                    "Elevated reception look with luminous skin and statement eyes.",
                    image, 120,
                    variant("Light Eye & Lip", 14999),
                    variant("Bold Eye & Lip", 15599));
            group(cat, "makeup-pre-wedding", "Pre-Wedding Makeup",
                    "Refined pre-wedding glam for shoots, cocktails and family functions.",
                    image, 120,
                    variant("Light Eye & Lip", 17999),
                    variant("Bold Eye & Lip", 19499));
            group(cat, "makeup-bridal", "Bridal Makeup",
                    "Signature bridal artistry with premium products and a flawless long-wear base.",
                    image, 150,
                    variant("Light Eye & Lip", 25599),
                    variant("Bold Eye & Lip", 28599));

            addOn(cat, "False Eye Lashes", 0, true, "Included with every make-up service");
            addOn(cat, "Premium Skin Prep", 0, true, "Included with every make-up service");
            addOn(cat, "Mars", 0, true, "Included product range");
            addOn(cat, "Swiss Beauty", 0, true, "Included product range");
            addOn(cat, "Maybelline", 0, true, "Included product range");
            addOn(cat, "Sugar", 0, true, "Included product range");
            addOn(cat, "PAC", 0, true, "Included product range");
            addOn(cat, "Nyx", 499, false, "Premium product upgrade");
            addOn(cat, "MAC", 499, false, "Matt, Dewy & Locked Makeup");
            addOn(cat, "Huda Beauty", 1099, false, "Matt, Sweat Proof");
            addOn(cat, "Fenty Beauty", 1499, false, "Sweat & Waterproof, Diamond shimmers");
            addOn(cat, "Anastasia Beverly Hills", 1499, false, "Sweat & Waterproof");
        }

        private void seedNailExtensions(Category cat) {
            String image = "service_acrylic_extensions";
            group(cat, "nail-acrylic-gel-extension", "Nail Acrylic/Gel Extension",
                    "Full acrylic or gel extension set in your chosen length. Matt/gloss top coat and cuticle oil included.",
                    image, 90,
                    variant("Short", 2099),
                    variant("Medium", 2199),
                    variant("Long", 2299));
            group(cat, "nail-press-on", "Nail Press-On Extension (Any Shape)",
                    "Press-on extensions customised to any shape.",
                    image, 60,
                    variant(null, 1299));
            group(cat, "nail-tip-extension", "Nail Tip Extension (Any Length)",
                    "Tip extensions shaped and finished to any length.",
                    image, 90,
                    variant(null, 1599));

            addOn(cat, "Matt / Gloss Top Coat", 0, true,
                    "Included with acrylic & gel extensions");
            addOn(cat, "Cuticle Oil", 0, true,
                    "Included with acrylic & gel extensions");
        }

        private void seedNailArt(Category cat) {
            String image = "service_nail_art";
            String withExtensions = "With Extensions";
            String withoutExtensions = "Without Extensions";

            group(cat, "nail-art-removable-polish-full", "Plain Easy Removable Polish (Full)",
                    "Full-coverage easy removable polish for a clean, glossy finish.",
                    image, 30,
                    variant(withExtensions, 99),
                    variant(withoutExtensions, 99));
            group(cat, "nail-art-removable-polish-art", "Removable Polish Art (Per Nail)",
                    "Hand-painted removable polish art, priced per nail.",
                    image, 30,
                    variant(withExtensions, 30),
                    variant(withoutExtensions, 39));
            group(cat, "nail-art-metallic-foil", "Metallic Foil (Per Nail)",
                    "Liquid metallic foil accents, priced per nail.",
                    image, 30,
                    variant(withExtensions, 139),
                    variant(withoutExtensions, 169));
            group(cat, "nail-art-gel-polish", "Gel Polish (Plain Colour / Full)",
                    "Full gel polish in a plain colour. Included with extensions.",
                    image, 45,
                    includedVariant(withExtensions),
                    variant(withoutExtensions, 999));
            group(cat, "nail-art-french-tip", "Full French Tip",
                    "Classic full French tip manicure.",
                    image, 60,
                    variant(withExtensions, 799),
                    unavailableVariant(withoutExtensions, "NA / ₹99"));
            group(cat, "nail-art-ombre", "Full Ombre",
                    "Seamless ombre blend across all nails.",
                    image, 60,
                    variant(withExtensions, 899),
                    unavailableVariant(withoutExtensions, "NA / ₹109"));
            group(cat, "nail-art-glitter-dust", "Full Glitter Dust",
                    "Full-set glitter dust finish.",
                    image, 60,
                    variant(withExtensions, 999),
                    unavailableVariant(withoutExtensions, "NA / ₹129"));
            group(cat, "nail-art-3d-sticker", "Full 3D Sticker Art",
                    "Full set of 3D sticker nail art.",
                    image, 60,
                    variant(withExtensions, 1099),
                    unavailableVariant(withoutExtensions, "NA / ₹149"));
            group(cat, "nail-art-3d-flower-charm", "Full 3D Flower Charm Art",
                    "Sculpted 3D flower charms across the full set.",
                    image, 60,
                    variant(withExtensions, 1399),
                    unavailableVariant(withoutExtensions, "NA / ₹169"));
            group(cat, "nail-art-3d-pearl-charm", "Full 3D Pearl Charm Art",
                    "3D pearl charm detailing across all nails.",
                    image, 60,
                    variant(withExtensions, 1399),
                    unavailableVariant(withoutExtensions, "NA / ₹189"));
            group(cat, "nail-art-chrome", "Full Chrome",
                    "Mirror-finish full chrome nails.",
                    image, 60,
                    variant(withExtensions, 1499),
                    unavailableVariant(withoutExtensions, "NA"));
            group(cat, "nail-art-cat-eye", "Full Cat Eye Polish",
                    "Magnetic cat eye polish across the full set.",
                    image, 60,
                    variant(withExtensions, 1699),
                    unavailableVariant(withoutExtensions, "NA"));
            group(cat, "nail-art-diamond-glitter-gel", "Diamond Glitter Gel Polish",
                    "Gel polish layered with diamond glitter shimmer.",
                    image, 60,
                    variant(withExtensions, 1799),
                    unavailableVariant(withoutExtensions, "NA"));
        }

        private void seedHair(Category cat) {
            String image = "service_hair";
            group(cat, "hair-basic", "Basic Hair Styling",
                    "Pony tails, basic bun and braids. Includes hair stick gel.",
                    image, 30,
                    variant(null, 699));
            group(cat, "hair-straightening", "Straightening",
                    "Hair straightening with flat iron, includes any styling finish.",
                    image, 45,
                    variant("Iron + Any Styling", 1399));
            group(cat, "hair-curling", "Hair Curling",
                    "Long-lasting curls finished with heat protection.",
                    image, 45,
                    variant("Wavy", 1699),
                    variant("Curly", 1999),
                    variant("Coily", 2499));

            addOn(cat, "Heat Protection Serum", 199, false, "Hair styling add-on");
            addOn(cat, "Hair Smoothening Serum (Anti-Frizz)", 299, false, "Hair styling add-on");
            addOn(cat, "Extreme Hold Setting Spray", 399, false, "Hair styling add-on");
            addOn(cat, "Hair Curl Enhance Gel", 699, false, "Hair styling add-on");
            addOn(cat, "Wet Hair Look Gel", 899, false, "Hair styling add-on");
            addOn(cat, "Deep Detangling & Prep Surcharge", 299, false,
                    "Surcharge for deeply tangled hair");
            addOn(cat, "Hair Stick Gel", 0, true, "Included with Basic Hair Styling");
        }

        private void seedSaree(Category cat) {
            String image = "service_saree";
            group(cat, "saree-draping", "Premium Saree Draping / Dupatta Setting",
                    "Precise, photo-ready saree draping or dupatta setting.",
                    image, 30,
                    variant(null, 799));
            group(cat, "saree-jewelry-styling", "Jewelry Styling & Hair Accessory Securing",
                    "Jewelry styling and hair accessory securing with Maang Tikkas, Matha Pattis and fresh flowers/gajras.",
                    image, 20,
                    variant(null, 399));
        }

        private void group(
                Category cat,
                String groupKey,
                String groupName,
                String description,
                String imageUrl,
                int durationMinutes,
                Variant... variants) {
            List<Variant> variantList = List.of(variants);
            for (int index = 0; index < variantList.size(); index++) {
                Variant variant = variantList.get(index);
                String displayName = variant.label() == null
                        ? groupName
                        : groupName + " (" + variant.label() + ")";
                items.add(ServiceItem.builder()
                        .name(displayName)
                        .description(description)
                        .price(variant.price())
                        .priceLabel(variant.priceLabel())
                        .durationMinutes(durationMinutes)
                        .imageUrl(imageUrl)
                        .stylistName(STYLIST)
                        .sortOrder(++order)
                        .categoryKey(cat.getCategoryKey())
                        .groupKey(groupKey)
                        .groupName(groupName)
                        .variantLabel(variant.label())
                        .variantOrder(index)
                        .kind("MAIN")
                        .available(variant.available())
                        .included(variant.included())
                        .category(cat)
                        .build());
            }
        }

        private void addOn(
                Category cat,
                String name,
                double price,
                boolean included,
                String detail) {
            items.add(ServiceItem.builder()
                    .name(name)
                    .description(detail == null ? name : detail)
                    .detail(detail)
                    .price(included ? 0.0 : price)
                    .included(included)
                    .available(true)
                    .imageUrl(cat.getImageUrl())
                    .stylistName(STYLIST)
                    .sortOrder(++order)
                    .categoryKey(cat.getCategoryKey())
                    .kind("ADD_ON")
                    .category(cat)
                    .build());
        }

        private static Variant variant(String label, double price) {
            return new Variant(label, price, false, true, null);
        }

        private static Variant includedVariant(String label) {
            return new Variant(label, 0.0, true, true, "Included");
        }

        private static Variant unavailableVariant(String label, String priceLabel) {
            return new Variant(label, 0.0, false, false, priceLabel);
        }
    }

    private record Variant(
            String label,
            Double price,
            boolean included,
            boolean available,
            String priceLabel) {
    }
}
