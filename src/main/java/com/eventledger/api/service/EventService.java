package com.eventledger.api.service;

import com.eventledger.api.dto.request.EventRequest;
import com.eventledger.api.dto.response.BalanceResponse;
import com.eventledger.api.dto.response.EventResponse;

import java.util.List;

public interface EventService {

    EventResponse submitEvent(EventRequest request);

    EventResponse getEventById(String id);

    List<EventResponse> getEventsByAccount(String accountId);

    BalanceResponse getBalanceByAccount(String accountId);

    boolean eventExists(String eventId);
}