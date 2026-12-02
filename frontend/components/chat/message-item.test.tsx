import { describe, expect, it, vi } from "vitest";
import { screen } from "@testing-library/react";
import { render } from "../../test/render";
import { MessageItem } from "./message-item";
import type { ChatMessageView } from "@/lib/hooks/use-chat";

const assistantMessage: ChatMessageView = {
  id: "m1",
  role: "ASSISTANT",
  content: "Here is code:\n\n```java\nint x = 1;\n```\n\nDone.",
  modelKey: "gpt-4o-mini",
  status: "COMPLETE",
  inputTokens: 10,
  outputTokens: 20,
  finishReason: "stop",
  errorMessage: null,
  createdAt: new Date().toISOString(),
};

describe("MessageItem", () => {
  it("renders assistant markdown with a code block and copy control", () => {
    render(<MessageItem message={assistantMessage} isStreaming={false} />);
    expect(screen.getByText(/Here is code/)).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Copy code" })).toBeInTheDocument();
    expect(screen.getByText("java")).toBeInTheDocument();
  });

  it("shows a streaming placeholder before content arrives", () => {
    render(
      <MessageItem
        message={{ ...assistantMessage, content: "", status: "STREAMING" }}
        isStreaming
      />,
    );
    expect(screen.getByText(/Thinking/)).toBeInTheDocument();
  });

  it("renders user messages with an edit action", () => {
    const onEdit = vi.fn();
    render(
      <MessageItem
        message={{ ...assistantMessage, role: "USER", content: "Refactor this" }}
        isStreaming={false}
        onEdit={onEdit}
      />,
    );
    expect(screen.getByText("Refactor this")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Edit message" })).toBeInTheDocument();
  });

  it("surfaces a failed response", () => {
    render(
      <MessageItem
        message={{ ...assistantMessage, status: "FAILED", errorMessage: "Provider timed out" }}
        isStreaming={false}
      />,
    );
    expect(screen.getByText("failed")).toBeInTheDocument();
    expect(screen.getByText("Provider timed out")).toBeInTheDocument();
  });
});
