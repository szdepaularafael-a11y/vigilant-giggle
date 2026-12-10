package nexus.runtime;

import nexus.model.AdapterKind;
import java.util.Map;
import java.util.Optional;

/** Nunca altera nada e rotula toda saída como SIMULADA, para não ser confundida com execução real. */
public final class SimulationAdapter implements ExecutionAdapter {
    @Override public AdapterKind kind() { return AdapterKind.SIMULATION; }
    @Override public boolean supports(String operationId) { return true; }
    @Override public Optional<String> readCurrent(String operationId, Map<String, String> params) { return Optional.empty(); }
    @Override public String execute(String operationId, Map<String, String> params) {
        return "[SIMULADO] " + operationId + " " + params + " — nenhuma alteração foi feita";
    }
    @Override public boolean verify(String operationId, Map<String, String> params) { return true; }
    @Override public boolean restore(String operationId, Map<String, String> params, String previous) { return false; }
}
