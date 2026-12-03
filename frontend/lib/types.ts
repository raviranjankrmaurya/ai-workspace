export type ConversationType = "AI_CHAT" | "AI_SEARCH";

export type MessageRole = "USER" | "ASSISTANT" | "SYSTEM";

export type MessageStatus = "STREAMING" | "COMPLETE" | "FAILED";

export interface User {
  id: string;
  emailVerified?: boolean;
  email: string;
  displayName: string;
  username?: string | null;
  profession?: string | null;
  about?: string | null;
  instructions?: string | null;
  role: "USER" | "ADMIN" | "DEVELOPER";
  defaultModelKey: string | null;
  theme: string;
  createdAt: string;
}

export interface ConversationSummary {
  id: string;
  pinned?: boolean;
  archived?: boolean;
  type: ConversationType;
  title: string;
  modelKey: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface Message {
  id: string;
  role: MessageRole;
  content: string;
  modelKey: string | null;
  status: MessageStatus;
  inputTokens: number | null;
  outputTokens: number | null;
  finishReason: string | null;
  errorMessage: string | null;
  createdAt: string;
}

export interface ConversationDetail {
  conversation: ConversationSummary;
  messages: Message[];
  citations?: Citation[];
}

export interface ModelInfo {
  modelKey: string;
  displayName: string;
  provider: string;
  tier: "FAST" | "BALANCED" | "POWERFUL" | string;
  contextWindow: number;
  maxOutputTokens: number;
  capabilities: string[];
  supportsStreaming: boolean;
  supportsTools: boolean;
  isDefault: boolean;
  available: boolean;
}

export interface ProviderInfo {
  key: string;
  displayName: string;
  configured: boolean;
}

export interface Source {
  index: number;
  title: string;
  url: string;
  domain: string;
  snippet: string;
  faviconUrl: string | null;
  publishedAt: string | null;
  thumbnailUrl?: string | null;
  mediaUrl?: string | null;
}

export type ArtifactKind = "PDF" | "DOCX" | "PPTX" | "HTML" | "IMAGE" | "VIDEO" | "OTHER";

export interface Artifact {
  id: string;
  kind: ArtifactKind;
  title: string;
  fileName: string;
  mimeType: string;
  sizeBytes: number;
  conversationId: string | null;
  messageId: string | null;
  inlineViewable: boolean;
  hasPreview: boolean;
  contentUrl: string;
  previewUrl: string | null;
  createdAt: string;
}

export interface ToolDescriptor {
  name: string;
  displayName: string;
  description: string;
  category: "SEARCH" | "MEDIA" | "WEB" | "DOCUMENT";
  inputSchema: Record<string, unknown>;
}

export interface ToolResultDto<T = unknown> {
  tool: string;
  success: boolean;
  summary: string | null;
  data: T | null;
  error: string | null;
  latencyMs: number;
}

export interface SearchHit {
  index: number;
  title: string;
  url: string;
  domain: string;
  snippet: string;
  publishedAt: string | null;
  thumbnailUrl: string | null;
  mediaUrl: string | null;
}

export interface Citation {
  messageId?: string;
  marker: number;
  sourceIndex: number;
  title: string;
  url: string;
  domain: string;
}

export interface SearchAnswer {
  conversationId: string;
  sessionId: string;
  messageId: string;
  query: string;
  answer: string;
  modelKey: string;
  provider: string;
  sources: Source[];
  citations: Citation[];
  relatedQuestions: string[];
  createdAt: string;
}

export interface SearchHistoryItem {
  conversationId: string;
  title: string;
  query: string;
  provider: string | null;
  status: string | null;
  resultCount: number;
  createdAt: string;
  updatedAt: string;
}

export interface SearchDetail {
  conversation: ConversationSummary;
  query: string;
  provider: string;
  status: string;
  latencyMs: number | null;
  relatedQuestions: string[];
  messages: Message[];
  sources: Source[];
  citations: Citation[];
}

export interface UsageSummary {
  messages: number;
  inputTokens: number;
  outputTokens: number;
  chatConversations: number;
  searchConversations: number;
}

export interface AuthSession {
  /** Only present on register: whether the verification mail really left. */
  verification?: VerificationStatus;
  accessToken: string;
  tokenType: string;
  expiresInSeconds: number;
  user: User;
}

export interface PageMeta {
  page: number;
  size: number;
  total: number;
  totalPages: number;
}

export interface DiscoverItem {
  title: string;
  url: string;
  domain: string;
  snippet: string;
  publishedAt: string | null;
  thumbnailUrl: string | null;
  mediaUrl: string | null;
}

export interface DiscoverFeed {
  topic: string;
  provider: string;
  items: DiscoverItem[];
  generatedAt: string;
  cached: boolean;
}

export type AskMode = "SEARCH" | "CHAT";

export interface UserKey {
  provider: string;
  hint: string;
  configured: boolean;
  serverConfigured: boolean;
  baseUrl: string | null;
  model: string | null;
  custom: boolean;
  updatedAt: string;
  lastUsedAt: string | null;
}

export interface VerificationStatus {
  sent: boolean;
  transportConfigured: boolean;
  transport: string;
  message: string;
}

export interface UploadedFile {
  id: string;
  filename: string;
  contentType: string;
  sizeBytes: number;
  readable: boolean;
  createdAt: string;
}

export interface Project {
  id: string;
  name: string;
  description: string | null;
  documentCount: number;
  updatedAt: string;
}

export interface ProjectDetail {
  id: string;
  name: string;
  description: string | null;
  documents: UploadedFile[];
}

export interface DirectThread {
  id: string;
  peerUsername: string;
  peerDisplayName: string;
  lastMessage: string;
  updatedAt: string;
}

export interface DirectMessage {
  id: string;
  kind: "USER" | "AI";
  senderUsername: string;
  senderDisplayName: string;
  content: string;
  fileId: string | null;
  createdAt: string;
}
