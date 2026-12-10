package nexus.tx;

import nexus.model.*;
import nexus.testkit.*;
import java.time.*;
import java.util.*;

public class TransactionManagerTest {
    /** Restorer de teste que usa um mapa como "aparelho". */
    static final class MapRestorer implements Restorer {
        final Map<String, String> state = new HashMap<>();
        boolean failRestore = false;
        public boolean restore(TxEntry e) { if (failRestore) return false; state.put(e.operationId(), e.previous()); return true; }
        public Optional<String> readCurrent(TxEntry e) { return Optional.ofNullable(state.get(e.operationId())); }
    }

    @Test void rollbackRestoresInReverseOrderAndVerifies() {
        TransactionManager m = new TransactionManager();
        MapRestorer r = new MapRestorer();
        Transaction t = m.begin("apply.profile", "fluidity", Risk.L2_REVERSIBLE_LOW);
        TxEntry a = m.record(t, "op.a", AdapterKind.ANDROID_SETTINGS, Map.of(), "1.0", true);
        m.applied(a, "0.5"); r.state.put("op.a", "0.5");
        TxEntry b = m.record(t, "op.b", AdapterKind.ANDROID_SETTINGS, Map.of(), "x", true);
        m.applied(b, "y"); r.state.put("op.b", "y");
        m.commit(t);
        Assert.eq(TxStatus.APPLIED, t.status());
        RollbackReport rep = m.rollback("last", r);
        Assert.eq(RollbackReport.Status.ROLLED_BACK, rep.status());
        Assert.eq("1.0", r.state.get("op.a"));
        Assert.eq("x", r.state.get("op.b"));
        Assert.eq(TxStatus.ROLLED_BACK, t.status());
        Assert.eq(EntryStatus.RESTORED, a.status());
        Assert.isTrue(rep.lines().get(0).contains("op.b"), "ordem inversa");
    }
    @Test void irreversibleEntriesAreNeverPromised() {
        TransactionManager m = new TransactionManager();
        MapRestorer r = new MapRestorer();
        Transaction t = m.begin("c", null, Risk.L3_PRIVILEGED);
        TxEntry a = m.record(t, "op.a", AdapterKind.SHIZUKU, Map.of(), null, false);
        m.applied(a, "z"); m.commit(t);
        RollbackReport rep = m.rollback(t.id(), r);
        Assert.eq(RollbackReport.Status.NOTHING_TO_ROLL_BACK, rep.status());
        Assert.eq(EntryStatus.NOT_REVERTIBLE, a.status());
        Assert.eq(TxStatus.APPLIED, t.status());
    }
    @Test void failedRestoreIsReportedAsIncomplete() {
        TransactionManager m = new TransactionManager();
        MapRestorer r = new MapRestorer(); r.failRestore = true;
        Transaction t = m.begin("c", null, Risk.L2_REVERSIBLE_LOW);
        TxEntry a = m.record(t, "op.a", AdapterKind.ANDROID_SETTINGS, Map.of(), "1", true);
        m.applied(a, "2"); m.commit(t);
        RollbackReport rep = m.rollback(t, r);
        Assert.eq(RollbackReport.Status.INCOMPLETE, rep.status());
        Assert.eq(EntryStatus.RESTORE_FAILED, a.status());
        Assert.eq(TxStatus.ROLLBACK_INCOMPLETE, t.status());
    }
    @Test void restoreThatDoesNotVerifyIsNotTrusted() {
        TransactionManager m = new TransactionManager();
        Restorer liar = new Restorer() {
            public boolean restore(TxEntry e) { return true; }
            public Optional<String> readCurrent(TxEntry e) { return Optional.of("outro"); }
        };
        Transaction t = m.begin("c", null, Risk.L2_REVERSIBLE_LOW);
        TxEntry a = m.record(t, "op.a", AdapterKind.ANDROID_SETTINGS, Map.of(), "1", true);
        m.applied(a, "2"); m.commit(t);
        Assert.eq(RollbackReport.Status.INCOMPLETE, m.rollback(t, liar).status());
    }
    @Test void rollbackLastSkipsAlreadyRolledBack() {
        TransactionManager m = new TransactionManager();
        MapRestorer r = new MapRestorer();
        Transaction t1 = m.begin("c1", null, Risk.L2_REVERSIBLE_LOW);
        m.applied(m.record(t1, "op.a", AdapterKind.ANDROID_SETTINGS, Map.of(), "1", true), "2"); m.commit(t1);
        Transaction t2 = m.begin("c2", null, Risk.L2_REVERSIBLE_LOW);
        m.applied(m.record(t2, "op.b", AdapterKind.ANDROID_SETTINGS, Map.of(), "1", true), "2"); m.commit(t2);
        r.state.put("op.a", "2"); r.state.put("op.b", "2");
        Assert.eq("tx-2", m.rollback("last", r).txId());
        Assert.eq("tx-1", m.rollback("last", r).txId());
        Assert.eq(RollbackReport.Status.NOT_FOUND, m.rollback("last", r).status());
        Assert.eq(RollbackReport.Status.NOT_FOUND, m.rollback("tx-99", r).status());
    }
    @Test void historyFilters() {
        Instant t0 = Instant.parse("2026-01-01T00:00:00Z");
        Clock[] now = { Clock.fixed(t0, ZoneOffset.UTC) };
        TransactionManager m = new TransactionManager(new Clock() {
            public ZoneId getZone() { return ZoneOffset.UTC; }
            public Clock withZone(ZoneId z) { return this; }
            public Instant instant() { return now[0].instant(); }
        });
        Transaction a = m.begin("c1", "gaming", Risk.L0_QUERY);
        m.record(a, "diag", AdapterKind.DIAGNOSTIC_READ_ONLY, Map.of(), null, false); m.commit(a);
        now[0] = Clock.fixed(t0.plusSeconds(3600), ZoneOffset.UTC);
        Transaction b = m.begin("c2", "fluidity", Risk.L3_PRIVILEGED);
        m.record(b, "bg", AdapterKind.SHIZUKU, Map.of(), "1", true);
        Assert.eq(2, m.query(TxFilter.all()).size());
        Assert.eq(1, m.query(new TxFilter(t0.plusSeconds(60), null, null, null, null, null)).size());
        Assert.eq(1, m.query(new TxFilter(null, t0.plusSeconds(60), null, null, null, null)).size());
        Assert.eq(1, m.query(new TxFilter(null, null, "gaming", null, null, null)).size());
        Assert.eq(1, m.query(new TxFilter(null, null, null, TxStatus.APPLIED, null, null)).size());
        Assert.eq(1, m.query(new TxFilter(null, null, null, null, AdapterKind.SHIZUKU, null)).size());
        Assert.eq(1, m.query(new TxFilter(null, null, null, null, null, Risk.L2_REVERSIBLE_LOW)).size());
    }
}
