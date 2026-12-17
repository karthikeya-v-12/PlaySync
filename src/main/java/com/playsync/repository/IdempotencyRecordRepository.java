package com.playsync.repository;

import com.playsync.entity.IdempotencyRecord;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface IdempotencyRecordRepository extends JpaRepository<IdempotencyRecord, Long> {

    Optional<IdempotencyRecord> findByUserIdAndEndpointAndIdempotencyKey(
            Long userId,
            String endpoint,
            String idempotencyKey);

    @Query(value = "SELECT 1 FROM (SELECT pg_advisory_xact_lock(hashtextextended(:lockKey, 0))) AS lock_row", nativeQuery = true)
    Integer acquireTransactionAdvisoryLock(@Param("lockKey") String lockKey);
}
