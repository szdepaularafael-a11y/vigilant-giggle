package nexus.compiler;

import java.util.List;
import java.util.Map;

public record Profile(String id, String name, String description, List<Step> steps,
                      List<String> expectedEffects, List<String> notGuaranteed, List<String> incompatible) {
    public Profile { steps = List.copyOf(steps); expectedEffects = List.copyOf(expectedEffects);
        notGuaranteed = List.copyOf(notGuaranteed); incompatible = List.copyOf(incompatible); }

    public record Step(String operationId, Map<String, String> params) {
        public Step(String operationId) { this(operationId, Map.of()); }
    }
}
