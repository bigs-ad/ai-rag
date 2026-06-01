package com.example.ragdemo.dto;

public record UploadResponse(
        Long id,
        String filename,
        int chunkCount
) {
}
