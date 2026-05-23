package com.eventledger.api.controller;

import com.eventledger.api.dto.request.EventRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_EACH_TEST_METHOD)
class EventControllerTest {

    @Autowired
    private MockMvc mockMvc;

    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
    }

    // ─── Helper ───────────────────────────────────────────────
    private EventRequest buildRequest(String eventId, String accountId,
                                      String type, double amount, String timestamp) {
        return EventRequest.builder()
                .eventId(eventId)
                .accountId(accountId)
                .type(type)
                .amount(BigDecimal.valueOf(amount))
                .currency("USD")
                .eventTimestamp(Instant.parse(timestamp))
                .build();
    }

    private void postEvent(EventRequest request) throws Exception {
        mockMvc.perform(post("/api/v1/events")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)));
    }

    // ─── Tests ────────────────────────────────────────────────

    @Test
    void submitEvent_success_returns201() throws Exception {
        EventRequest request = buildRequest(
                "evt-001", "acct-123", "CREDIT", 150.00, "2026-05-15T14:02:11Z");

        mockMvc.perform(post("/api/v1/events")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.eventId").value("evt-001"))
                .andExpect(jsonPath("$.accountId").value("acct-123"))
                .andExpect(jsonPath("$.type").value("CREDIT"));
    }

    @Test
    void submitEvent_duplicate_returns200() throws Exception {
        EventRequest request = buildRequest(
                "evt-001", "acct-123", "CREDIT", 150.00, "2026-05-15T14:02:11Z");

        // First submission
        postEvent(request);

        // Duplicate submission
        mockMvc.perform(post("/api/v1/events")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eventId").value("evt-001"));
    }

    @Test
    void submitEvent_duplicate_doesNotChangeBalance() throws Exception {
        EventRequest request = buildRequest(
                "evt-001", "acct-123", "CREDIT", 150.00, "2026-05-15T14:02:11Z");

        // Submit twice
        postEvent(request);
        postEvent(request);

        // Balance should still be 150, not 300
        mockMvc.perform(get("/api/v1/accounts/acct-123/balance"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(150.00));
    }

    @Test
    void getEventsByAccount_outOfOrder_returnsSortedByTimestamp() throws Exception {
        // Submit later timestamp first
        postEvent(buildRequest("evt-002", "acct-123", "CREDIT", 100.00, "2026-05-15T16:00:00Z"));
        // Submit earlier timestamp second
        postEvent(buildRequest("evt-001", "acct-123", "CREDIT", 50.00,  "2026-05-15T10:00:00Z"));

        mockMvc.perform(get("/api/v1/events?account=acct-123"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].eventId").value("evt-001"))
                .andExpect(jsonPath("$[1].eventId").value("evt-002"));
    }

    @Test
    void getBalance_creditMinusDebit_isCorrect() throws Exception {
        postEvent(buildRequest("evt-001", "acct-123", "CREDIT", 200.00, "2026-05-15T10:00:00Z"));
        postEvent(buildRequest("evt-002", "acct-123", "DEBIT",  50.00,  "2026-05-15T11:00:00Z"));

        mockMvc.perform(get("/api/v1/accounts/acct-123/balance"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(150.00));
    }

    @Test
    void getEventById_success() throws Exception {
        EventRequest request = buildRequest(
                "evt-001", "acct-123", "CREDIT", 150.00, "2026-05-15T14:02:11Z");

        String response = mockMvc.perform(post("/api/v1/events")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andReturn().getResponse().getContentAsString();

        String id = objectMapper.readTree(response).get("id").asText();

        mockMvc.perform(get("/api/v1/events/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eventId").value("evt-001"));
    }

    @Test
    void getEventById_notFound_returns404() throws Exception {
        mockMvc.perform(get("/api/v1/events/non-existent-id"))
                .andExpect(status().isNotFound());
    }

    @Test
    void submitEvent_missingRequiredField_returns400() throws Exception {
        String invalidRequest = """
                {
                  "accountId": "acct-123",
                  "type": "CREDIT",
                  "amount": 150.00,
                  "currency": "USD",
                  "eventTimestamp": "2026-05-15T14:02:11Z"
                }
                """;

        mockMvc.perform(post("/api/v1/events")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidRequest))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void submitEvent_negativeAmount_returns400() throws Exception {
        String invalidRequest = """
                {
                  "eventId": "evt-001",
                  "accountId": "acct-123",
                  "type": "CREDIT",
                  "amount": -50.00,
                  "currency": "USD",
                  "eventTimestamp": "2026-05-15T14:02:11Z"
                }
                """;

        mockMvc.perform(post("/api/v1/events")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidRequest))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void submitEvent_invalidType_returns400() throws Exception {
        String invalidRequest = """
                {
                  "eventId": "evt-001",
                  "accountId": "acct-123",
                  "type": "TRANSFER",
                  "amount": 50.00,
                  "currency": "USD",
                  "eventTimestamp": "2026-05-15T14:02:11Z"
                }
                """;

        mockMvc.perform(post("/api/v1/events")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidRequest))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }
}