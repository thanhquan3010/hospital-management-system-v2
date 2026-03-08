package com.hms.shared.api;

import com.hms.shared.infrastructure.ui.UiEventStreamService;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/v1/events")
public class UiEventStreamController {
    private final UiEventStreamService uiEventStreamService;

    public UiEventStreamController(UiEventStreamService uiEventStreamService) {
        this.uiEventStreamService = uiEventStreamService;
    }

    @GetMapping("/stream")
    public SseEmitter stream() {
        return uiEventStreamService.subscribe();
    }
}

