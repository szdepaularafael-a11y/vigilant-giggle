package nexus.audit;

import java.time.Clock;
import java.util.*;

/** Log somente-anexar, com redação de segredos. A persistência em disco fica para o app Android. */
public final class InMemoryAuditLog implements AuditLog {
    private final List<AuditEntry> list = new ArrayList<>();
    private final Clock clock;

    public InMemoryAuditLog() { this(Clock.systemUTC()); }
    public InMemoryAuditLog(Clock clock) { this.clock = clock; }

    @Override public synchronized void append(String event, String message, Map<String, String> fields) {
        Map<String, String> f = new LinkedHashMap<>();
        for (Map.Entry<String, String> e : fields.entrySet()) f.put(e.getKey(), Redactor.field(e.getKey(), e.getValue()));
        list.add(new AuditEntry(clock.instant(), event, Redactor.text(message), Collections.unmodifiableMap(f)));
    }

    @Override public synchronized List<AuditEntry> entries() { return List.copyOf(list); }

    public synchronized String toJsonLines() {
        StringBuilder sb = new StringBuilder();
        for (AuditEntry e : list) {
            sb.append("{\"time\":\"").append(e.time()).append("\",\"event\":").append(q(e.event()))
              .append(",\"message\":").append(q(e.message())).append(",\"fields\":{");
            boolean first = true;
            for (Map.Entry<String, String> f : e.fields().entrySet()) {
                if (!first) sb.append(','); first = false;
                sb.append(q(f.getKey())).append(':').append(q(f.getValue()));
            }
            sb.append("}}\n");
        }
        return sb.toString();
    }

    private static String q(String s) {
        if (s == null) return "null";
        StringBuilder b = new StringBuilder("\"");
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"': b.append("\\\""); break;
                case '\\': b.append("\\\\"); break;
                case '\n': b.append("\\n"); break;
                case '\r': b.append("\\r"); break;
                case '\t': b.append("\\t"); break;
                default: if (c < 0x20) b.append(String.format("\\u%04x", (int) c)); else b.append(c);
            }
        }
        return b.append('"').toString();
    }
}
