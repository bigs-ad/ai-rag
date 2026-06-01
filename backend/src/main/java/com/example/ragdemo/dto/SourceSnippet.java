package com.example.ragdemo.dto;

public record SourceSnippet(
        Long chunkId,
        String documentName,
        int chunkIndex,
        String content,
        double score
) {
}
