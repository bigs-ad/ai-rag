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

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Service
public class DocumentIngestionService {
    private static final long MAX_IMPORT_BYTES = 100L * 1024L * 1024L;
    private static final String BROWSER_USER_AGENT = "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) "
            + "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/125.0.0.0 Safari/537.36";

    private final DocumentRepository documentRepository;
    private final ChunkRepository chunkRepository;
    private final DocumentTextExtractor textExtractor;
    private final ChunkingService chunkingService;
    private final HashingEmbeddingService embeddingService;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .cookieHandler(new CookieManager(null, CookiePolicy.ACCEPT_ALL))
            .connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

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
        return saveDocument(
                file.getOriginalFilename() == null ? "untitled" : file.getOriginalFilename(),
                file.getContentType() == null ? "application/octet-stream" : file.getContentType(),
                chunks,
                "文件没有可索引的文本内容"
        );
    }

    @Transactional
    public UploadResponse importUrl(String rawUrl) {
        URI uri = parseImportUri(rawUrl);
        DownloadedDocument downloaded = download(uri);
        String contentType = downloaded.response().headers()
                .firstValue("content-type")
                .map(this::cleanContentType)
                .orElse("application/octet-stream");
        String filename = filenameFromHeaders(downloaded.response())
                .orElseGet(() -> filenameFromUri(uri));

        String text;
        try {
            text = textExtractor.extract(new ByteArrayInputStream(downloaded.body()), filename, contentType);
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, exception.getMessage(), exception);
        } catch (IOException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "线上文档解析失败", exception);
        }

        return saveDocument(
                filename,
                contentType,
                chunkingService.split(text),
                "线上文档没有可索引的文本内容"
        );
    }

    private UploadResponse saveDocument(String filename, String contentType, List<String> chunks, String emptyMessage) {
        if (chunks.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, emptyMessage);
        }

        RagDocument document = new RagDocument();
        document.setFilename(filename);
        document.setContentType(contentType);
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

    private URI parseImportUri(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请输入线上文档链接");
        }

        URI uri;
        try {
            uri = new URI(rawUrl.trim());
        } catch (URISyntaxException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "链接格式不正确", exception);
        }

        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if (!scheme.equals("http") && !scheme.equals("https")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "仅支持 http 或 https 链接");
        }
        if (uri.getHost() == null || uri.getHost().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "链接格式不正确");
        }

        return uri;
    }

    private DownloadedDocument download(URI uri) {
        try {
            HttpResponse<InputStream> response = sendWithRedirects(uri);
            int status = response.statusCode();
            if (status < 200 || status >= 300) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "线上文档无法访问，HTTP 状态码：" + status);
            }
            long contentLength = response.headers().firstValueAsLong("content-length").orElse(-1L);
            if (contentLength > MAX_IMPORT_BYTES) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "线上文档不能超过 100MB");
            }
            byte[] body;
            try (InputStream inputStream = response.body()) {
                body = inputStream.readNBytes((int) MAX_IMPORT_BYTES + 1);
            }
            if (body.length > MAX_IMPORT_BYTES) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "线上文档不能超过 100MB");
            }
            if (body.length == 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "线上文档内容为空");
            }
            return new DownloadedDocument(response, body);
        } catch (IOException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "线上文档下载失败", exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "线上文档下载被中断", exception);
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "链接格式不正确", exception);
        }
    }

    private HttpResponse<InputStream> sendWithRedirects(URI uri) throws IOException, InterruptedException {
        URI current = uri;
        for (int redirectCount = 0; redirectCount <= 10; redirectCount++) {
            HttpRequest request = HttpRequest.newBuilder(current)
                    .timeout(Duration.ofSeconds(30))
                    .header("User-Agent", BROWSER_USER_AGENT)
                    .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,application/pdf,*/*;q=0.8")
                    .header("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8")
                    .GET()
                    .build();
            HttpResponse<InputStream> response = httpClient.send(request, HttpResponse.BodyHandlers.ofInputStream());
            int status = response.statusCode();
            if (status < 300 || status >= 400) {
                return response;
            }

            try (InputStream inputStream = response.body()) {
                inputStream.transferTo(OutputStream.nullOutputStream());
            }

            String location = response.headers()
                    .firstValue("location")
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "线上文档发生重定向，但没有返回跳转地址"));
            current = current.resolve(location);
        }

        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "线上文档重定向次数过多，无法导入");
    }

    private Optional<String> filenameFromHeaders(HttpResponse<?> response) {
        return response.headers()
                .firstValue("content-disposition")
                .flatMap(this::filenameFromContentDisposition);
    }

    private Optional<String> filenameFromContentDisposition(String contentDisposition) {
        for (String part : contentDisposition.split(";")) {
            String trimmed = part.trim();
            if (trimmed.toLowerCase(Locale.ROOT).startsWith("filename=")) {
                String filename = trimmed.substring("filename=".length()).trim();
                if (filename.startsWith("\"") && filename.endsWith("\"") && filename.length() > 1) {
                    filename = filename.substring(1, filename.length() - 1);
                }
                if (!filename.isBlank()) {
                    return Optional.of(filename);
                }
            }
        }
        return Optional.empty();
    }

    private String filenameFromUri(URI uri) {
        String path = uri.getPath();
        if (path != null && !path.isBlank()) {
            int lastSlash = path.lastIndexOf('/');
            String candidate = lastSlash >= 0 ? path.substring(lastSlash + 1) : path;
            if (!candidate.isBlank()) {
                return candidate;
            }
        }
        return uri.getHost();
    }

    private String cleanContentType(String contentType) {
        int semicolon = contentType.indexOf(';');
        if (semicolon >= 0) {
            return contentType.substring(0, semicolon).trim();
        }
        return contentType.trim();
    }

    private record DownloadedDocument(HttpResponse<?> response, byte[] body) {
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
