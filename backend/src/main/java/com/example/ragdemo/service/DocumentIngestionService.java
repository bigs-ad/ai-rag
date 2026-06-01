package com.example.ragdemo.service;

import com.example.ragdemo.dto.DocumentResponse;
import com.example.ragdemo.dto.UploadResponse;
import com.example.ragdemo.model.DocumentChunk;
import com.example.ragdemo.model.RagDocument;
import com.example.ragdemo.repository.ChunkRepository;
import com.example.ragdemo.repository.DocumentRepository;
import jakarta.transaction.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.util.List;

@Service
public class DocumentIngestionService {
    private final DocumentRepository documentRepository;
    private final ChunkRepository chunkRepository;
    private final DocumentTextExtractor textExtractor;
    private final ChunkingService chunkingService;
    private final HashingEmbeddingService embeddingService;

    public DocumentIngestionService(
            DocumentRepository documentRepository,
            ChunkRepository chunkRepository,
            DocumentTextExtractor textExtractor,
            ChunkingService chunkingService,
            HashingEmbeddingService embeddingService
    ) {
        this.documentRepository = documentRepository;
        this.chunkRepository = chunkRepository;
        this.textExtractor = textExtractor;
        this.chunkingService = chunkingService;
        this.embeddingService = embeddingService;
    }

    @Transactional
    public UploadResponse upload(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "上传文件不能为空");
        }

        String text;
        try {
            text = textExtractor.extract(file);
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, exception.getMessage(), exception);
        } catch (IOException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "文件解析失败", exception);
        }

        List<String> chunks = chunkingService.split(text);
        if (chunks.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "文件没有可索引的文本内容");
        }

        RagDocument document = new RagDocument();
        document.setFilename(file.getOriginalFilename() == null ? "untitled" : file.getOriginalFilename());
        document.setContentType(file.getContentType() == null ? "application/octet-stream" : file.getContentType());
        document.setChunkCount(chunks.size());
        RagDocument saved = documentRepository.save(document);

        for (int i = 0; i < chunks.size(); i++) {
            DocumentChunk chunk = new DocumentChunk();
            chunk.setDocumentId(saved.getId());
            chunk.setDocumentName(saved.getFilename());
            chunk.setChunkIndex(i + 1);
            chunk.setContent(chunks.get(i));
            chunk.setEmbedding(embeddingService.serialize(embeddingService.embed(chunks.get(i))));
            chunkRepository.save(chunk);
        }

        return new UploadResponse(saved.getId(), saved.getFilename(), chunks.size());
    }

    public List<DocumentResponse> listDocuments() {
        return documentRepository.findAll().stream()
                .map(document -> new DocumentResponse(
                        document.getId(),
                        document.getFilename(),
                        document.getContentType(),
                        document.getChunkCount(),
                        document.getCreatedAt()
                ))
                .toList();
    }

    @Transactional
    public void delete(Long id) {
        if (!documentRepository.existsById(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "文档不存在");
        }
        chunkRepository.deleteByDocumentId(id);
        documentRepository.deleteById(id);
    }
}
