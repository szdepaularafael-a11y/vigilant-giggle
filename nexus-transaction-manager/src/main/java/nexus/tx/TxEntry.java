package nexus.tx;

import nexus.model.AdapterKind;
import java.util.Map;

/** Um passo que altera estado: valor anterior, valor pretendido, valor observado depois. */
public final class TxEntry {
    private final String operationId;
    private final AdapterKind adapter;
    private final Map<String, String> params;
    private final String previous;
    private final boolean reversible;
    private volatile String observed;
    private volatile EntryStatus status = EntryStatus.PENDING;
    private volatile String note = "";

    TxEntry(String operationId, AdapterKind adapter, Map<String, String> params, String previous, boolean reversible) {
        this.operationId = operationId; this.adapter = adapter; this.params = Map.copyOf(params);
        this.previous = previous; this.reversible = reversible;
    }
    public String operationId() { return operationId; }
    public AdapterKind adapter() { return adapter; }
    public Map<String, String> params() { return params; }
    public String previous() { return previous; }
    public boolean reversible() { return reversible; }
    public String observed() { return observed; }
    public EntryStatus status() { return status; }
    public String note() { return note; }
    void set(EntryStatus s, String note) { this.status = s; this.note = note == null ? "" : note; }
    void observed(String o) { this.observed = o; }
}
