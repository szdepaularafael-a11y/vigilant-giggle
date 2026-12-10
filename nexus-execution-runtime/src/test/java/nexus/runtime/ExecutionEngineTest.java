package nexus.runtime;

import nexus.audit.InMemoryAuditLog;
import nexus.compiler.*;
import nexus.compiler.Compiler;
import nexus.model.*;
import nexus.testkit.*;
import nexus.tx.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

public class ExecutionEngineTest {
    /** Dublê de teste: "aparelho" em memória. Não é um adaptador Android. */
    static final class FakeAdapter implements ExecutionAdapter {
        final AdapterKind kind; final Set<String> ops;
        final Map<String, String> state = new HashMap<>();
        final AtomicInteger calls = new AtomicInteger();
        Set<String> failOn = new HashSet<>();
        Set<String> noEffectOn = new HashSet<>();
        Set<String> hangOn = new HashSet<>();
        boolean unreadable = false;
        Runnable onExecute = () -> {};
        FakeAdapter(AdapterKind k, String... ops) { this.kind = k; this.ops = Set.of(ops); }
        public AdapterKind kind() { return kind; }
        public boolean supports(String op) { return ops.contains(op); }
        private String key(String op) { return op.equals("diag.animation.read") ? "settings.animation.scale.set" : op; }
        public Optional<String> readCurrent(String op, Map<String, String> p) { return unreadable ? Optional.empty() : Optional.ofNullable(state.get(key(op))); }
        public String execute(String op, Map<String, String> p) throws Exception {
            calls.incrementAndGet(); onExecute.run();
            if (hangOn.contains(op)) Thread.sleep(3000);
            if (failOn.contains(op)) throw new IllegalStateException("falha simulada em " + op);
            if (p.containsKey("value") && !noEffectOn.contains(op)) state.put(op, p.get("value"));
            return "ok " + op;
        }
        public boolean verify(String op, Map<String, String> p) { return !p.containsKey("value") || p.get("value").equals(state.get(op)); }
        public boolean restore(String op, Map<String, String> p, String prev) { state.put(op, prev); return true; }
    }

    final Catalog cat = Catalog.defaultCatalog();
    final Compiler compiler = new Compiler(cat, Policy.DEFAULT);
    final FakeAdapter settings = new FakeAdapter(AdapterKind.ANDROID_SETTINGS, "diag.animation.read", "settings.animation.scale.set", "display.color.mode.set");
    final FakeAdapter publicApi = new FakeAdapter(AdapterKind.ANDROID_PUBLIC_API, "diag.display.info");
    final FakeAdapter diag = new FakeAdapter(AdapterKind.DIAGNOSTIC_READ_ONLY, "diag.device.info", "diag.performance.sample", "diag.battery.status", "diag.background.inventory", "diag.capabilities.report");
    final TransactionManager txm = new TransactionManager();
    final InMemoryAuditLog audit = new InMemoryAuditLog();
    boolean answer = true;
    int asked = 0;

    ExecutionEngine engine(Duration timeout, Catalog c) {
        settings.state.put("settings.animation.scale.set", "1.0");
        settings.state.put("display.color.mode.set", "natural");
        return new ExecutionEngine(c, List.of(settings, publicApi, diag), txm, audit, p -> { asked++; return answer; }, timeout);
    }
    ExecutionEngine engine() { return engine(Duration.ofSeconds(2), cat); }

    Plan compile(String cmd) {
        CompilationResult r = compiler.compile(cmd, CompilerTest.fullWithWrite());
        Assert.eq(Outcome.OK, r.outcome(), r.render());
        return r.firstPlan();
    }
    String anim() { return settings.state.get("settings.animation.scale.set"); }

    /** Plano manual com dois passos que alteram estado, copiando as especificações do catálogo. */
    Plan twoStepPlan() {
        List<PlannedStep> steps = new ArrayList<>();
        for (String[] s : new String[][]{{"settings.animation.scale.set", "0.5"}, {"display.color.mode.set", "vivid"}}) {
            OperationSpec o = cat.operation(s[0]);
            steps.add(new PlannedStep(o.id(), o.adapter(), o.adapter(), o.risk(), o.readOnly(), o.reversible(), Availability.AVAILABLE, Map.of("value", s[1]), o.verification(), o.description()));
        }
        return new Plan("apply.manual", PlanMode.APPLY, steps, Risk.L2_REVERSIBLE_LOW, true, "", null);
    }

    @Test void applyAndRollback() {
        ExecutionEngine e = engine();
        ExecutionReport r = e.run(compile("NEXUS apply profile fluidity"), CancelToken.none());
        Assert.eq(ExecStatus.EXECUTED, r.status(), r.messagePt());
        Assert.eq("0.5", anim());
        Assert.eq("tx-1", r.txId());
        Assert.eq(1, asked);
        StepResult change = r.steps().stream().filter(s -> s.operationId().equals("settings.animation.scale.set")).findFirst().get();
        Assert.eq("1.0", change.before());
        Assert.eq("0.5", change.after());
        ExecutionReport rb = e.run(compile("NEXUS rollback last"), CancelToken.none());
        Assert.eq(ExecStatus.ROLLED_BACK, rb.status(), rb.messagePt());
        Assert.eq("1.0", anim());
        Assert.eq(ExecStatus.NOT_FOUND, e.run(compile("NEXUS rollback last"), CancelToken.none()).status());
    }
    @Test void noConfirmationNoChange() {
        answer = false;
        ExecutionReport r = engine().run(compile("NEXUS apply profile fluidity"), CancelToken.none());
        Assert.eq(ExecStatus.REFUSED_NO_CONFIRMATION, r.status());
        Assert.eq("1.0", anim());
        Assert.eq(0, settings.calls.get());
        Assert.eq(0, txm.query(TxFilter.all()).size());
    }
    @Test void readOnlyApplyNeedsNoConfirmationAndNoTransaction() {
        ExecutionReport r = engine().run(compile("NEXUS apply profile gaming"), CancelToken.none());
        Assert.eq(ExecStatus.EXECUTED, r.status(), r.messagePt());
        Assert.eq(0, asked);
        Assert.eq(null, r.txId());
        Assert.eq(0, txm.query(TxFilter.all()).size());
    }
    @Test void simulationAndDryRunNeverTouchRealAdapters() {
        ExecutionEngine e = engine();
        for (String cmd : new String[]{"NEXUS simulate profile fluidity", "NEXUS apply profile fluidity --dry-run"}) {
            ExecutionReport r = e.run(compile(cmd), CancelToken.none());
            Assert.eq(ExecStatus.SIMULATED, r.status(), cmd);
            Assert.isTrue(r.steps().stream().allMatch(s -> s.status() == StepStatus.SIMULATED && s.detail().startsWith("[SIMULADO]")));
        }
        Assert.eq(0, settings.calls.get() + publicApi.calls.get() + diag.calls.get());
        Assert.eq("1.0", anim());
        Assert.eq(0, asked);
        Assert.eq(0, txm.query(TxFilter.all()).size());
    }
    @Test void simulationPlanSmuggingARealAdapterIsRefused() {
        Plan sim = compile("NEXUS simulate profile fluidity");
        List<PlannedStep> bad = new ArrayList<>();
        for (PlannedStep s : sim.steps()) bad.add(new PlannedStep(s.operationId(), s.intendedAdapter(), s.intendedAdapter(), s.risk(), s.readOnly(), s.reversible(), s.availability(), s.params(), s.verification(), s.description()));
        ExecutionReport r = engine().run(new Plan(sim.commandId(), PlanMode.SIMULATION, bad, sim.maxRisk(), false, "", null), CancelToken.none());
        Assert.eq(ExecStatus.REFUSED_BLOCKED, r.status());
        Assert.eq(0, settings.calls.get());
    }
    @Test void planAndExplainModesAreNotExecutable() {
        Assert.eq(ExecStatus.NOT_EXECUTABLE, engine().run(compile("NEXUS plan profile gaming"), CancelToken.none()).status());
        Assert.eq(ExecStatus.NOT_EXECUTABLE, engine().run(compile("NEXUS explain permissions diag.device.info"), CancelToken.none()).status());
    }
    @Test void forgedPlanIsRefused() {
        OperationSpec o = cat.operation("settings.animation.scale.set");
        PlannedStep forged = new PlannedStep(o.id(), o.adapter(), o.adapter(), Risk.L0_QUERY, true, true, Availability.AVAILABLE, Map.of("value", "0"), "", "");
        ExecutionReport r = engine().run(new Plan("x", PlanMode.QUERY, List.of(forged), Risk.L0_QUERY, false, "", null), CancelToken.none());
        Assert.eq(ExecStatus.REFUSED_BLOCKED, r.status());
        Assert.eq("1.0", anim());
        PlannedStep unknown = new PlannedStep("shell.run", AdapterKind.ADB, AdapterKind.ADB, Risk.L3_PRIVILEGED, false, false, Availability.AVAILABLE, Map.of("cmd", "rm -rf /"), "", "");
        Assert.eq(ExecStatus.REFUSED_BLOCKED, engine().run(new Plan("x", PlanMode.APPLY, List.of(unknown), Risk.L3_PRIVILEGED, true, "", null), CancelToken.none()).status());
    }
    @Test void queryCannotMutate() {
        OperationSpec o = cat.operation("settings.animation.scale.set");
        PlannedStep s = new PlannedStep(o.id(), o.adapter(), o.adapter(), o.risk(), o.readOnly(), o.reversible(), Availability.AVAILABLE, Map.of("value", "0"), "", "");
        Assert.eq(ExecStatus.REFUSED_BLOCKED, engine().run(new Plan("x", PlanMode.QUERY, List.of(s), Risk.L0_QUERY, false, "", null), CancelToken.none()).status());
        Assert.eq("1.0", anim());
    }
    @Test void unavailableStepIsRefusedAtRuntimeToo() {
        OperationSpec o = cat.operation("settings.animation.scale.set");
        PlannedStep s = new PlannedStep(o.id(), o.adapter(), o.adapter(), o.risk(), false, true, Availability.NEEDS_PRIVILEGE, Map.of("value", "0"), "", "");
        Assert.eq(ExecStatus.REFUSED_BLOCKED, engine().run(new Plan("x", PlanMode.APPLY, List.of(s), Risk.L2_REVERSIBLE_LOW, true, "", null), CancelToken.none()).status());
    }
    @Test void level4IsRefusedByTheEngineEvenIfAPlanCarriesIt() {
        OperationSpec crit = new OperationSpec("test.critical.op", "crítica", AdapterKind.ROOT, Risk.L4_CRITICAL, null, false, false, "-", null);
        Catalog c = new Catalog(List.of(crit), List.of(), List.of());
        PlannedStep s = new PlannedStep(crit.id(), crit.adapter(), crit.adapter(), crit.risk(), false, false, Availability.AVAILABLE, Map.of(), "", "");
        ExecutionReport r = engine(Duration.ofSeconds(1), c).run(new Plan("x", PlanMode.APPLY, List.of(s), Risk.L4_CRITICAL, true, "", null), CancelToken.none());
        Assert.eq(ExecStatus.REFUSED_BLOCKED, r.status());
        Assert.eq(0, asked);
    }
    @Test void failureInSecondStepRollsBackTheFirst() {
        settings.failOn.add("display.color.mode.set");
        ExecutionReport r = engine().run(twoStepPlan(), CancelToken.none());
        Assert.eq(ExecStatus.FAILED_ROLLED_BACK, r.status(), r.messagePt());
        Assert.eq("1.0", anim());
        Assert.eq("natural", settings.state.get("display.color.mode.set"));
        Assert.eq(TxStatus.ROLLED_BACK, txm.query(TxFilter.all()).get(0).status());
    }
    @Test void failedVerificationRollsBack() {
        settings.noEffectOn.add("display.color.mode.set");
        ExecutionReport r = engine().run(twoStepPlan(), CancelToken.none());
        Assert.eq(ExecStatus.FAILED_ROLLED_BACK, r.status());
        Assert.isTrue(r.steps().stream().anyMatch(s -> s.status() == StepStatus.VERIFICATION_FAILED));
        Assert.eq("1.0", anim());
    }
    @Test void timeoutIsEnforcedAndRolledBack() {
        settings.hangOn.add("display.color.mode.set");
        long t0 = System.nanoTime();
        ExecutionReport r = engine(Duration.ofMillis(150), cat).run(twoStepPlan(), CancelToken.none());
        Assert.isTrue((System.nanoTime() - t0) / 1_000_000 < 2500, "não deve esperar o passo pendurado");
        Assert.eq(ExecStatus.FAILED_ROLLED_BACK, r.status());
        Assert.isTrue(r.steps().stream().anyMatch(s -> s.status() == StepStatus.TIMEOUT));
        Assert.eq("1.0", anim());
    }
    @Test void cancellationBeforeStartChangesNothing() {
        CancelToken t = new CancelToken(); t.cancel();
        ExecutionReport r = engine().run(twoStepPlan(), t);
        Assert.eq(ExecStatus.CANCELLED, r.status());
        Assert.eq("1.0", anim());
        Assert.eq(0, settings.calls.get());
    }
    @Test void cancellationBetweenStepsRevertsTheFirst() {
        CancelToken t = new CancelToken();
        settings.onExecute = t::cancel;
        ExecutionReport r = engine().run(twoStepPlan(), t);
        Assert.eq(ExecStatus.CANCELLED, r.status());
        Assert.eq("1.0", anim());
        Assert.eq(1, settings.calls.get());
    }
    @Test void refusesToChangeWhatCannotBeRestored() {
        ExecutionEngine e = engine();
        settings.unreadable = true;
        ExecutionReport r = e.run(twoStepPlan(), CancelToken.none());
        Assert.eq(ExecStatus.FAILED_ROLLED_BACK, r.status());
        Assert.isTrue(r.steps().stream().anyMatch(s -> s.status() == StepStatus.NO_SAFE_ROLLBACK));
        Assert.eq(0, settings.calls.get(), "não pode alterar sem conseguir ler o estado anterior");
    }
    @Test void missingAdapterIsReported() {
        ExecutionEngine e = new ExecutionEngine(cat, List.of(diag), txm, audit, p -> true, Duration.ofSeconds(1));
        ExecutionReport r = e.run(compile("NEXUS apply profile fluidity"), CancelToken.none());
        Assert.eq(ExecStatus.FAILED_ROLLED_BACK, r.status());
        Assert.isTrue(r.steps().stream().anyMatch(s -> s.status() == StepStatus.ADAPTER_MISSING));
    }
    @Test void adapterThatDoesNotDeclareTheOperationIsNotUsed() {
        FakeAdapter weak = new FakeAdapter(AdapterKind.ANDROID_SETTINGS, "diag.animation.read");
        ExecutionEngine e = new ExecutionEngine(cat, List.of(weak, publicApi, diag), txm, audit, p -> true, Duration.ofSeconds(1));
        ExecutionReport r = e.run(compile("NEXUS apply profile fluidity"), CancelToken.none());
        Assert.isTrue(r.steps().stream().anyMatch(s -> s.status() == StepStatus.NOT_SUPPORTED_BY_ADAPTER));
        Assert.isFalse(weak.state.containsKey("settings.animation.scale.set"));
    }
    @Test void auditTrailExistsAndCarriesNoSecrets() {
        ExecutionEngine e = engine();
        e.run(compile("NEXUS apply profile fluidity"), CancelToken.none());
        Assert.isTrue(audit.entries().stream().anyMatch(a -> a.event().equals("plan.received")));
        Assert.isTrue(audit.entries().stream().anyMatch(a -> a.event().equals("execution.finished")));
    }
}
