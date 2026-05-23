package com.eventledger.api.service.impl;

import com.eventledger.api.dto.request.EventRequest;
import com.eventledger.api.dto.response.BalanceResponse;
import com.eventledger.api.dto.response.EventResponse;
import com.eventledger.api.exception.EventNotFoundException;
import com.eventledger.api.model.Event;
import com.eventledger.api.repository.EventRepository;
import com.eventledger.api.service.EventService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class EventServiceImpl implements EventService {

    private final EventRepository eventRepository;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional
    public EventResponse submitEvent(EventRequest request) {
        // Idempotency check
        if (eventRepository.existsByEventId(request.getEventId())) {
            log.info("Duplicate event received: {}", request.getEventId());
            Event existing = eventRepository.findByEventId(request.getEventId()).get();
            return mapToResponse(existing);
        }

        Event event = mapToEntity(request);
        Event saved = eventRepository.save(event);
        log.info("Event saved: {}", saved.getEventId());
        return mapToResponse(saved);
    }

    @Override
    public boolean eventExists(String eventId) {
        return eventRepository.existsByEventId(eventId);
    }

    @Override
    public EventResponse getEventById(String id) {
        Event event = eventRepository.findById(id)
                .orElseThrow(() -> new EventNotFoundException("Event not found with id: " + id));
        return mapToResponse(event);
    }

    @Override
    public List<EventResponse> getEventsByAccount(String accountId) {
        return eventRepository.findByAccountIdOrderByEventTimestampAsc(accountId)
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Override
    public BalanceResponse getBalanceByAccount(String accountId) {
        BigDecimal balance = eventRepository.computeBalanceByAccountId(accountId);
        return BalanceResponse.builder()
                .accountId(accountId)
                .balance(balance)
                .currency("USD")
                .build();
    }

    private Event mapToEntity(EventRequest request) {
        String metadataJson = null;
        if (request.getMetadata() != null) {
            try {
                metadataJson = objectMapper.writeValueAsString(request.getMetadata());
            } catch (JsonProcessingException e) {
                log.warn("Failed to serialize metadata", e);
            }
        }

        return Event.builder()
                .eventId(request.getEventId())
                .accountId(request.getAccountId())
                .type(request.getType())
                .amount(request.getAmount())
                .currency(request.getCurrency())
                .eventTimestamp(request.getEventTimestamp())
                .metadata(metadataJson)
                .build();
    }

    private EventResponse mapToResponse(Event event) {
        return EventResponse.builder()
                .id(event.getId())
                .eventId(event.getEventId())
                .accountId(event.getAccountId())
                .type(event.getType())
                .amount(event.getAmount())
                .currency(event.getCurrency())
                .eventTimestamp(event.getEventTimestamp())
                .receivedAt(event.getReceivedAt())
                .build();
    }
}
