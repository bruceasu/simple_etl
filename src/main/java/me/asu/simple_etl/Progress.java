package me.asu.simple_etl;

import java.time.LocalDate;
import java.time.OffsetDateTime;

public record Progress(
        String jobName,
        LocalDate bizDate,
        String stage,
        int shardCursor,      // next hour index to process
        OffsetDateTime updatedAt,
        String lastError,
        String status,
        String lockedBy,
        OffsetDateTime lockedAt
) {}