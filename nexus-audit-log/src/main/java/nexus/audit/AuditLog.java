package nexus.audit;

import java.util.List;
import java.util.Map;

public interface AuditLog {
    void append(String event, String message, Map<String, String> fields);
    default void append(String event, String message) { append(event, message, Map.of()); }
    List<AuditEntry> entries();
}
