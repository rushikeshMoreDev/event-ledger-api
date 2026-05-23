package com.eventledger.api.service;

import com.eventledger.api.dto.request.EventRequest;
import com.eventledger.api.dto.response.BalanceResponse;
import com.eventledger.api.dto.response.EventResponse;
import com.eventledger.api.exception.EventNotFoundException;
import com.eventledger.api.model.Event;
import com.eventledger.api.repository.EventRepository;
import com.eventledger.api.service.impl.EventServiceImpl;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EventServiceImplTest {

    @Mock
    private EventRepository eventRepository;

    @Mock
    private ObjectMapper objectMapper;

    @InjectMocks
    private EventServiceImpl eventService;

    private EventRequest request;
    private Event savedEvent;

    @BeforeEach
    void setUp() {
        request = EventRequest.builder()
                .eventId("evt-001")
                .accountId("acct-123")
                .type("CREDIT")
                .amount(BigDecimal.valueOf(150.00))
                .currency("USD")
                .eventTimestamp(Instant.parse("2026-05-15T14:02:11Z"))
                .build();

        savedEvent = Event.builder()
                .id("uuid-001")
                .eventId("evt-001")
                .accountId("acct-123")
                .type("CREDIT")
                .amount(BigDecimal.valueOf(150.00))
                .currency("USD")
                .eventTimestamp(Instant.parse("2026-05-15T14:02:11Z"))
                .receivedAt(Instant.now())
                .build();
    }

    @Test
    void submitEvent_newEvent_savesAndReturns() {
        when(eventRepository.existsByEventId("evt-001")).thenReturn(false);
        when(eventRepository.save(any(Event.class))).thenReturn(savedEvent);

        EventResponse response = eventService.submitEvent(request);

        assertThat(response.getEventId()).isEqualTo("evt-001");
        assertThat(response.getType()).isEqualTo("CREDIT");
        verify(eventRepository, times(1)).save(any(Event.class));
    }

    @Test
    void submitEvent_duplicateEvent_returnsExistingWithoutSaving() {
        when(eventRepository.existsByEventId("evt-001")).thenReturn(true);
        when(eventRepository.findByEventId("evt-001")).thenReturn(Optional.of(savedEvent));

        EventResponse response = eventService.submitEvent(request);

        assertThat(response.getEventId()).isEqualTo("evt-001");
        verify(eventRepository, never()).save(any(Event.class));
    }

    @Test
    void getEventById_exists_returnsEvent() {
        when(eventRepository.findById("uuid-001")).thenReturn(Optional.of(savedEvent));

        EventResponse response = eventService.getEventById("uuid-001");

        assertThat(response.getEventId()).isEqualTo("evt-001");
    }

    @Test
    void getEventById_notFound_throwsException() {
        when(eventRepository.findById("bad-id")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> eventService.getEventById("bad-id"))
                .isInstanceOf(EventNotFoundException.class)
                .hasMessageContaining("bad-id");
    }

    @Test
    void getEventsByAccount_returnsSortedList() {
        when(eventRepository.findByAccountIdOrderByEventTimestampAsc("acct-123"))
                .thenReturn(List.of(savedEvent));

        List<EventResponse> events = eventService.getEventsByAccount("acct-123");

        assertThat(events).hasSize(1);
        assertThat(events.get(0).getAccountId()).isEqualTo("acct-123");
    }

    @Test
    void getBalanceByAccount_returnsCorrectBalance() {
        when(eventRepository.computeBalanceByAccountId("acct-123"))
                .thenReturn(BigDecimal.valueOf(150.00));

        BalanceResponse balance = eventService.getBalanceByAccount("acct-123");

        assertThat(balance.getBalance()).isEqualByComparingTo(BigDecimal.valueOf(150.00));
        assertThat(balance.getAccountId()).isEqualTo("acct-123");
    }

    @Test
    void eventExists_returnsTrue_whenExists() {
        when(eventRepository.existsByEventId("evt-001")).thenReturn(true);

        assertThat(eventService.eventExists("evt-001")).isTrue();
    }
}