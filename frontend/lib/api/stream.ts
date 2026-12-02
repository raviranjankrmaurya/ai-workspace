import { API_BASE_URL, API_DESCRIPTION, ApiError, refreshAccessToken } from "./client";
import { useAuthStore } from "../stores/auth-store";

export type StreamHandler = (event: string, data: unknown) => void;

interface StreamOptions {
  path: string;
  body: unknown;
  onEvent: StreamHandler;
  signal?: AbortSignal;
  retryOnUnauthorized?: boolean;
}

/**
 * Reads a POST Server-Sent Events response with fetch (EventSource cannot send
 * an Authorization header or a JSON body).
 */
export async function streamRequest({
  path,
  body,
  onEvent,
  signal,
  retryOnUnauthorized = true,
}: StreamOptions): Promise<void> {
  const token = useAuthStore.getState().accessToken;
  const headers: Record<string, string> = {
    "Content-Type": "application/json",
    Accept: "text/event-stream",
  };
  if (token) headers.Authorization = `Bearer ${token}`;

  let response: Response;
  try {
    response = await fetch(`${API_BASE_URL}${path}`, {
      method: "POST",
      headers,
      body: JSON.stringify(body),
      credentials: "include",
      signal,
    });
  } catch (caught) {
    if ((caught as Error)?.name === "AbortError") throw caught;
    throw new ApiError(
      0,
      "NETWORK_ERROR",
      `Cannot reach the Ratvic API (${API_DESCRIPTION}). Check that the backend is running.`,
    );
  }

  if (response.status === 401 && retryOnUnauthorized) {
    const refreshed = await refreshAccessToken();
    if (refreshed) return streamRequest({ path, body, onEvent, signal, retryOnUnauthorized: false });
  }

  if (!response.ok) {
    let code = "STREAM_FAILED";
    let message = "The stream could not be started.";
    try {
      const payload = await response.json();
      code = payload?.error?.code ?? code;
      message = payload?.error?.message ?? message;
    } catch {
      /* response had no JSON body */
    }
    throw new ApiError(response.status, code, message);
  }

  if (!response.body) throw new ApiError(500, "STREAM_FAILED", "The response contained no body.");

  const reader = response.body.getReader();
  const decoder = new TextDecoder();
  let buffer = "";
  // A proxy may close the connection as soon as the stream finishes, which surfaces as a read error
  // even though we already received the terminal event. Track it so a completed answer is not
  // reported as a failure.
  let terminalEventSeen = false;
  const emit: StreamHandler = (event, data) => {
    if (event === "done" || event === "error") terminalEventSeen = true;
    onEvent(event, data);
  };

  try {
    for (;;) {
      const { done, value } = await reader.read();
      if (done) break;
      buffer += decoder.decode(value, { stream: true });

      let separator = buffer.indexOf("\n\n");
      while (separator !== -1) {
        const rawEvent = buffer.slice(0, separator);
        buffer = buffer.slice(separator + 2);
        separator = buffer.indexOf("\n\n");
        dispatch(rawEvent, emit);
      }
    }
    if (buffer.trim().length > 0) dispatch(buffer, emit);
  } catch (error) {
    if (!terminalEventSeen) throw error;
  } finally {
    reader.releaseLock();
  }
}

function dispatch(rawEvent: string, onEvent: StreamHandler) {
  let eventName = "message";
  const dataLines: string[] = [];
  for (const line of rawEvent.split("\n")) {
    if (line.startsWith("event:")) {
      eventName = line.slice(6).trim();
    } else if (line.startsWith("data:")) {
      dataLines.push(line.slice(5).trimStart());
    }
  }
  if (dataLines.length === 0) return;
  const payload = dataLines.join("\n");
  let parsed: unknown = payload;
  try {
    parsed = JSON.parse(payload);
  } catch {
    /* keep raw text */
  }
  onEvent(eventName, parsed);
}
