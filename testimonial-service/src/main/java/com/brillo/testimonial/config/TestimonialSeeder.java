package com.brillo.testimonial.config;

import com.brillo.testimonial.entity.Testimonial;
import com.brillo.testimonial.repository.TestimonialRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import java.time.LocalDateTime;
import java.util.Arrays;

@Configuration
public class TestimonialSeeder {

    @Bean
    CommandLineRunner initTestimonials(TestimonialRepository repository) {
        return args -> {
            if (repository.count() == 0) {
                Testimonial t1 = Testimonial.builder().username("Sarah J.")
                        .content("Amazing service! My nails look perfect.").rating(5).createdDate(LocalDateTime.now())
                        .build();
                Testimonial t2 = Testimonial.builder().username("Mike R.")
                        .content("Great atmosphere and professional staff.").rating(4).createdDate(LocalDateTime.now())
                        .build();
                Testimonial t3 = Testimonial.builder().username("Emily W.").content("Best spa day ever.").rating(5)
                        .createdDate(LocalDateTime.now()).build();

                repository.saveAll(Arrays.asList(t1, t2, t3));
            }
        };
    }
}
