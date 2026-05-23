package com.bank.kyc.application.port.out;

import java.util.UUID;
import java.util.Map;

public interface OutboxRepository {
    void saveEvent(String topic, UUID aggregateId, String eventType, Map<String, Object> payload);
}
