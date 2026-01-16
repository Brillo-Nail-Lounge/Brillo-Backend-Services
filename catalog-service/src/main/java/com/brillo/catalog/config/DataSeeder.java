package com.brillo.catalog.config;

import com.brillo.catalog.entity.Category;
import com.brillo.catalog.entity.ServiceItem;
import com.brillo.catalog.repository.CategoryRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Arrays;

@Configuration
public class DataSeeder {

    @Bean
    CommandLineRunner initDatabase(CategoryRepository repository) {
        return args -> {
            if (repository.count() == 0) {
                Category nail = Category.builder().name("Nail Services").description("Manicures and Pedicures")
                        .imageUrl("nail.jpg").build();
                Category spa = Category.builder().name("Spa Treatments").description("Relaxing Spa Services")
                        .imageUrl("spa.jpg").build();
                Category massage = Category.builder().name("Massage").description("Full Body Massage")
                        .imageUrl("massage.jpg").build();

                ServiceItem s1 = ServiceItem.builder().name("Classic Manicure").description("Basic nail care")
                        .price(25.0).durationMinutes(30).category(nail).build();
                ServiceItem s2 = ServiceItem.builder().name("Gel Pedicure").description("Long lasting gel").price(45.0)
                        .durationMinutes(45).category(nail).build();
                ServiceItem s3 = ServiceItem.builder().name("Facial").description("Rejuvenating facial").price(80.0)
                        .durationMinutes(60).category(spa).build();

                nail.setServices(Arrays.asList(s1, s2));
                spa.setServices(Arrays.asList(s3));

                repository.saveAll(Arrays.asList(nail, spa, massage));
            }
        };
    }
}
