package com.example.bookclub.shelves.model;

import java.time.Instant;

public record DomainEvent(
        String eventType,
        String aggregateId,
        Instant occurredAt,
        String payloadJson
) {}
