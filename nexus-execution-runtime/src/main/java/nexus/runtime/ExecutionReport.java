package nexus.runtime;

import java.util.List;

public record ExecutionReport(ExecStatus status, List<StepResult> steps, String txId, String messagePt) {
    public ExecutionReport { steps = List.copyOf(steps); }
}
