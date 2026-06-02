import { FormEvent, useEffect, useMemo, useRef, useState } from 'react';
import {
  Bot,
  FileText,
  Link,
  Loader2,
  MessageSquareText,
  Plus,
  Send,
  Trash2,
  UploadCloud,
  UserRound
} from 'lucide-react';

const API_BASE = import.meta.env.VITE_API_BASE_URL ?? 'http://localhost:8081';

type RagDocument = {
  id: number;
  filename: string;
  contentType: string;
  chunkCount: number;
  createdAt: string;
};

type SourceSnippet = {
  chunkId: number;
  documentName: string;
  chunkIndex: number;
  content: string;
  score: number;
};

type ChatResponse = {
  answer: string;
  sources: SourceSnippet[];
};

type ChatMessage = {
  id: string;
  role: 'user' | 'assistant';
  content: string;
  sources?: SourceSnippet[];
};

function App() {
  const [documents, setDocuments] = useState<RagDocument[]>([]);
  const [messages, setMessages] = useState<ChatMessage[]>([]);
  const [question, setQuestion] = useState('');
  const [sourceUrl, setSourceUrl] = useState('');
  const [isUploading, setUploading] = useState(false);
  const [isImportingUrl, setImportingUrl] = useState(false);
  const [isAnswering, setAnswering] = useState(false);
  const [error, setError] = useState('');
  const fileInputRef = useRef<HTMLInputElement | null>(null);

  const totalChunks = useMemo(
    () => documents.reduce((sum, document) => sum + document.chunkCount, 0),
    [documents]
  );

  useEffect(() => {
    void loadDocuments();
  }, []);

  async function loadDocuments() {
    try {
      const response = await fetch(`${API_BASE}/api/documents`);
      if (!response.ok) {
        throw new Error(await readError(response));
      }
      setDocuments(await response.json());
    } catch (caught) {
      setError(toMessage(caught));
    }
  }

  async function uploadFile(file: File) {
    setError('');
    setUploading(true);
    try {
      const formData = new FormData();
      formData.append('file', file);
      const response = await fetch(`${API_BASE}/api/documents/upload`, {
        method: 'POST',
        body: formData
      });
      if (!response.ok) {
        throw new Error(await readError(response));
      }
      await loadDocuments();
    } catch (caught) {
      setError(toMessage(caught));
    } finally {
      setUploading(false);
      if (fileInputRef.current) {
        fileInputRef.current.value = '';
      }
    }
  }

  async function importUrl(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const trimmed = sourceUrl.trim();
    if (!trimmed || isImportingUrl) {
      return;
    }

    setError('');
    setImportingUrl(true);
    try {
      const response = await fetch(`${API_BASE}/api/documents/import-url`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ url: trimmed })
      });
      if (!response.ok) {
        throw new Error(await readError(response));
      }
      setSourceUrl('');
      await loadDocuments();
    } catch (caught) {
      setError(toMessage(caught));
    } finally {
      setImportingUrl(false);
    }
  }

  async function deleteDocument(id: number) {
    setError('');
    try {
      const response = await fetch(`${API_BASE}/api/documents/${id}`, {
        method: 'DELETE'
      });
      if (!response.ok) {
        throw new Error(await readError(response));
      }
      setDocuments((current) => current.filter((document) => document.id !== id));
    } catch (caught) {
      setError(toMessage(caught));
    }
  }

  async function ask(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const trimmed = question.trim();
    if (!trimmed || isAnswering) {
      return;
    }

    const userMessage: ChatMessage = {
      id: crypto.randomUUID(),
      role: 'user',
      content: trimmed
    };
    setMessages((current) => [...current, userMessage]);
    setQuestion('');
    setAnswering(true);
    setError('');

    try {
      const response = await fetch(`${API_BASE}/api/chat`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ question: trimmed, topK: 5 })
      });
      if (!response.ok) {
        throw new Error(await readError(response));
      }
      const payload = (await response.json()) as ChatResponse;
      setMessages((current) => [
        ...current,
        {
          id: crypto.randomUUID(),
          role: 'assistant',
          content: payload.answer,
          sources: payload.sources
        }
      ]);
    } catch (caught) {
      setError(toMessage(caught));
    } finally {
      setAnswering(false);
    }
  }

  return (
    <main className="app-shell">
      <aside className="workspace-panel" aria-label="文档工作区">
        <div className="brand-row">
          <div className="brand-mark">
            <MessageSquareText size={22} />
          </div>
          <div>
            <h1>RAG Console</h1>
            <p>DeepSeek 问答工作台</p>
          </div>
        </div>

        <section className="upload-zone">
          <input
            ref={fileInputRef}
            type="file"
            accept=".pdf,.txt,.md,text/plain,application/pdf"
            onChange={(event) => {
              const file = event.currentTarget.files?.[0];
              if (file) {
                void uploadFile(file);
              }
            }}
          />
          <button
            className="upload-button"
            type="button"
            onClick={() => fileInputRef.current?.click()}
            disabled={isUploading}
          >
            {isUploading ? <Loader2 className="spin" size={20} /> : <UploadCloud size={20} />}
            <span>{isUploading ? '索引中' : '上传文档'}</span>
          </button>
          <form className="url-import" onSubmit={importUrl}>
            <input
              type="url"
              value={sourceUrl}
              onChange={(event) => setSourceUrl(event.target.value)}
              placeholder="粘贴公开文档或网页链接"
              disabled={isImportingUrl}
            />
            <button
              type="submit"
              aria-label="导入线上文档"
              title="导入线上文档"
              disabled={!sourceUrl.trim() || isImportingUrl}
            >
              {isImportingUrl ? <Loader2 className="spin" size={18} /> : <Link size={18} />}
            </button>
          </form>
          <p>支持 PDF、TXT、Markdown、Word、公开网页，单个资源 100MB 内</p>
        </section>

        <div className="metric-grid">
          <div>
            <strong>{documents.length}</strong>
            <span>文档</span>
          </div>
          <div>
            <strong>{totalChunks}</strong>
            <span>Chunks</span>
          </div>
        </div>

        <section className="document-list" aria-label="已上传文档">
          <div className="section-title">
            <FileText size={18} />
            <span>知识库</span>
          </div>
          {documents.length === 0 ? (
            <div className="empty-state">
              <Plus size={18} />
              <span>还没有文档</span>
            </div>
          ) : (
            documents.map((document) => (
              <article className="document-item" key={document.id}>
                <div>
                  <strong title={document.filename}>{document.filename}</strong>
                  <span>{document.chunkCount} chunks</span>
                </div>
                <button
                  type="button"
                  className="icon-button"
                  aria-label={`删除 ${document.filename}`}
                  title="删除文档"
                  onClick={() => void deleteDocument(document.id)}
                >
                  <Trash2 size={16} />
                </button>
              </article>
            ))
          )}
        </section>
      </aside>

      <section className="chat-panel" aria-label="问答区">
        <header className="chat-header">
          <div>
            <span className="eyebrow">Retrieval Augmented Generation</span>
            <h2>基于已上传文档提问</h2>
          </div>
          <div className="status-pill">
            <span className="status-dot" />
            DeepSeek
          </div>
        </header>

        {error && <div className="error-banner">{error}</div>}

        <div className="message-stream">
          {messages.length === 0 ? (
            <div className="starter">
              <Bot size={30} />
              <h3>上传资料后直接提问</h3>
              <p>答案会附带命中的片段，便于检查依据。</p>
            </div>
          ) : (
            messages.map((message) => (
              <article className={`message ${message.role}`} key={message.id}>
                <div className="avatar">
                  {message.role === 'user' ? <UserRound size={17} /> : <Bot size={17} />}
                </div>
                <div className="bubble">
                  <p>{message.content}</p>
                  {message.sources && message.sources.length > 0 && (
                    <div className="sources">
                      {message.sources.map((source, index) => (
                        <details key={source.chunkId}>
                          <summary>
                            来源{index + 1} · {source.documentName} · score {source.score}
                          </summary>
                          <p>{source.content}</p>
                        </details>
                      ))}
                    </div>
                  )}
                </div>
              </article>
            ))
          )}
          {isAnswering && (
            <article className="message assistant">
              <div className="avatar">
                <Bot size={17} />
              </div>
              <div className="bubble pending">
                <Loader2 className="spin" size={18} />
                <span>检索并生成回答</span>
              </div>
            </article>
          )}
        </div>

        <form className="composer" onSubmit={ask}>
          <input
            value={question}
            onChange={(event) => setQuestion(event.target.value)}
            placeholder="例如：这份文档的核心结论是什么？"
            disabled={isAnswering}
          />
          <button type="submit" disabled={!question.trim() || isAnswering}>
            <Send size={18} />
            <span>发送</span>
          </button>
        </form>
      </section>
    </main>
  );
}

function toMessage(error: unknown) {
  if (error instanceof Error) {
    return error.message;
  }
  return '请求失败';
}

async function readError(response: Response) {
  const contentType = response.headers.get('content-type') ?? '';
  if (contentType.includes('application/json')) {
    const payload = (await response.json()) as {
      message?: string;
      detail?: string;
      error?: string;
      path?: string;
    };
    return payload.message ?? payload.detail ?? payload.error ?? `请求失败：${response.status}`;
  }
  const text = await response.text();
  return text || `请求失败：${response.status}`;
}

export default App;
