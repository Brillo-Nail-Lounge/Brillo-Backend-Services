package com.brillo.catalog.config;

import com.brillo.catalog.entity.Category;
import com.brillo.catalog.entity.ServiceItem;
import com.brillo.catalog.repository.CategoryRepository;
import com.brillo.catalog.repository.ServiceItemRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * Seeds the eight services used by the customer apps. imageUrl values are
 * image keys mapped to bundled drawables by the Android client.
 */
@Configuration
public class DataSeeder {

    @Bean
    CommandLineRunner initDatabase(
            CategoryRepository categoryRepository,
            ServiceItemRepository serviceItemRepository) {
        return args -> {
            if (serviceItemRepository.count() > 0) {
                return;
            }

            Category nail = categoryRepository.findAll().stream()
                    .filter(category -> "Nail Services".equals(category.getName()))
                    .findFirst()
                    .orElseGet(() -> categoryRepository.save(Category.builder()
                            .name("Nail Services")
                            .description("Manicures and Pedicures")
                            .imageUrl("nail.jpg")
                            .build()));

            Category spa = categoryRepository.findAll().stream()
                    .filter(category -> "Spa Treatments".equals(category.getName()))
                    .findFirst()
                    .orElseGet(() -> categoryRepository.save(Category.builder()
                            .name("Spa Treatments")
                            .description("Relaxing Spa Services")
                            .imageUrl("spa.jpg")
                            .build()));

            serviceItemRepository.saveAll(List.of(
                    service("Classic Manicure", "Nail shaping, cuticle care, and polish.",
                            850.0, 45, "service_classic_manicure", "Sarah Jenkins", 0, nail),
                    service("Gel Pedicure", "Long-lasting gel polish pedicure.",
                            1200.0, 60, "service_gel_pedicure", "Mia Kapoor", 1, nail),
                    service("Nail Art", "Custom nail art design per finger.",
                            150.0, 30, "service_nail_art", "Olivia Chen", 2, nail),
                    service("Acrylic Extensions", "Full set of acrylic extensions.",
                            2500.0, 90, "service_acrylic_extensions", "Mia Kapoor", 3, nail),
                    service("Spa Manicure", "Exfoliation, mask, and massage.",
                            1500.0, 60, "service_spa_manicure", "Olivia Chen", 4, spa),
                    service("Paraffin Wax", "Moisturizing wax treatment.",
                            600.0, 30, "service_paraffin_wax", "Sarah Jenkins", 5, spa),
                    service("French Tips", "Classic French tip style.",
                            900.0, 45, "service_french_tips", "Emma Rossi", 6, nail),
                    service("Nail Repair", "Single nail repair service.",
                            200.0, 20, "service_nail_repair", "Emma Rossi", 7, nail)));
        };
    }

    private static ServiceItem service(
            String name,
            String description,
            double price,
            int durationMinutes,
            String imageKey,
            String stylistName,
            int sortOrder,
            Category category) {
        return ServiceItem.builder()
                .name(name)
                .description(description)
                .price(price)
                .durationMinutes(durationMinutes)
                .imageUrl(imageKey)
                .stylistName(stylistName)
                .sortOrder(sortOrder)
                .category(category)
                .build();
    }
}
