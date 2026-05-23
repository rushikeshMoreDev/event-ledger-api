package com.eventledger.api.EventController;

import com.eventledger.api.dto.request.EventRequest;
import com.eventledger.api.dto.response.BalanceResponse;
import com.eventledger.api.dto.response.EventResponse;
import com.eventledger.api.service.EventService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Slf4j
public class EventController {

    private final EventService eventService;

    @PostMapping("/events")
    public ResponseEntity<EventResponse> submitEvent(
            @Valid @RequestBody EventRequest request) {
        log.info("POST /events - eventId: {}", request.getEventId());
        EventResponse response = eventService.submitEvent(request);

        // if duplicate, return 200 OK; if new, return 201 Created
        boolean isDuplicate = response.getEventId().equals(request.getEventId())
                && response.getReceivedAt() != null;

        return ResponseEntity
                .status(isDuplicate ? HttpStatus.OK : HttpStatus.CREATED)
                .body(response);
    }

    @GetMapping("/events/{id}")
    public ResponseEntity<EventResponse> getEventById(@PathVariable String id) {
        log.info("GET /events/{}", id);
        return ResponseEntity.ok(eventService.getEventById(id));
    }

    @GetMapping("/events")
    public ResponseEntity<List<EventResponse>> getEventsByAccount(
            @RequestParam String account) {
        log.info("GET /events?account={}", account);
        return ResponseEntity.ok(eventService.getEventsByAccount(account));
    }

    @GetMapping("/accounts/{accountId}/balance")
    public ResponseEntity<BalanceResponse> getBalance(
            @PathVariable String accountId) {
        log.info("GET /accounts/{}/balance", accountId);
        return ResponseEntity.ok(eventService.getBalanceByAccount(accountId));
    }
}