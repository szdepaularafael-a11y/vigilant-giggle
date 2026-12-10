package nexus.runtime;

public record StepResult(String operationId, StepStatus status, String detail, String before, String after) {}
