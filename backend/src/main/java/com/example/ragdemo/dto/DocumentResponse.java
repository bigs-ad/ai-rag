package com.example.ragdemo.dto;

import java.time.Instant;

public record DocumentResponse(
        Long id,
        String filename,
        String contentType,
        int chunkCount,
        Instant createdAt
) {
}
