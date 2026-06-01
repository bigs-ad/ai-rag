package com.example.ragdemo.dto;

import jakarta.validation.constraints.NotBlank;

public record ChatRequest(
        @NotBlank String question,
        Integer topK
) {
    public int normalizedTopK() {
        if (topK == null) {
            return 5;
        }
        return Math.max(1, Math.min(topK, 12));
    }
}
