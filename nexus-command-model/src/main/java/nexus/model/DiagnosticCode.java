package nexus.model;

public enum DiagnosticCode {
    UNTERMINATED_STRING("NCL-E000", Outcome.SYNTAX_ERROR),
    UNEXPECTED_TOKEN("NCL-E001", Outcome.SYNTAX_ERROR),
    MISSING_NEXUS_KEYWORD("NCL-E002", Outcome.SYNTAX_ERROR),
    UNKNOWN_COMMAND("NCL-E100", Outcome.UNKNOWN_COMMAND),
    MISSING_ARGUMENT("NCL-E101", Outcome.INVALID_ARGUMENT),
    INVALID_ARGUMENT("NCL-E110", Outcome.INVALID_ARGUMENT),
    UNKNOWN_FLAG("NCL-E111", Outcome.INVALID_ARGUMENT),
    TOO_MANY_ARGUMENTS("NCL-E112", Outcome.INVALID_ARGUMENT),
    DUPLICATE_FLAG("NCL-E113", Outcome.INVALID_ARGUMENT),
    CAPABILITY_UNSUPPORTED("NCL-E200", Outcome.UNSUPPORTED),
    CAPABILITY_UNVERIFIED("NCL-E201", Outcome.UNSUPPORTED),
    PERMISSION_MISSING("NCL-E300", Outcome.PERMISSION_MISSING),
    BLOCKED_BY_POLICY("NCL-E400", Outcome.BLOCKED),
    DRY_RUN_NOTICE("NCL-I001", Outcome.OK),
    SIMULATION_NOTICE("NCL-I002", Outcome.OK),
    PLAN_ONLY_NOTICE("NCL-I003", Outcome.OK),
    DIAGNOSED("NCL-I004", Outcome.OK);

    private final String code;
    private final Outcome outcome;
    DiagnosticCode(String code, Outcome outcome) { this.code = code; this.outcome = outcome; }
    public String code() { return code; }
    public Outcome outcome() { return outcome; }
}
