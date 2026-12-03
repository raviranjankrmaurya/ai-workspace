import { apiFetch, apiFetchPage } from "./client";
import type {
  Artifact,
  DiscoverFeed,
  UserKey,
  VerificationStatus,
  SearchHit,
  ToolDescriptor,
  ToolResultDto,
  AuthSession,
  ConversationDetail,
  ConversationSummary,
  ModelInfo,
  ProviderInfo,
  SearchAnswer,
  SearchDetail,
  SearchHistoryItem,
  Source,
  UsageSummary,
  User,
} from "../types";

export const authApi = {
  register: (payload: { email: string; password: string; displayName?: string }) =>
    apiFetch<AuthSession>("/api/v1/auth/register", { method: "POST", body: JSON.stringify(payload) }),
  login: (payload: { email: string; password: string }) =>
    apiFetch<AuthSession>("/api/v1/auth/login", { method: "POST", body: JSON.stringify(payload) }),
  me: () => apiFetch<User>("/api/v1/auth/me"),
  googleLogin: (idToken: string) =>
    apiFetch<AuthSession>("/api/v1/auth/oauth/google", {
      method: "POST",
      body: JSON.stringify({ idToken }),
    }),
  updateProfile: (payload: {
    displayName?: string;
    defaultModelKey?: string;
    theme?: string;
    username?: string;
    profession?: string;
    about?: string;
    instructions?: string;
  }) =>
    apiFetch<User>("/api/v1/users/me", { method: "PATCH", body: JSON.stringify(payload) }),
};

export const modelsApi = {
  list: () => apiFetch<ModelInfo[]>("/api/v1/models"),
  available: () => apiFetch<ModelInfo[]>("/api/v1/models/available"),
  providers: () => apiFetch<ProviderInfo[]>("/api/v1/models/providers"),
  /** Drops the backend catalog cache so a newly added key shows up immediately. */
  refresh: () => apiFetch<ModelInfo[]>("/api/v1/models/refresh", { method: "POST" }),
};

export const keysApi = {
  list: () => apiFetch<UserKey[]>("/api/v1/users/me/keys"),
  save: (provider: string, apiKey: string, baseUrl?: string, model?: string) =>
    apiFetch<UserKey>(`/api/v1/users/me/keys/${provider}`, {
      method: "PUT",
      body: JSON.stringify({ apiKey, baseUrl, model }),
    }),
  remove: (provider: string) =>
    apiFetch<void>(`/api/v1/users/me/keys/${provider}`, { method: "DELETE" }),
};

export const verificationApi = {
  verify: (token: string) =>
    apiFetch<import("../types").User>("/api/v1/auth/verify-email", {
      method: "POST",
      body: JSON.stringify({ token }),
    }),
  verifyOtp: (email: string, otp: string) =>
    apiFetch<import("../types").User>("/api/v1/auth/verify-email/otp", {
      method: "POST",
      body: JSON.stringify({ email, otp }),
    }),
  resend: () =>
    apiFetch<VerificationStatus>("/api/v1/auth/resend-verification", { method: "POST" }),
};

export const conversationsApi = {
  /** Type-agnostic session update: rename, pin, archive. */
  update: (id: string, patch: { title?: string; pinned?: boolean; archived?: boolean }) =>
    apiFetch<import("../types").ConversationSummary>(`/api/v1/conversations/${id}`, {
      method: "PATCH",
      body: JSON.stringify(patch),
    }),
  remove: (id: string) => apiFetch<void>(`/api/v1/conversations/${id}`, { method: "DELETE" }),
};

export const discoverApi = {
  feed: (topic: string, limit = 12) =>
    apiFetch<DiscoverFeed>(`/api/v1/discover?topic=${encodeURIComponent(topic)}&limit=${limit}`),
  topics: () => apiFetch<string[]>("/api/v1/discover/topics"),
};

export const chatApi = {
  listConversations: (query?: string) =>
    apiFetchPage<ConversationSummary[]>(
      `/api/v1/chat/conversations?size=50${query ? `&q=${encodeURIComponent(query)}` : ""}`,
    ),
  createConversation: (payload: { title?: string; modelKey?: string } = {}) =>
    apiFetch<ConversationSummary>("/api/v1/chat/conversations", {
      method: "POST",
      body: JSON.stringify(payload),
    }),
  getConversation: (id: string) => apiFetch<ConversationDetail>(`/api/v1/chat/conversations/${id}`),
  updateConversation: (id: string, patch: { title?: string; pinned?: boolean; archived?: boolean }) =>
    apiFetch<import("../types").ConversationSummary>(`/api/v1/chat/conversations/${id}`, {
      method: "PATCH",
      body: JSON.stringify(patch),
    }),
  renameConversation: (id: string, title: string) =>
    apiFetch<ConversationSummary>(`/api/v1/chat/conversations/${id}`, {
      method: "PATCH",
      body: JSON.stringify({ title }),
    }),
  editMessage: (messageId: string, content: string) =>
    apiFetch<import("../types").Message>(`/api/v1/chat/messages/${messageId}`, {
      method: "PATCH",
      body: JSON.stringify({ content }),
    }),
  exportConversation: (id: string, format: "pdf" | "docx" | "pptx" | "html", title?: string) =>
    apiFetch<Artifact>(
      `/api/v1/chat/conversations/${id}/export?format=${format}${title ? `&title=${encodeURIComponent(title)}` : ""}`,
      { method: "POST" },
    ),
  deleteConversation: (id: string) =>
    apiFetch<null>(`/api/v1/chat/conversations/${id}`, { method: "DELETE" }),
};

export const searchApi = {
  history: (query?: string) =>
    apiFetchPage<SearchHistoryItem[]>(
      `/api/v1/search/history?size=50${query ? `&q=${encodeURIComponent(query)}` : ""}`,
    ),
  detail: (conversationId: string) => apiFetch<SearchDetail>(`/api/v1/search/history/${conversationId}`),
  sources: (conversationId: string) =>
    apiFetch<Source[]>(`/api/v1/search/history/${conversationId}/sources`),
  delete: (conversationId: string) =>
    apiFetch<null>(`/api/v1/search/history/${conversationId}`, { method: "DELETE" }),
  search: (payload: { query: string; modelKey?: string; maxResults?: number }) =>
    apiFetch<SearchAnswer>("/api/v1/search", { method: "POST", body: JSON.stringify(payload) }),
};

export const toolsApi = {
  catalog: () => apiFetch<ToolDescriptor[]>("/api/v1/tools"),
  run: <T = unknown>(name: string, args: Record<string, unknown>) =>
    apiFetch<ToolResultDto<T>>(`/api/v1/tools/${name}`, {
      method: "POST",
      body: JSON.stringify(args),
    }),
  images: (query: string, maxResults = 8) =>
    toolsApi.run<SearchHit[]>("image_search", { query, maxResults }),
  videos: (query: string, maxResults = 6) =>
    toolsApi.run<SearchHit[]>("video_search", { query, maxResults }),
  news: (query: string, maxResults = 8) =>
    toolsApi.run<SearchHit[]>("news_search", { query, maxResults }),
};

export const artifactsApi = {
  list: (conversationId?: string) =>
    apiFetch<Artifact[]>(`/api/v1/artifacts${conversationId ? `?conversationId=${conversationId}` : ""}`),
  get: (id: string) => apiFetch<Artifact>(`/api/v1/artifacts/${id}`),
};

export const usageApi = {
  summary: () => apiFetch<UsageSummary>("/api/v1/usage/summary"),
};

export const filesApi = {
  upload: async (file: File) => {
    const body = new FormData();
    body.append("file", file);
    return apiFetch<import("../types").UploadedFile>("/api/v1/files", { method: "POST", body });
  },
  list: () => apiFetch<import("../types").UploadedFile[]>("/api/v1/files"),
};

export const projectsApi = {
  list: () => apiFetch<import("../types").Project[]>("/api/v1/projects"),
  create: (name: string, description?: string) =>
    apiFetch<import("../types").Project>("/api/v1/projects", {
      method: "POST",
      body: JSON.stringify({ name, description }),
    }),
  detail: (id: string) => apiFetch<import("../types").ProjectDetail>(`/api/v1/projects/${id}`),
  addDocument: (id: string, fileId: string) =>
    apiFetch<import("../types").ProjectDetail>(`/api/v1/projects/${id}/documents`, {
      method: "POST",
      body: JSON.stringify({ fileId }),
    }),
  removeDocument: (id: string, fileId: string) =>
    apiFetch<void>(`/api/v1/projects/${id}/documents/${fileId}`, { method: "DELETE" }),
  remove: (id: string) => apiFetch<void>(`/api/v1/projects/${id}`, { method: "DELETE" }),
};

export const directApi = {
  threads: () => apiFetch<import("../types").DirectThread[]>("/api/v1/direct/threads"),
  open: (username: string) =>
    apiFetch<import("../types").DirectThread>("/api/v1/direct/threads", {
      method: "POST",
      body: JSON.stringify({ username }),
    }),
  messages: (id: string) =>
    apiFetch<import("../types").DirectMessage[]>(`/api/v1/direct/threads/${id}/messages`),
  send: (id: string, content: string, fileId?: string) =>
    apiFetch<import("../types").DirectMessage[]>(`/api/v1/direct/threads/${id}/messages`, {
      method: "POST",
      body: JSON.stringify({ content, fileId }),
    }),
};
