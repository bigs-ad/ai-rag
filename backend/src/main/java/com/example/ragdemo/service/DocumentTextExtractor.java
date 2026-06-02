package com.example.ragdemo.service;

import org.apache.tika.exception.TikaException;
import org.apache.tika.metadata.Metadata;
import org.apache.tika.metadata.TikaCoreProperties;
import org.apache.tika.parser.AutoDetectParser;
import org.apache.tika.sax.BodyContentHandler;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.xml.sax.SAXException;

import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;

@Service
public class DocumentTextExtractor {
    private final AutoDetectParser parser = new AutoDetectParser();

    public String extract(MultipartFile file) throws IOException {
        String filename = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        String contentType = file.getContentType() == null ? "" : file.getContentType();
        try (InputStream inputStream = file.getInputStream()) {
            return extract(inputStream, filename, contentType);
        }
    }

    public String extract(InputStream inputStream, String filename, String contentType) throws IOException {
        String normalizedFilename = filename == null ? "" : filename.toLowerCase(Locale.ROOT);
        String normalizedContentType = contentType == null ? "" : contentType.toLowerCase(Locale.ROOT);

        if (isSupported(normalizedFilename, normalizedContentType)) {
            return parseWithTika(inputStream, filename, contentType);
        }

        throw new IllegalArgumentException("暂不支持该文件格式，请上传 PDF、TXT、Markdown、Word 文档或导入公开网页");
    }

    private boolean isSupported(String filename, String contentType) {
        return filename.endsWith(".pdf")
                || filename.endsWith(".txt")
                || filename.endsWith(".text")
                || filename.endsWith(".md")
                || filename.endsWith(".markdown")
                || filename.endsWith(".docx")
                || filename.endsWith(".doc")
                || filename.endsWith(".html")
                || filename.endsWith(".htm")
                || contentType.startsWith("text/")
                || contentType.contains("markdown")
                || contentType.contains("pdf")
                || contentType.contains("word")
                || contentType.contains("html");
    }

    private String parseWithTika(InputStream inputStream, String filename, String contentType) throws IOException {
        Metadata metadata = new Metadata();
        if (filename != null && !filename.isBlank()) {
            metadata.set(TikaCoreProperties.RESOURCE_NAME_KEY, filename);
        }
        if (contentType != null && !contentType.isBlank()) {
            metadata.set(Metadata.CONTENT_TYPE, contentType);
        }

        BodyContentHandler handler = new BodyContentHandler(-1);
        try {
            parser.parse(inputStream, handler, metadata);
            return handler.toString();
        } catch (TikaException | SAXException exception) {
            throw new IllegalArgumentException("文件解析失败，请确认文档没有加密或损坏", exception);
        }
    }
}
