package com.example.ragdemo.service;

import com.example.ragdemo.dto.ChatResponse;
import com.example.ragdemo.dto.SourceSnippet;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class ChatService {
    private final RetrievalService retrievalService;
    private final DeepSeekClient deepSeekClient;

    public ChatService(RetrievalService retrievalService, DeepSeekClient deepSeekClient) {
        this.retrievalService = retrievalService;
        this.deepSeekClient = deepSeekClient;
    }

    public ChatResponse answer(String question, int topK) {
        List<SourceSnippet> sources = retrievalService.retrieve(question, topK);
        if (sources.isEmpty()) {
            return new ChatResponse("还没有可检索的文档。请先上传 PDF、TXT 或 Markdown 文件。", List.of());
        }

        String answer;
        try {
            answer = deepSeekClient.chat(buildMessages(question, sources));
        } catch (RuntimeException exception) {
            answer = "已完成本地检索，但调用 DeepSeek 生成回答失败：" + exception.getMessage();
        }
        return new ChatResponse(answer, sources);
    }

    private List<DeepSeekClient.Message> buildMessages(String question, List<SourceSnippet> sources) {
        List<DeepSeekClient.Message> messages = new ArrayList<>();
        messages.add(new DeepSeekClient.Message("system", """
                你是一个严谨的 RAG 问答助手。只能依据给定的 CONTEXT 回答问题。
                如果上下文没有答案，明确说明“我在已上传文档中没有找到依据”。
                用中文回答，保持简洁，并在答案中用 [来源1]、[来源2] 这样的标记指向依据。
                """));
        messages.add(new DeepSeekClient.Message("user", buildUserPrompt(question, sources)));
        return messages;
    }

    private String buildUserPrompt(String question, List<SourceSnippet> sources) {
        StringBuilder builder = new StringBuilder();
        builder.append("QUESTION:\n").append(question).append("\n\nCONTEXT:\n");
        for (int i = 0; i < sources.size(); i++) {
            SourceSnippet source = sources.get(i);
            builder.append("[来源").append(i + 1).append("] ")
                    .append(source.documentName())
                    .append(" / chunk ")
                    .append(source.chunkIndex())
                    .append(" / score ")
                    .append(source.score())
                    .append("\n")
                    .append(source.content())
                    .append("\n\n");
        }
        return builder.toString();
    }
}
