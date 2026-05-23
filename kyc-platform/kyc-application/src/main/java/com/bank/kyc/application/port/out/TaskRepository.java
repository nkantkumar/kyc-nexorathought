package com.bank.kyc.application.port.out;

import java.util.UUID;
import java.util.Map;

public interface TaskRepository {
    void enqueueTask(UUID caseId, String taskType, Map<String, Object> payload);
}
