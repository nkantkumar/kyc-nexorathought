package com.bank.kyc.api.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

@Service
public class IdempotencyService {

    @Autowired(required = false)
    private StringRedisTemplate redisTemplate;

    // Local in-memory cache as a robust fallback to guarantee 99% availability if Redis is down
    private final ConcurrentHashMap<String, String> localCache = new ConcurrentHashMap<>();

    public <T> T executeOnce(String idempotencyKey, Supplier<T> action) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            return action.get();
        }

        // Try using Redis
        if (redisTemplate != null) {
            try {
                Boolean isNew = redisTemplate.opsForValue().setIfAbsent("idemp:" + idempotencyKey, "PROCESSING", Duration.ofHours(24));
                if (Boolean.TRUE.equals(isNew)) {
                    try {
                        T result = action.get();
                        redisTemplate.opsForValue().set("idemp:" + idempotencyKey, "SUCCESS", Duration.ofHours(24));
                        return result;
                    } catch (Exception ex) {
                        redisTemplate.delete("idemp:" + idempotencyKey);
                        throw ex;
                    }
                } else {
                    throw new IllegalStateException("Duplicate request detected for key: " + idempotencyKey);
                }
            } catch (Exception ex) {
                if (ex instanceof IllegalStateException) {
                    throw ex;
                }
                // Redis is down: fall back to local in-memory cache to guarantee 99% SLA availability
            }
        }

        // Fallback to local memory
        String existing = localCache.putIfAbsent(idempotencyKey, "PROCESSING");
        if (existing != null) {
            throw new IllegalStateException("Duplicate request detected for key: " + idempotencyKey);
        }
        try {
            T result = action.get();
            localCache.put(idempotencyKey, "SUCCESS");
            return result;
        } catch (Exception ex) {
            localCache.remove(idempotencyKey);
            throw ex;
        }
    }
}
