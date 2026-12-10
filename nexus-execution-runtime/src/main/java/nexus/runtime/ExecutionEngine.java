package nexus.runtime;

import nexus.audit.AuditLog;
import nexus.compiler.Catalog;
import nexus.model.*;
import nexus.tx.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;

/**
 * Executa planos já compilados. Defesas independentes do compilador (um Plan forjado não passa):
 * revalida cada passo contra o catálogo, exige confirmação, nunca usa adaptador real em simulação,
 * bloqueia nível 4, aplica timeout e cancelamento, registra transação e verifica o estado posterior.
 */
public final class ExecutionEngine {
    private final Catalog catalog;
    private final Map<AdapterKind, ExecutionAdapter> adapters = new EnumMap<>(AdapterKind.class);
    private final TransactionManager txm;
    private final AuditLog audit;
    private final ConfirmationProvider confirm;
    private final Duration stepTimeout;
    private final ExecutorService pool = Executors.newCachedThreadPool(r -> { Thread t = new Thread(r, "nexus-step"); t.setDaemon(true); return t; });

    public ExecutionEngine(Catalog catalog, Collection<ExecutionAdapter> adapters, TransactionManager txm, AuditLog audit,
                           ConfirmationProvider confirm, Duration stepTimeout) {
        this.catalog = catalog; this.txm = txm; this.audit = audit; this.confirm = confirm; this.stepTimeout = stepTimeout;
        for (ExecutionAdapter a : adapters) this.adapters.put(a.kind(), a);
        this.adapters.putIfAbsent(AdapterKind.SIMULATION, new SimulationAdapter());
    }

    public ExecutionReport run(Plan plan, CancelToken cancel) {
        audit.append("plan.received", plan.commandId() + " mode=" + plan.mode(), Map.of("risk", plan.maxRisk().name()));
        if (!plan.mode().executable())
            return done(ExecStatus.NOT_EXECUTABLE, List.of(), null, "Este plano é apenas informativo e não pode ser executado.");
        String problem = validate(plan);
        if (problem != null) return done(ExecStatus.REFUSED_BLOCKED, List.of(), null, "Plano recusado: " + problem);

        boolean mutates = plan.mode() == PlanMode.ROLLBACK
                || (plan.mode() == PlanMode.APPLY && plan.steps().stream().anyMatch(s -> !s.readOnly()));
        if (mutates && !confirm.confirm(plan))
            return done(ExecStatus.REFUSED_NO_CONFIRMATION, List.of(), null, "Sem confirmação explícita, nada foi alterado.");

        if (plan.mode() == PlanMode.ROLLBACK) return rollback(plan.steps().get(0).params().get("ref"));
        if (plan.mode() == PlanMode.SIMULATION || plan.mode() == PlanMode.QUERY) return readOnlyRun(plan, cancel);
        return apply(plan, cancel);
    }

    /** Revalida o plano contra o catálogo, sem confiar no compilador. Retorna o motivo da recusa ou null. */
    private String validate(Plan plan) {
        for (PlannedStep s : plan.steps()) {
            OperationSpec op = catalog.operation(s.operationId());
            if (op == null) return "operação desconhecida: " + s.operationId();
            if (op.risk() != s.risk() || op.readOnly() != s.readOnly() || op.reversible() != s.reversible() || op.adapter() != s.intendedAdapter())
                return "passo '" + s.operationId() + "' diverge do catálogo";
            if (op.risk() == Risk.L4_CRITICAL) return "operação de nível 4 bloqueada: " + s.operationId();
            if (plan.mode() == PlanMode.SIMULATION) {
                if (s.adapter() != AdapterKind.SIMULATION) return "plano de simulação referencia adaptador real em " + s.operationId();
            } else {
                if (s.adapter() != op.adapter()) return "adaptador inconsistente em " + s.operationId();
                if (s.availability() != Availability.AVAILABLE) return "operação indisponível (" + s.availability() + "): " + s.operationId();
                if (plan.mode() == PlanMode.QUERY && !op.readOnly()) return "consulta não pode alterar o aparelho: " + s.operationId();
            }
        }
        return null;
    }

    private ExecutionReport readOnlyRun(Plan plan, CancelToken cancel) {
        boolean sim = plan.mode() == PlanMode.SIMULATION;
        List<StepResult> out = new ArrayList<>();
        for (PlannedStep s : plan.steps()) {
            if (cancel.isCancelled()) return done(ExecStatus.CANCELLED, out, null, "Cancelado pelo usuário.");
            ExecutionAdapter a = adapters.get(s.adapter());
            if (a == null) { out.add(new StepResult(s.operationId(), StepStatus.ADAPTER_MISSING, "adaptador indisponível: " + s.adapter(), null, null));
                return done(ExecStatus.FAILED_PARTIAL, out, null, "Adaptador ausente: " + s.adapter()); }
            if (!a.supports(s.operationId())) { out.add(new StepResult(s.operationId(), StepStatus.NOT_SUPPORTED_BY_ADAPTER, "adaptador não declara esta operação", null, null));
                return done(ExecStatus.FAILED_PARTIAL, out, null, "Operação não suportada pelo adaptador."); }
            StepResult r = exec(a, s, sim ? StepStatus.SIMULATED : StepStatus.OK);
            out.add(r);
            if (r.status() != StepStatus.OK && r.status() != StepStatus.SIMULATED) return done(ExecStatus.FAILED_PARTIAL, out, null, "Falha em " + s.operationId() + ": " + r.detail());
        }
        return done(sim ? ExecStatus.SIMULATED : ExecStatus.EXECUTED, out, null,
                sim ? "Simulação concluída. Nenhuma alteração foi feita." : "Consulta concluída.");
    }

    private ExecutionReport apply(Plan plan, CancelToken cancel) {
        List<StepResult> out = new ArrayList<>();
        Transaction tx = null;
        for (PlannedStep s : plan.steps()) {
            if (cancel.isCancelled()) return abort(tx, out, ExecStatus.CANCELLED, "Cancelado pelo usuário.");
            ExecutionAdapter a = adapters.get(s.adapter());
            if (a == null) { out.add(new StepResult(s.operationId(), StepStatus.ADAPTER_MISSING, "adaptador indisponível: " + s.adapter(), null, null));
                return abort(tx, out, ExecStatus.FAILED_ROLLED_BACK, "Adaptador ausente: " + s.adapter()); }
            if (!a.supports(s.operationId())) { out.add(new StepResult(s.operationId(), StepStatus.NOT_SUPPORTED_BY_ADAPTER, "adaptador não declara esta operação", null, null));
                return abort(tx, out, ExecStatus.FAILED_ROLLED_BACK, "Operação não suportada pelo adaptador."); }
            if (s.readOnly()) {
                StepResult r = exec(a, s, StepStatus.OK);
                out.add(r);
                if (r.status() != StepStatus.OK) return abort(tx, out, ExecStatus.FAILED_ROLLED_BACK, "Falha em " + s.operationId() + ": " + r.detail());
                continue;
            }
            Optional<String> before = a.readCurrent(s.operationId(), s.params());
            if (s.reversible() && before.isEmpty()) {
                out.add(new StepResult(s.operationId(), StepStatus.NO_SAFE_ROLLBACK, "estado anterior ilegível; sem reversão segura, nada foi alterado neste passo", null, null));
                return abort(tx, out, ExecStatus.FAILED_ROLLED_BACK, "Recusado por não haver reversão segura em " + s.operationId());
            }
            if (tx == null) tx = txm.begin(plan.commandId(), plan.profileId(), plan.maxRisk());
            TxEntry e = txm.record(tx, s.operationId(), s.adapter(), s.params(), before.orElse(null), s.reversible());
            StepResult r = exec(a, s, StepStatus.OK);
            if (r.status() == StepStatus.OK) {
                boolean ok;
                try { ok = a.verify(s.operationId(), s.params()); } catch (RuntimeException ex) { ok = false; }
                Optional<String> after = a.readCurrent(s.operationId(), s.params());
                if (ok) {
                    txm.applied(e, after.orElse(null));
                    r = new StepResult(s.operationId(), StepStatus.OK, r.detail(), before.orElse(null), after.orElse(null));
                } else {
                    // a alteração pode ter ocorrido parcialmente: manter o passo como APPLIED permite revertê-lo
                    txm.applied(e, after.orElse(null));
                    r = new StepResult(s.operationId(), StepStatus.VERIFICATION_FAILED, "o estado lido depois não confere com o pretendido", before.orElse(null), after.orElse(null));
                }
            } else {
                txm.failed(e, r.detail());
            }
            out.add(r);
            if (r.status() != StepStatus.OK) return abort(tx, out, ExecStatus.FAILED_ROLLED_BACK, "Falha em " + s.operationId() + ": " + r.detail());
        }
        if (tx != null) txm.commit(tx);
        return done(ExecStatus.EXECUTED, out, tx == null ? null : tx.id(), "Execução concluída e verificada.");
    }

    /** Reverte o que já foi aplicado nesta execução e reporta honestamente o que ficou para trás. */
    private ExecutionReport abort(Transaction tx, List<StepResult> out, ExecStatus base, String msg) {
        if (tx == null) return done(base == ExecStatus.CANCELLED ? base : ExecStatus.FAILED_ROLLED_BACK, out, null, msg + " Nada havia sido alterado.");
        RollbackReport rr = txm.rollback(tx, restorer());
        List<StepResult> all = new ArrayList<>(out);
        for (String l : rr.lines()) all.add(new StepResult("rollback", StepStatus.ROLLED_BACK, l, null, null));
        boolean clean = rr.status() == RollbackReport.Status.ROLLED_BACK || rr.status() == RollbackReport.Status.NOTHING_TO_ROLL_BACK;
        ExecStatus st = base == ExecStatus.CANCELLED ? ExecStatus.CANCELLED : (clean ? ExecStatus.FAILED_ROLLED_BACK : ExecStatus.FAILED_PARTIAL);
        return done(st, all, tx.id(), msg + (clean ? " Alterações já feitas foram revertidas." : " ATENÇÃO: nem tudo pôde ser revertido; veja o histórico."));
    }

    private ExecutionReport rollback(String ref) {
        RollbackReport rr = txm.rollback(ref, restorer());
        List<StepResult> out = new ArrayList<>();
        for (String l : rr.lines()) out.add(new StepResult("tx.rollback", StepStatus.ROLLED_BACK, l, null, null));
        ExecStatus st;
        switch (rr.status()) {
            case ROLLED_BACK: st = ExecStatus.ROLLED_BACK; break;
            case INCOMPLETE: st = ExecStatus.ROLLBACK_INCOMPLETE; break;
            case NOT_FOUND: st = ExecStatus.NOT_FOUND; break;
            default: st = ExecStatus.NOTHING_TO_ROLL_BACK;
        }
        return done(st, out, rr.txId(), "Reversão: " + st);
    }

    private Restorer restorer() {
        return new Restorer() {
            @Override public boolean restore(TxEntry e) {
                ExecutionAdapter a = adapters.get(e.adapter());
                return a != null && a.restore(e.operationId(), e.params(), e.previous());
            }
            @Override public Optional<String> readCurrent(TxEntry e) {
                ExecutionAdapter a = adapters.get(e.adapter());
                return a == null ? Optional.empty() : a.readCurrent(e.operationId(), e.params());
            }
        };
    }

    private StepResult exec(ExecutionAdapter a, PlannedStep s, StepStatus okStatus) {
        Future<String> f = pool.submit(() -> a.execute(s.operationId(), s.params()));
        try {
            String detail = f.get(stepTimeout.toMillis(), TimeUnit.MILLISECONDS);
            return new StepResult(s.operationId(), okStatus, detail, null, null);
        } catch (TimeoutException te) {
            f.cancel(true);
            return new StepResult(s.operationId(), StepStatus.TIMEOUT, "excedeu " + stepTimeout.toMillis() + " ms", null, null);
        } catch (ExecutionException ee) {
            return new StepResult(s.operationId(), StepStatus.FAILED, String.valueOf(ee.getCause()), null, null);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            f.cancel(true);
            return new StepResult(s.operationId(), StepStatus.FAILED, "interrompido", null, null);
        }
    }

    private ExecutionReport done(ExecStatus st, List<StepResult> steps, String txId, String msg) {
        audit.append("execution.finished", st + ": " + msg, Map.of("tx", String.valueOf(txId)));
        return new ExecutionReport(st, steps, txId, msg);
    }
}
