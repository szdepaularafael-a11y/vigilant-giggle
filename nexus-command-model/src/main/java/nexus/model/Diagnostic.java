package nexus.model;

public record Diagnostic(DiagnosticCode code, Severity severity, String message, String suggestion, Span span) {
    public static Diagnostic error(DiagnosticCode c, String msg, String suggestion, Span span) {
        return new Diagnostic(c, Severity.ERROR, msg, suggestion, span);
    }
    public static Diagnostic warning(DiagnosticCode c, String msg, String suggestion, Span span) {
        return new Diagnostic(c, Severity.WARNING, msg, suggestion, span);
    }
    public static Diagnostic info(DiagnosticCode c, String msg, Span span) {
        return new Diagnostic(c, Severity.INFO, msg, null, span);
    }
    public boolean isError() { return severity == Severity.ERROR; }
    public Outcome outcome() { return code.outcome(); }

    /** Formato legível em português. */
    public String render() {
        StringBuilder sb = new StringBuilder();
        sb.append(severity == Severity.ERROR ? "erro" : severity == Severity.WARNING ? "aviso" : "info")
          .append(" [").append(code.code()).append("] ");
        if (span != null && span.line() > 0) sb.append("(").append(span).append(") ");
        sb.append(message);
        if (suggestion != null && !suggestion.isEmpty()) sb.append("\n  sugestão: ").append(suggestion);
        return sb.toString();
    }
}
