package com.playsync.service;

import com.playsync.entity.IdempotencyRecord;
import com.playsync.exception.ConflictException;
import com.playsync.repository.IdempotencyRecordRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Optional;
import java.util.function.Supplier;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

@Service
public class IdempotencyService {

    private final IdempotencyRecordRepository idempotencyRecordRepository;
    private final ObjectMapper objectMapper;

    public IdempotencyService(
            IdempotencyRecordRepository idempotencyRecordRepository,
            ObjectMapper objectMapper) {
        this.idempotencyRecordRepository = idempotencyRecordRepository;
        this.objectMapper = objectMapper;
    }

    public <T> IdempotentResult<T> execute(
            Long userId,
            String endpoint,
            String idempotencyKey,
            Object canonicalPayload,
            int successStatus,
            Class<T> responseType,
            Supplier<T> action) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            T result = action.get();
            return new IdempotentResult<>(successStatus, result);
        }

        String trimmedKey = idempotencyKey.trim();
        if (trimmedKey.length() > 128) {
            throw new ConflictException("Idempotency-Key exceeds maximum length of 128 characters.");
        }

        String lockKey = userId + ":" + endpoint + ":" + trimmedKey;
        idempotencyRecordRepository.acquireTransactionAdvisoryLock(lockKey);

        String requestHash = hashPayload(canonicalPayload);
        Optional<IdempotencyRecord> existing = idempotencyRecordRepository
                .findByUserIdAndEndpointAndIdempotencyKey(userId, endpoint, trimmedKey);

        if (existing.isPresent()) {
            IdempotencyRecord record = existing.get();
            if (!record.getRequestHash().equals(requestHash)) {
                throw new ConflictException("Idempotency-Key was already used with a different request payload.");
            }
            T cachedResponse = deserialize(record.getResponseBody(), responseType);
            return new IdempotentResult<>(record.getResponseStatus(), cachedResponse);
        }

        T freshResponse = action.get();
        String serializedBody = serialize(freshResponse);
        IdempotencyRecord newRecord = new IdempotencyRecord(
                trimmedKey,
                userId,
                endpoint,
                requestHash,
                successStatus,
                serializedBody);
        idempotencyRecordRepository.saveAndFlush(newRecord);
        return new IdempotentResult<>(successStatus, freshResponse);
    }

    private String hashPayload(Object payload) {
        try {
            String json = serialize(payload);
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashBytes = digest.digest(json.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hashBytes);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm is unavailable.", ex);
        }
    }

    private String serialize(Object value) {
        if (value == null) {
            return "{}";
        }
        return objectMapper.writeValueAsString(value);
    }

    private <T> T deserialize(String json, Class<T> responseType) {
        return objectMapper.readValue(json, responseType);
    }

    public record IdempotentResult<T>(int statusCode, T body) {
    }
}
