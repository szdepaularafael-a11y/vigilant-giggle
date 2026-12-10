package nexus.tx;

import nexus.model.Risk;
import java.time.Instant;
import java.util.*;

public final class Transaction {
    private final String id;
    private final Instant time;
    private final String commandId;
    private final String profileId;
    private final Risk risk;
    private final List<TxEntry> entries = new ArrayList<>();
    private volatile TxStatus status = TxStatus.OPEN;

    Transaction(String id, Instant time, String commandId, String profileId, Risk risk) {
        this.id = id; this.time = time; this.commandId = commandId; this.profileId = profileId; this.risk = risk;
    }
    public String id() { return id; }
    public Instant time() { return time; }
    public String commandId() { return commandId; }
    public String profileId() { return profileId; }
    public Risk risk() { return risk; }
    public TxStatus status() { return status; }
    public synchronized List<TxEntry> entries() { return List.copyOf(entries); }
    synchronized void add(TxEntry e) { entries.add(e); }
    void status(TxStatus s) { this.status = s; }
}
