package nexus.compiler;

import nexus.model.*;
import java.util.List;

/** Resultado da compilação de UM comando. {@code plan} é null quando há erro. */
public record CommandResult(Ast.CommandNode node, Outcome outcome, List<Diagnostic> diagnostics, Plan plan) {}
