import { Bot } from "lucide-react";
import { ComingSoon } from "@/components/common/coming-soon";

export default function AgentsPage() {
  return (
    <ComingSoon
      icon={Bot}
      title="Agents"
      summary="Long-running agents that can use tools, run code and work across multiple steps with approval gates."
      planned={[
        "Tool registry with per-user permission scopes",
        "Explicit approval before any write action leaves the workspace",
        "Step timeline with inputs, outputs and failure recovery",
        "Scheduled and triggered runs with audit history",
      ]}
    />
  );
}
