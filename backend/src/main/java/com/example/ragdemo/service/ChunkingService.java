package com.example.ragdemo.service;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class ChunkingService {
    private static final int MAX_CHARS = 900;
    private static final int OVERLAP_CHARS = 120;

    public List<String> split(String text) {
        String normalized = text == null ? "" : text
                .replace("\r\n", "\n")
                .replace('\r', '\n')
                .replaceAll("[ \\t]+", " ")
                .replaceAll("\\n{3,}", "\n\n")
                .trim();

        List<String> chunks = new ArrayList<>();
        if (normalized.isBlank()) {
            return chunks;
        }

        int start = 0;
        while (start < normalized.length()) {
            int end = Math.min(start + MAX_CHARS, normalized.length());
            int naturalBreak = findNaturalBreak(normalized, start, end);
            if (naturalBreak > start + 250) {
                end = naturalBreak;
            }

            String chunk = normalized.substring(start, end).trim();
            if (!chunk.isBlank()) {
                chunks.add(chunk);
            }

            if (end >= normalized.length()) {
                break;
            }
            start = Math.max(end - OVERLAP_CHARS, start + 1);
        }
        return chunks;
    }

    private int findNaturalBreak(String text, int start, int end) {
        int paragraph = text.lastIndexOf("\n\n", end);
        if (paragraph > start) {
            return paragraph;
        }

        int sentence = Math.max(
                Math.max(text.lastIndexOf('。', end), text.lastIndexOf('.', end)),
                Math.max(text.lastIndexOf('！', end), text.lastIndexOf('?', end))
        );
        if (sentence > start) {
            return sentence + 1;
        }

        int line = text.lastIndexOf('\n', end);
        if (line > start) {
            return line;
        }

        int space = text.lastIndexOf(' ', end);
        return space > start ? space : end;
    }
}
