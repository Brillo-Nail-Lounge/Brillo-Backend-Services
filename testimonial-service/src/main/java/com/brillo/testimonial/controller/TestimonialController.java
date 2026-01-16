package com.brillo.testimonial.controller;

import com.brillo.testimonial.entity.Testimonial;
import com.brillo.testimonial.repository.TestimonialRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/testimonials")
public class TestimonialController {

    @Autowired
    private TestimonialRepository testimonialRepository;

    @GetMapping
    public List<Testimonial> getAllTestimonials() {
        return testimonialRepository.findAll();
    }

    @PostMapping
    public Testimonial createTestimonial(@RequestBody Testimonial testimonial) {
        testimonial.setCreatedDate(LocalDateTime.now());
        return testimonialRepository.save(testimonial);
    }
}
