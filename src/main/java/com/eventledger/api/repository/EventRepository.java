package com.eventledger.api.repository;

import com.eventledger.api.model.Event;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
public interface EventRepository extends JpaRepository<Event, String> {

    // Idempotency check
    boolean existsByEventId(String eventId);

    // Fetch original event on duplicate
    Optional<Event> findByEventId(String eventId);

    // Out-of-order safe listing
    List<Event> findByAccountIdOrderByEventTimestampAsc(String accountId);

    // Net balance computation
    @Query("SELECT COALESCE(SUM(CASE WHEN e.type = 'CREDIT' " +
            "THEN e.amount ELSE -e.amount END), 0) " +
            "FROM Event e WHERE e.accountId = :accountId")
    BigDecimal computeBalanceByAccountId(@Param("accountId") String accountId);
}