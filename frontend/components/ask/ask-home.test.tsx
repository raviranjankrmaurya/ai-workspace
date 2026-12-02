import { describe, expect, it, vi } from "vitest";
import { screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { render } from "../../test/render";
import { AskHome } from "./ask-home";

vi.mock("next/navigation", () => ({
  useRouter: () => ({ push: vi.fn(), replace: vi.fn(), prefetch: vi.fn() }),
  usePathname: () => "/",
}));

vi.mock("next/link", () => ({
  default: ({ children, href }: { children: React.ReactNode; href: string }) => (
    <a href={href}>{children}</a>
  ),
}));

const ask = vi.fn();

vi.mock("@/lib/hooks/use-models", () => ({
  useModels: () => ({ data: [], isLoading: false, error: null }),
  useProviders: () => ({ data: [], isLoading: false, error: null }),
}));

vi.mock("@/lib/hooks/use-ask", () => ({
  useAsk: () => ({
    question: "",
    answer: "",
    sources: [],
    citations: [],
    relatedQuestions: [],
    conversationId: null,
    modelKey: null,
    provider: null,
    incognito: false,
    streaming: false,
    error: null,
    ask,
    stop: vi.fn(),
    reset: vi.fn(),
  }),
}));

describe("AskHome", () => {
  it("shows the unified hero and asks in search mode by default", async () => {
    const user = userEvent.setup();
    render(<AskHome />);

    expect(screen.getByRole("heading", { name: "What do you want to know?" })).toBeInTheDocument();

    await user.type(screen.getByLabelText("Question"), "spring boot 3.4 changes");
    await user.click(screen.getByRole("button", { name: "Ask" }));

    await waitFor(() => expect(ask).toHaveBeenCalledTimes(1));
    expect(ask.mock.calls[0][0]).toBe("spring boot 3.4 changes");
    expect(ask.mock.calls[0][1]).toMatchObject({ mode: "SEARCH" });
  });

  it("switches to chat mode before asking", async () => {
    const user = userEvent.setup();
    render(<AskHome />);

    await user.click(screen.getByRole("button", { name: /^Chat$/ }));
    await user.type(screen.getByLabelText("Question"), "explain sse");
    await user.click(screen.getByRole("button", { name: "Ask" }));

    await waitFor(() => expect(ask).toHaveBeenCalled());
    expect(ask.mock.calls.at(-1)?.[1]).toMatchObject({ mode: "CHAT" });
  });

  it("runs a suggestion immediately", async () => {
    const user = userEvent.setup();
    render(<AskHome />);

    await user.click(screen.getByRole("button", { name: "Explain SSE vs WebSockets" }));
    await waitFor(() => expect(ask).toHaveBeenCalled());
    expect(ask.mock.calls.at(-1)?.[1]).toMatchObject({ mode: "CHAT" });
  });
});
