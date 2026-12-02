import { describe, expect, it, vi } from "vitest";
import { screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { render } from "../../test/render";
import { SearchView } from "./search-view";

vi.mock("@/lib/hooks/use-models", () => ({
  useProviders: () => ({ data: [], isLoading: false, error: null }),
  useModels: () => ({ data: [], isLoading: false, error: null }),
  useProviders: () => ({ data: [], isLoading: false, error: null }),
}));

vi.mock("@/lib/hooks/use-search", () => ({
  useSearch: () => ({
    query: "",
    answer: "",
    sources: [],
    citations: [],
    relatedQuestions: [],
    streaming: false,
    error: null,
    run: vi.fn(),
    stop: vi.fn(),
    setError: vi.fn(),
  }),
}));

vi.mock("@/lib/api/endpoints", () => ({
  toolsApi: {
    images: vi.fn(async () => ({
      tool: "image_search",
      success: true,
      summary: "1 result",
      error: null,
      latencyMs: 12,
      data: [
        {
          index: 1,
          title: "Rust logo",
          url: "https://rust-lang.org",
          domain: "rust-lang.org",
          snippet: "",
          publishedAt: null,
          thumbnailUrl: "https://img.example.com/t1.jpg",
          mediaUrl: "https://img.example.com/full1.jpg",
        },
      ],
    })),
    videos: vi.fn(),
    news: vi.fn(),
  },
  artifactsApi: { list: vi.fn() },
}));

describe("SearchView verticals", () => {
  it("switches to images and renders thumbnails", async () => {
    const user = userEvent.setup();
    render(<SearchView />);

    await user.click(screen.getByRole("button", { name: /images/i }));
    await user.type(screen.getByLabelText("Search query"), "rust logo");
    await user.click(screen.getByRole("button", { name: "Search" }));

    await waitFor(() => expect(screen.getByAltText("Rust logo")).toBeInTheDocument());
    expect(screen.getByAltText("Rust logo")).toHaveAttribute("src", "https://img.example.com/t1.jpg");
  });
});
