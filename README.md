# AI RAG Demo

Java 后端 + React 前端的 RAG demo。后端负责文档解析、chunking、本地哈希向量检索和 DeepSeek 回答生成；前端提供上传、文档列表、提问和来源片段查看。

## 目录

```text
D:\Workspace\ai-rag
  backend/   Spring Boot API
  frontend/  React + Vite UI
  .env       本地 DeepSeek 配置，不提交
```

## 环境要求

- JDK 17+
- Maven 3.9+
- Node.js 20+

当前实现使用 H2 本地数据库，启动后会在 `backend/data/` 下生成数据文件，不需要 Docker。

## 配置

项目根目录已有本地 `.env`。如果要换 key 或模型，改这里：

```env
DEEPSEEK_API_KEY=your_deepseek_api_key
DEEPSEEK_BASE_URL=https://api.deepseek.com
DEEPSEEK_MODEL=deepseek-chat
VITE_API_BASE_URL=http://localhost:8081
```

前端默认会调用 `http://localhost:8081`。如果要覆盖前端 API 地址，在 `frontend/.env.local` 里配置：

```env
VITE_API_BASE_URL=http://localhost:8081
```

## 启动后端

如果当前 PowerShell 没配置 `JAVA_HOME` / `mvn`，直接用项目脚本：

```powershell
cd D:\Workspace\ai-rag
.\start-backend.ps1
```

或使用标准 Maven 命令：

```powershell
cd D:\Workspace\ai-rag\backend
mvn spring-boot:run
```

后端地址：

```text
http://localhost:8081
```

## 启动前端

推荐：

```powershell
cd D:\Workspace\ai-rag
.\start-frontend.ps1
```

或手动启动：

```powershell
cd D:\Workspace\ai-rag\frontend
npm install
npm run dev
```

如果 PowerShell 拦截 `npm.ps1`，使用：

```powershell
npm.cmd install
npm.cmd run dev
```

前端地址：

```text
http://localhost:5173
```

## API

```http
POST /api/documents/upload
GET  /api/documents
DELETE /api/documents/{id}
POST /api/chat
```

`POST /api/chat` 请求：

```json
{
  "question": "这份文档的核心结论是什么？",
  "topK": 5
}
```

## 说明

- 支持 PDF、TXT、Markdown、Word，单文件上限 100MB。
- DeepSeek 负责最终答案生成。
- Demo 使用本地 hashing embedding 做向量化检索，便于不用额外 embedding 服务直接跑通。
- 后续如果要接真实向量库，可以把 `HashingEmbeddingService` 和 `RetrievalService` 替换为 embedding API + pgvector。
