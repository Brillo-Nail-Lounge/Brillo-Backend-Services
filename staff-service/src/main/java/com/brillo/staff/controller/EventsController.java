package com.brillo.staff.controller;

import com.brillo.staff.security.CurrentStaff;
import com.brillo.staff.service.SseService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/staff/events")
public class EventsController {

    private final SseService sseService;

    public EventsController(SseService sseService) {
        this.sseService = sseService;
    }

    @GetMapping(produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter events(HttpServletRequest request) {
        return sseService.connect(CurrentStaff.from(request));
    }
}
