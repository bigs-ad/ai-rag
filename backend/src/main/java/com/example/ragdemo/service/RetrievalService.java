package com.example.ragdemo.service;

import com.example.ragdemo.dto.SourceSnippet;
import com.example.ragdemo.model.DocumentChunk;
import com.example.ragdemo.repository.ChunkRepository;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;

@Service
public class RetrievalService {
    private final ChunkRepository chunkRepository;
    private final HashingEmbeddingService embeddingService;

    public RetrievalService(ChunkRepository chunkRepository, HashingEmbeddingService embeddingService) {
        this.chunkRepository = chunkRepository;
        this.embeddingService = embeddingService;
    }

    public List<SourceSnippet> retrieve(String question, int topK) {
        double[] queryEmbedding = embeddingService.embed(question);
        return chunkRepository.findAll().stream()
                .map(chunk -> toSource(chunk, queryEmbedding))
                .sorted(Comparator.comparingDouble(SourceSnippet::score).reversed())
                .limit(topK)
                .toList();
    }

    private SourceSnippet toSource(DocumentChunk chunk, double[] queryEmbedding) {
        double score = embeddingService.cosine(queryEmbedding, embeddingService.deserialize(chunk.getEmbedding()));
        return new SourceSnippet(
                chunk.getId(),
                chunk.getDocumentName(),
                chunk.getChunkIndex(),
                chunk.getContent(),
                Math.round(score * 10000.0) / 10000.0
        );
    }
}
