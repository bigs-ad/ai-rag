package com.example.ragdemo.dto;

import java.util.List;

public record ChatResponse(
        String answer,
        List<SourceSnippet> sources
) {
}
