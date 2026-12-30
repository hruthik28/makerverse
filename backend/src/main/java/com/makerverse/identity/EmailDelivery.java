package com.makerverse.identity;

import org.springframework.mail.SimpleMailMessage;

import java.util.UUID;

/** Delivery transport for a message claimed from the authentication outbox. */
interface EmailDelivery {
    void send(UUID outboxId, SimpleMailMessage message);

    final class Failure extends RuntimeException {
        Failure(String category) {
            super(category);
        }
    }
}
