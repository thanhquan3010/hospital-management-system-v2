package com.hms.encounter.api;

import java.util.UUID;

import com.hms.shared.infrastructure.ui.UiEventStreamService;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/v1/encounters")
public class EncounterStreamController {
    private final UiEventStreamService uiEventStreamService;

    public EncounterStreamController(UiEventStreamService uiEventStreamService) {
        this.uiEventStreamService = uiEventStreamService;
    }

    @GetMapping("/stream")
    public SseEmitter streamWorklist() {
        return uiEventStreamService.subscribe();
    }

    @GetMapping("/{encounterId}/stream")
    public SseEmitter streamEncounter(@PathVariable UUID encounterId) {
        return uiEventStreamService.subscribe();
    }
}
