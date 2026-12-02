package com.teamon5.auth.domain.model;

import java.time.Instant;

public record OutboxMessage(
        String eventId,
        String eventType,
        String aggregateId,
        String payload,
        Instant createdAt
) {

    public static OutboxMessage from(AuthEvent event) {
        String payload = "{"
                + "\"eventId\":\"" + escape(event.id()) + "\","
                + "\"eventType\":\"" + event.type().name() + "\","
                + "\"accountUuid\":\"" + escape(event.accountUuid()) + "\","
                + "\"referenceId\":" + quoteOrNull(event.referenceId()) + ","
                + "\"occurredAt\":\"" + event.occurredAt() + "\""
                + "}";
        return new OutboxMessage(event.id(), event.type().name(), event.accountUuid(), payload, event.occurredAt());
    }

    private static String quoteOrNull(String value) {
        if (value == null || value.isBlank()) {
            return "null";
        }
        return "\"" + escape(value) + "\"";
    }

    private static String escape(String value) {
        if (value == null) {
            return "";
        }
        StringBuilder builder = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char current = value.charAt(i);
            switch (current) {
                case '"' -> builder.append("\\\"");
                case '\\' -> builder.append("\\\\");
                case '\n' -> builder.append("\\n");
                case '\r' -> builder.append("\\r");
                case '\t' -> builder.append("\\t");
                default -> builder.append(current);
            }
        }
        return builder.toString();
    }
}
