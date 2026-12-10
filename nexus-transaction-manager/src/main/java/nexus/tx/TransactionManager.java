package nexus.tx;

import nexus.model.AdapterKind;
import nexus.model.Risk;
import java.time.Clock;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Registra valor anterior/pretendido/observado e reverte somente o que for seguramente recuperável.
 * O armazenamento é em memória; persistência fica a cargo do app Android (não implementada aqui).
 */
public final class TransactionManager {
    private final List<Transaction> txs = new ArrayList<>();
    private final Clock clock;
    private int seq = 0;

    public TransactionManager() { this(Clock.systemUTC()); }
    public TransactionManager(Clock clock) { this.clock = clock; }

    public synchronized Transaction begin(String commandId, String profileId, Risk risk) {
        Transaction t = new Transaction("tx-" + (++seq), clock.instant(), commandId, profileId, risk);
        txs.add(t);
        return t;
    }

    public TxEntry record(Transaction t, String op, AdapterKind adapter, Map<String, String> params, String previous, boolean reversible) {
        TxEntry e = new TxEntry(op, adapter, params, previous, reversible);
        t.add(e);
        return e;
    }

    public void applied(TxEntry e, String observed) { e.observed(observed); e.set(EntryStatus.APPLIED, ""); }
    public void failed(TxEntry e, String why) { e.set(EntryStatus.FAILED, why); }

    public void commit(Transaction t) {
        boolean anyFailed = t.entries().stream().anyMatch(e -> e.status() == EntryStatus.FAILED);
        t.status(anyFailed ? TxStatus.FAILED : TxStatus.APPLIED);
    }

    public synchronized Optional<Transaction> find(String ref) {
        if (ref.equalsIgnoreCase("last")) {
            for (int i = txs.size() - 1; i >= 0; i--) {
                Transaction t = txs.get(i);
                if (t.status() == TxStatus.APPLIED || t.status() == TxStatus.FAILED || t.status() == TxStatus.ROLLBACK_INCOMPLETE) return Optional.of(t);
            }
            return Optional.empty();
        }
        return txs.stream().filter(t -> t.id().equalsIgnoreCase(ref)).findFirst();
    }

    /** Reverte entradas APPLIED e reversíveis, em ordem inversa, e confere o estado após restaurar. */
    public RollbackReport rollback(String ref, Restorer r) {
        Optional<Transaction> ot = find(ref);
        if (ot.isEmpty()) return new RollbackReport(ref, RollbackReport.Status.NOT_FOUND, List.of("transação não encontrada: " + ref));
        return rollback(ot.get(), r);
    }

    public RollbackReport rollback(Transaction t, Restorer r) {
        List<String> lines = new ArrayList<>();
        List<TxEntry> es = new ArrayList<>(t.entries());
        Collections.reverse(es);
        int restored = 0, failed = 0, notRev = 0;
        for (TxEntry e : es) {
            if (e.status() != EntryStatus.APPLIED) continue;
            if (!e.reversible() || e.previous() == null) {
                e.set(EntryStatus.NOT_REVERTIBLE, "sem valor anterior seguro");
                lines.add(e.operationId() + ": NÃO reversível (sem reversão garantida)");
                notRev++;
                continue;
            }
            boolean ok;
            try { ok = r.restore(e); } catch (RuntimeException ex) { ok = false; }
            Optional<String> now = ok ? r.readCurrent(e) : Optional.empty();
            if (ok && now.isPresent() && now.get().equals(e.previous())) {
                e.set(EntryStatus.RESTORED, ""); restored++;
                lines.add(e.operationId() + ": restaurado e verificado (" + e.previous() + ")");
            } else {
                e.set(EntryStatus.RESTORE_FAILED, "estado após restauração difere do anterior"); failed++;
                lines.add(e.operationId() + ": FALHA ao restaurar");
            }
        }
        RollbackReport.Status st;
        if (failed > 0 || notRev > 0) {
            if (restored == 0 && failed == 0) st = RollbackReport.Status.NOTHING_TO_ROLL_BACK;
            else { st = RollbackReport.Status.INCOMPLETE; t.status(TxStatus.ROLLBACK_INCOMPLETE); }
        }
        else if (restored == 0) st = RollbackReport.Status.NOTHING_TO_ROLL_BACK;
        else { st = RollbackReport.Status.ROLLED_BACK; t.status(TxStatus.ROLLED_BACK); }
        if (st == RollbackReport.Status.NOTHING_TO_ROLL_BACK) lines.add("nada a reverter na transação " + t.id());
        return new RollbackReport(t.id(), st, lines);
    }

    public synchronized List<Transaction> query(TxFilter f) {
        return txs.stream().filter(t ->
                (f.from() == null || !t.time().isBefore(f.from())) &&
                (f.to() == null || !t.time().isAfter(f.to())) &&
                (f.profileId() == null || f.profileId().equals(t.profileId())) &&
                (f.status() == null || f.status() == t.status()) &&
                (f.minRisk() == null || t.risk().atLeast(f.minRisk())) &&
                (f.adapter() == null || t.entries().stream().anyMatch(e -> e.adapter() == f.adapter())))
            .collect(Collectors.toList());
    }
}
