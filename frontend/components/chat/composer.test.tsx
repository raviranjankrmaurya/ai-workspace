import { describe, expect, it, vi } from "vitest";
import { screen } from "@testing-library/react";
import { render } from "../../test/render";
import userEvent from "@testing-library/user-event";
import { Composer } from "./composer";

vi.mock("@/lib/hooks/use-models", () => ({
  useProviders: () => ({ data: [], isLoading: false, error: null }),
  useModels: () => ({
    data: [
      {
        modelKey: "gpt-4o-mini",
        displayName: "GPT-4o mini",
        provider: "openai",
        tier: "FAST",
        contextWindow: 128000,
        maxOutputTokens: 4096,
        capabilities: ["chat"],
        supportsStreaming: true,
        supportsTools: true,
        isDefault: true,
        available: true,
      },
    ],
    isLoading: false,
    error: null,
  }),
}));

function setup(props: Partial<React.ComponentProps<typeof Composer>> = {}) {
  const onChange = vi.fn();
  const onSubmit = vi.fn();
  const onModelChange = vi.fn();
  render(
    <Composer
      value=""
      onChange={onChange}
      onSubmit={onSubmit}
      modelKey="auto"
      onModelChange={onModelChange}
      {...props}
    />,
  );
  return { onChange, onSubmit, onModelChange };
}

describe("Composer", () => {
  it("disables the send button when the message is empty", () => {
    setup();
    expect(screen.getByRole("button", { name: "Send message" })).toBeDisabled();
  });

  it("submits on Enter and keeps Shift+Enter for new lines", async () => {
    const user = userEvent.setup();
    const { onSubmit } = setup({ value: "hello" });

    const textarea = screen.getByLabelText("Message");
    await user.click(textarea);
    await user.keyboard("{Shift>}{Enter}{/Shift}");
    expect(onSubmit).not.toHaveBeenCalled();

    await user.keyboard("{Enter}");
    expect(onSubmit).toHaveBeenCalledTimes(1);
  });

  it("swaps send for stop while streaming", () => {
    const onStop = vi.fn();
    setup({ value: "hello", streaming: true, onStop });
    expect(screen.getByRole("button", { name: /stop/i })).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Send message" })).not.toBeInTheDocument();
  });
});
