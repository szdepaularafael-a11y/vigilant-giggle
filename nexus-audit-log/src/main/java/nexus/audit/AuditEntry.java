package nexus.audit;

import java.time.Instant;
import java.util.Map;

public record AuditEntry(Instant time, String event, String message, Map<String, String> fields) {}
