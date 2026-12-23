package com.brillo.booking.controller;

import com.brillo.booking.dto.BookingDto;
import com.brillo.booking.dto.BookingEnvelopeResponse;
import com.brillo.booking.dto.BookingsResponse;
import com.brillo.booking.dto.CreateBookingRequest;
import com.brillo.booking.dto.UpcomingBookingResponse;
import com.brillo.booking.security.CurrentCustomer;
import com.brillo.booking.service.BookingService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/bookings")
public class BookingController {

    private final BookingService bookingService;

    public BookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @GetMapping("/upcoming")
    public UpcomingBookingResponse upcoming(HttpServletRequest request) {
        String userId = CurrentCustomer.from(request).userId();
        return new UpcomingBookingResponse(bookingService.upcoming(userId));
    }

    @GetMapping
    public BookingsResponse list(
            @RequestParam(required = false) String start,
            @RequestParam(required = false) String end,
            HttpServletRequest request) {
        String userId = CurrentCustomer.from(request).userId();
        return new BookingsResponse(bookingService.list(userId, start, end));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BookingEnvelopeResponse create(
            @RequestBody(required = false) CreateBookingRequest body,
            HttpServletRequest request) {
        CurrentCustomer customer = CurrentCustomer.from(request);
        BookingDto booking = bookingService.create(
                customer.userId(), customer.email(), customer.name(), body);
        return new BookingEnvelopeResponse(booking);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancel(@PathVariable String id, HttpServletRequest request) {
        String userId = CurrentCustomer.from(request).userId();
        bookingService.cancel(userId, id);
    }
}
