package nexus.compiler;

import nexus.model.Risk;
import java.util.List;
import java.util.Set;

/** Entrada do catálogo de comandos (item 4 da especificação). */
public record CommandSpec(
        String id, String action, String targetLiteral, List<ParamSpec> params, Set<String> flags,
        Risk baseRisk, ImplState state, CommandKind kind, String description,
        List<String> operations, List<String> preconditions, String postValidation,
        String rollbackStrategy, List<String> tests) {
    public CommandSpec {
        params = List.copyOf(params); flags = Set.copyOf(flags); operations = List.copyOf(operations);
        preconditions = List.copyOf(preconditions); tests = List.copyOf(tests);
    }
}
