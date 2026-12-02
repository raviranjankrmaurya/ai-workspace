import { FlaskConical } from "lucide-react";
import { ComingSoon } from "@/components/common/coming-soon";

export default function ResearchPage() {
  return (
    <ComingSoon
      icon={FlaskConical}
      title="Research"
      summary="Multi-step research runs that plan, gather, cross-check and write up a report with a full source trail."
      planned={[
        "A research plan generated from the brief, reviewable before it runs",
        "Parallel source gathering with deduplication across providers",
        "Claim-level verification with conflicting-evidence notes",
        "Exportable report with a bibliography and per-section citations",
      ]}
    />
  );
}
