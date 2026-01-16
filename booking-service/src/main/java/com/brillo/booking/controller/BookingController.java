package com.brillo.booking.controller;

import com.brillo.booking.dto.BookingRequest;
import com.brillo.booking.entity.Booking;
import com.brillo.booking.repository.BookingRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/bookings")
public class BookingController {

    @Autowired
    private BookingRepository bookingRepository;

    @PostMapping
    public ResponseEntity<Booking> createBooking(@RequestBody BookingRequest request) {
        Booking booking = Booking.builder()
                .userId(request.getUserId())
                .serviceId(request.getServiceId())
                .bookingTime(request.getBookingTime())
                .status("CONFIRMED")
                .build();
        return ResponseEntity.ok(bookingRepository.save(booking));
    }

    @GetMapping
    public List<Booking> getBookings(@RequestParam(required = false) Long userId) {
        if (userId != null) {
            return bookingRepository.findByUserId(userId);
        }
        return bookingRepository.findAll();
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> cancelBooking(@PathVariable Long id) {
        if (bookingRepository.existsById(id)) {
            bookingRepository.deleteById(id);
            return ResponseEntity.ok("Booking cancelled");
        }
        return ResponseEntity.notFound().build();
    }
}
