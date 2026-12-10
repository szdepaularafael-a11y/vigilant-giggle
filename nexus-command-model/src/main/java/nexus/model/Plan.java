package nexus.model;

import java.util.List;

public record Plan(String commandId, PlanMode mode, List<PlannedStep> steps, Risk maxRisk,
                   boolean requiresConfirmation, String explanationPt, String profileId) {
    public Plan { steps = List.copyOf(steps); }
}
