import { describe, expect, it, vi } from "vitest";
import { screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { render } from "../../test/render";
import { ArtifactViewer } from "./artifact-viewer";
import type { Artifact } from "@/lib/types";

function artifact(overrides: Partial<Artifact> = {}): Artifact {
  return {
    id: "a1",
    kind: "PDF",
    title: "Quarterly review",
    fileName: "quarterly-review.pdf",
    mimeType: "application/pdf",
    sizeBytes: 2048,
    conversationId: "c1",
    messageId: "m1",
    inlineViewable: true,
    hasPreview: true,
    contentUrl: "/api/v1/artifacts/a1/content?token=abc",
    previewUrl: "/api/v1/artifacts/a1/content?token=abc&variant=preview",
    createdAt: new Date().toISOString(),
    ...overrides,
  };
}

describe("ArtifactViewer", () => {
  it("renders a PDF in a frame with download and open actions", () => {
    render(<ArtifactViewer artifact={artifact()} onClose={vi.fn()} />);

    const frame = screen.getByTitle("Quarterly review");
    expect(frame.tagName).toBe("IFRAME");
    expect(frame).toHaveAttribute("src", "/api/v1/artifacts/a1/content?token=abc");
    expect(screen.getByText(/quarterly-review\.pdf/)).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Download" })).toHaveAttribute("download");
    expect(screen.getByRole("link", { name: "Open in new tab" })).toHaveAttribute("target", "_blank");
    expect(screen.getByText("100%")).toBeInTheDocument();
  });

  it("uses the HTML preview for Word documents", () => {
    render(
      <ArtifactViewer
        artifact={artifact({ kind: "DOCX", mimeType: "application/vnd.openxmlformats-officedocument.wordprocessingml.document" })}
        onClose={vi.fn()}
      />,
    );
    expect(screen.getByTitle("Quarterly review")).toHaveAttribute(
      "src",
      "/api/v1/artifacts/a1/content?token=abc&variant=preview",
    );
  });

  it("zooms in and out", async () => {
    const user = userEvent.setup();
    render(<ArtifactViewer artifact={artifact()} onClose={vi.fn()} />);

    await user.click(screen.getByRole("button", { name: "Zoom in" }));
    expect(screen.getByText("115%")).toBeInTheDocument();

    await user.click(screen.getByRole("button", { name: "Zoom out" }));
    await user.click(screen.getByRole("button", { name: "Zoom out" }));
    expect(screen.getByText("85%")).toBeInTheDocument();

    await user.click(screen.getByRole("button", { name: "Reset zoom" }));
    expect(screen.getByText("100%")).toBeInTheDocument();
  });

  it("renders images natively", () => {
    render(<ArtifactViewer artifact={artifact({ kind: "IMAGE", mimeType: "image/png" })} onClose={vi.fn()} />);
    expect(screen.getByRole("img", { name: "Quarterly review" })).toHaveAttribute(
      "src",
      "/api/v1/artifacts/a1/content?token=abc",
    );
  });

  it("renders nothing without an artifact", () => {
    const { container } = render(<ArtifactViewer artifact={null} onClose={vi.fn()} />);
    expect(container).toBeEmptyDOMElement();
  });
});
