package com.brillo.testimonial;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@OpenAPIDefinition(info = @Info(title = "Testimonial Service API", version = "1.0", description = "Documentation for Testimonial Service API"))
public class TestimonialServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(TestimonialServiceApplication.class, args);
    }

}
