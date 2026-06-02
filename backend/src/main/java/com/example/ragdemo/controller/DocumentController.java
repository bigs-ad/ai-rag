package com.example.ragdemo.controller;

import com.example.ragdemo.dto.DocumentResponse;
import com.example.ragdemo.dto.ImportUrlRequest;
import com.example.ragdemo.dto.UploadResponse;
import com.example.ragdemo.service.DocumentIngestionService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/documents")
public class DocumentController {
    private final DocumentIngestionService documentIngestionService;

    public DocumentController(DocumentIngestionService documentIngestionService) {
        this.documentIngestionService = documentIngestionService;
    }

    @PostMapping("/upload")
    public UploadResponse upload(@RequestPart("file") MultipartFile file) {
        return documentIngestionService.upload(file);
    }

    @PostMapping("/import-url")
    public UploadResponse importUrl(@RequestBody(required = false) ImportUrlRequest request) {
        return documentIngestionService.importUrl(request == null ? null : request.url());
    }

    @GetMapping
    public List<DocumentResponse> list() {
        return documentIngestionService.listDocuments();
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        documentIngestionService.delete(id);
    }
}
