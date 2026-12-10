package nexus.model;

import java.util.*;

public record PlannedStep(
        String operationId, AdapterKind adapter, AdapterKind intendedAdapter, Risk risk,
        boolean readOnly, boolean reversible, Availability availability,
        Map<String, String> params, String verification, String description) {
    public PlannedStep {
        params = Collections.unmodifiableMap(new LinkedHashMap<>(params));
    }
}
