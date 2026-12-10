package nexus.lexer;

import nexus.model.Diagnostic;
import java.util.List;

public record LexResult(List<Token> tokens, List<Diagnostic> diagnostics) {}
