package nexus.parser;

import nexus.model.Ast;
import nexus.model.Diagnostic;
import java.util.List;

public record ParseResult(Ast.Program program, List<Diagnostic> diagnostics) {
    public boolean hasErrors() { return diagnostics.stream().anyMatch(Diagnostic::isError); }
}
