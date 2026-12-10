package nexus.compiler;

import nexus.model.*;
import nexus.parser.ParseResult;
import nexus.parser.Parser;
import java.util.*;
import java.util.regex.Pattern;

/**
 * Compilador NCL: texto → AST → validação de tipos → resolução de capacidades → análise de risco → Plan.
 * Nunca executa nada. O resultado distingue: erro de sintaxe, comando desconhecido, argumento inválido,
 * recurso não suportado, permissão ausente e operação bloqueada.
 */
public final class Compiler {
    private static final Pattern TX_REF = Pattern.compile("(?i)last|tx-\\d+");
    private final Catalog catalog;
    private final Policy policy;

    public Compiler(Catalog catalog, Policy policy) { this.catalog = catalog; this.policy = policy; }
    public Compiler() { this(Catalog.defaultCatalog(), Policy.DEFAULT); }
    public Catalog catalog() { return catalog; }

    public CompilationResult compile(String source, CapabilitySnapshot snap) { return compile(source, snap, 0); }

    private CompilationResult compile(String source, CapabilitySnapshot snap, int depth) {
        ParseResult pr = Parser.parse(source);
        List<Diagnostic> all = new ArrayList<>(pr.diagnostics());
        List<CommandResult> results = new ArrayList<>();
        for (Ast.CommandNode n : pr.program().commands()) {
            CommandResult r = compileNode(n, snap, depth);
            results.add(r);
            all.addAll(r.diagnostics());
        }
        return new CompilationResult(CompilationResult.worst(all), List.copyOf(all), List.copyOf(results));
    }

    // ------------------------------------------------------------------ resolução e validação

    private CommandResult compileNode(Ast.CommandNode n, CapabilitySnapshot snap, int depth) {
        List<Diagnostic> d = new ArrayList<>();
        CommandSpec spec = resolve(n, d);
        if (spec == null) return fail(n, d);

        List<String> vals = new ArrayList<>();
        List<Span> spans = new ArrayList<>();
        if (spec.targetLiteral() == null && n.target() != null) { vals.add(n.target()); spans.add(n.span()); }
        for (Ast.Arg a : n.args()) { vals.add(a.value()); spans.add(a.span()); }

        List<String> bound = bind(spec, n, vals, spans, d);
        validateFlags(spec, n, d);
        if (d.stream().anyMatch(Diagnostic::isError)) return fail(n, d);

        Plan plan = lower(spec, n, bound, snap, d, depth);
        if (plan != null && plan.mode() != PlanMode.EXPLAIN) checkPolicy(plan, n, d);
        if (d.stream().anyMatch(Diagnostic::isError)) return fail(n, d);
        return new CommandResult(n, Outcome.OK, List.copyOf(d), plan);
    }

    private CommandResult fail(Ast.CommandNode n, List<Diagnostic> d) {
        return new CommandResult(n, CompilationResult.worst(d), List.copyOf(d), null);
    }

    private CommandSpec resolve(Ast.CommandNode n, List<Diagnostic> d) {
        List<CommandSpec> cands = catalog.byAction(n.action());
        if (cands.isEmpty()) {
            // "profile gaming" sem verbo: sugerir os verbos que aceitam esse alvo
            List<String> verbs = new ArrayList<>();
            for (CommandSpec c : catalog.commands()) if (n.action().equalsIgnoreCase(c.targetLiteral())) verbs.add(c.action());
            String sug;
            if (!verbs.isEmpty()) {
                String rest = n.target() == null ? "<valor>" : n.target();
                StringBuilder sb = new StringBuilder("Você quis dizer: ");
                for (int i = 0; i < verbs.size(); i++) sb.append(i > 0 ? " ou " : "").append("NEXUS ").append(verbs.get(i)).append(' ').append(n.action()).append(' ').append(rest);
                sug = sb.toString();
            } else {
                Optional<String> c = Suggest.closest(n.action(), catalog.actions());
                sug = c.map(s -> "Você quis dizer '" + s + "'?").orElse("Ações disponíveis: " + String.join(", ", catalog.actions()) + ".");
            }
            d.add(Diagnostic.error(DiagnosticCode.UNKNOWN_COMMAND, "comando desconhecido: '" + n.action() + "'", sug, n.span()));
            return null;
        }
        for (CommandSpec c : cands)
            if (c.targetLiteral() != null && c.targetLiteral().equalsIgnoreCase(n.target())) return c;
        for (CommandSpec c : cands) if (c.targetLiteral() == null) return c;
        List<String> targets = new ArrayList<>();
        for (CommandSpec c : cands) targets.add(c.targetLiteral());
        String sug = n.target() == null ? null : Suggest.closest(n.target(), targets).map(s -> "Você quis dizer '" + n.action() + " " + s + "'?").orElse(null);
        if (sug == null) sug = "Alvos válidos para '" + n.action() + "': " + String.join(", ", targets) + ".";
        d.add(Diagnostic.error(DiagnosticCode.UNKNOWN_COMMAND,
                n.target() == null ? "faltou o alvo de '" + n.action() + "'" : "alvo desconhecido para '" + n.action() + "': '" + n.target() + "'",
                sug, n.span()));
        return null;
    }

    private List<String> bind(CommandSpec spec, Ast.CommandNode n, List<String> vals, List<Span> spans, List<Diagnostic> d) {
        List<ParamSpec> ps = spec.params();
        if (vals.size() > ps.size()) {
            d.add(Diagnostic.error(DiagnosticCode.TOO_MANY_ARGUMENTS,
                    "argumentos demais para '" + spec.id() + "' (esperado " + ps.size() + ", recebido " + vals.size() + ")",
                    "Remova '" + vals.get(ps.size()) + "'.", spans.get(ps.size())));
        }
        List<String> bound = new ArrayList<>();
        for (int i = 0; i < ps.size(); i++) {
            ParamSpec p = ps.get(i);
            if (i >= vals.size()) {
                if (p.required()) d.add(Diagnostic.error(DiagnosticCode.MISSING_ARGUMENT,
                        "faltou o argumento '" + p.name() + "'", usage(spec, p), n.span()));
                continue;
            }
            String v = vals.get(i);
            Span sp = spans.get(i);
            switch (p.type()) {
                case ENUM: {
                    String lv = v.toLowerCase(Locale.ROOT);
                    if (p.enumValues().contains(lv)) bound.add(lv);
                    else {
                        String hint = Suggest.closest(lv, p.enumValues()).map(s -> "Você quis dizer '" + s + "'? ").orElse("");
                        d.add(Diagnostic.error(DiagnosticCode.INVALID_ARGUMENT, "valor inválido para '" + p.name() + "': '" + v + "'",
                                hint + "Valores aceitos: " + String.join(", ", p.enumValues()) + ".", sp));
                    }
                    break;
                }
                case OPERATION_ID: {
                    if (catalog.operation(v) != null) bound.add(v);
                    else {
                        String hint = Suggest.closest(v, catalog.operations().stream().map(OperationSpec::id).collect(java.util.stream.Collectors.toList())).map(s -> "Você quis dizer '" + s + "'? ").orElse("");
                        d.add(Diagnostic.error(DiagnosticCode.INVALID_ARGUMENT, "operação inexistente: '" + v + "'", hint + "Operações do catálogo: "
                                + String.join(", ", catalog.operations().stream().map(OperationSpec::id).collect(java.util.stream.Collectors.toList())) + ".", sp));
                    }
                    break;
                }
                case TX_REF:
                    if (TX_REF.matcher(v).matches()) bound.add(v.toLowerCase(Locale.ROOT));
                    else d.add(Diagnostic.error(DiagnosticCode.INVALID_ARGUMENT, "referência de transação inválida: '" + v + "'",
                            "Use 'last' ou um id como tx-1.", sp));
                    break;
                case FREE_TEXT:
                    if (v.isBlank() || v.length() > 500) d.add(Diagnostic.error(DiagnosticCode.INVALID_ARGUMENT,
                            "texto vazio ou maior que 500 caracteres", "Informe o texto entre aspas.", sp));
                    else bound.add(v);
                    break;
            }
        }
        return bound;
    }

    private String usage(CommandSpec s, ParamSpec p) {
        StringBuilder sb = new StringBuilder("Uso: NEXUS ").append(s.action());
        if (s.targetLiteral() != null) sb.append(' ').append(s.targetLiteral());
        for (ParamSpec q : s.params()) sb.append(" <").append(q.name()).append('>');
        if (p.type() == ParamType.ENUM) sb.append(". Valores: ").append(String.join(", ", p.enumValues()));
        return sb.toString();
    }

    private void validateFlags(CommandSpec spec, Ast.CommandNode n, List<Diagnostic> d) {
        for (Map.Entry<String, String> f : n.flags().entrySet()) {
            if (!spec.flags().contains(f.getKey())) {
                String hint = spec.flags().isEmpty() ? "Este comando não aceita flags."
                        : "Flags aceitas: " + String.join(", ", spec.flags().stream().map(x -> "--" + x).collect(java.util.stream.Collectors.toList())) + ".";
                d.add(Diagnostic.error(DiagnosticCode.UNKNOWN_FLAG, "flag desconhecida: --" + f.getKey(), hint, n.span()));
            } else if (f.getValue() != null && !f.getValue().equals("true") && !f.getValue().equals("false")) {
                d.add(Diagnostic.error(DiagnosticCode.INVALID_ARGUMENT, "--" + f.getKey() + " aceita apenas true/false", null, n.span()));
            }
        }
    }

    // ------------------------------------------------------------------ geração de plano

    private Plan lower(CommandSpec spec, Ast.CommandNode n, List<String> b, CapabilitySnapshot snap, List<Diagnostic> d, int depth) {
        switch (spec.kind()) {
            case INSPECT: {
                List<PlannedStep> steps = steps(spec.operations(), Map.of(), false, PlanMode.QUERY, snap, d, n.span());
                return finish(spec, PlanMode.QUERY, steps, null, snap, d);
            }
            case PLAN_PROFILE: return profilePlan(spec, PlanMode.PLAN, b.get(0), n, snap, d);
            case SIMULATE_PROFILE: return profilePlan(spec, PlanMode.SIMULATION, b.get(0), n, snap, d);
            case APPLY_PROFILE: {
                boolean dry = n.flags().containsKey("dry-run") && !"false".equals(n.flags().get("dry-run"));
                if (dry) d.add(Diagnostic.info(DiagnosticCode.DRY_RUN_NOTICE, "--dry-run: o plano será SIMULADO; nada será alterado.", n.span()));
                return profilePlan(spec, dry ? PlanMode.SIMULATION : PlanMode.APPLY, b.get(0), n, snap, d);
            }
            case PLAN_DISPLAY: {
                List<PlannedStep> steps = steps(spec.operations(), Map.of("value", b.get(0)), false, PlanMode.PLAN, snap, d, n.span());
                d.add(Diagnostic.info(DiagnosticCode.PLAN_ONLY_NOTICE, "plano apenas informativo; nada será executado por este comando.", n.span()));
                return finish(spec, PlanMode.PLAN, steps, null, snap, d);
            }
            case ROLLBACK: {
                PlannedStep s = new PlannedStep("tx.rollback", AdapterKind.TRANSACTION_MANAGER, AdapterKind.TRANSACTION_MANAGER,
                        Risk.L2_REVERSIBLE_LOW, false, false, Availability.AVAILABLE, Map.of("ref", b.get(0)),
                        catalog.operation("tx.rollback").verification(), catalog.operation("tx.rollback").description());
                return finish(spec, PlanMode.ROLLBACK, List.of(s), null, snap, d);
            }
            case EXPLAIN_PERMISSIONS: {
                OperationSpec op = catalog.operation(b.get(0));
                return new Plan(spec.id(), PlanMode.EXPLAIN, List.of(), Risk.L0_QUERY, false,
                        Explainer.permissions(op, snap, catalog), null);
            }
            case DIAGNOSE: {
                if (depth >= 1) {
                    d.add(Diagnostic.error(DiagnosticCode.INVALID_ARGUMENT, "diagnose aninhado não é permitido", null, n.span()));
                    return null;
                }
                String inner = b.get(0).trim();
                if (!inner.regionMatches(true, 0, "nexus", 0, 5)) inner = "NEXUS " + inner;
                CompilationResult cr = compile(inner, snap, depth + 1);
                for (Diagnostic x : cr.diagnostics())
                    d.add(Diagnostic.info(DiagnosticCode.DIAGNOSED, "[" + x.code().code() + "] " + x.message()
                            + (x.suggestion() == null ? "" : " — " + x.suggestion()), n.span()));
                return new Plan(spec.id(), PlanMode.EXPLAIN, List.of(), Risk.L0_QUERY, false,
                        Explainer.diagnosis(inner, cr), null);
            }
            default: throw new IllegalStateException(spec.kind().name());
        }
    }

    private Plan profilePlan(CommandSpec spec, PlanMode mode, String profileId, Ast.CommandNode n, CapabilitySnapshot snap, List<Diagnostic> d) {
        Profile p = catalog.profile(profileId);
        List<PlannedStep> steps = new ArrayList<>();
        for (Profile.Step ps : p.steps()) {
            steps.addAll(steps(List.of(ps.operationId()), ps.params(), mode == PlanMode.SIMULATION, mode, snap, d, n.span()));
        }
        if (mode == PlanMode.SIMULATION)
            d.add(Diagnostic.info(DiagnosticCode.SIMULATION_NOTICE, "SIMULAÇÃO: o adaptador de simulação não altera o aparelho.", n.span()));
        if (mode == PlanMode.PLAN)
            d.add(Diagnostic.info(DiagnosticCode.PLAN_ONLY_NOTICE, "plano apenas informativo; nada será executado por este comando.", n.span()));
        return finish(spec, mode, steps, p, snap, d);
    }

    private Plan finish(CommandSpec spec, PlanMode mode, List<PlannedStep> steps, Profile p, CapabilitySnapshot snap, List<Diagnostic> d) {
        Risk max = Risk.L0_QUERY;
        boolean mutates = false;
        for (PlannedStep s : steps) {
            max = Risk.max(max, s.risk());
            mutates |= !s.readOnly();
        }
        if (mode == PlanMode.SIMULATION) max = Risk.L1_SIMULATION;
        boolean confirm = (mode == PlanMode.APPLY && mutates) || mode == PlanMode.ROLLBACK;
        Plan plan = new Plan(spec.id(), mode, steps, max, confirm, "", p == null ? null : p.id());
        return new Plan(plan.commandId(), plan.mode(), plan.steps(), plan.maxRisk(), plan.requiresConfirmation(),
                Explainer.plan(plan, p), plan.profileId());
    }

    /** Cria os passos e avalia capacidades. PLAN/SIMULATION: avisos. QUERY/APPLY/ROLLBACK: erros. */
    private List<PlannedStep> steps(List<String> opIds, Map<String, String> params, boolean simulate, PlanMode mode,
                                    CapabilitySnapshot snap, List<Diagnostic> d, Span span) {
        boolean soft = mode == PlanMode.PLAN || mode == PlanMode.SIMULATION;
        List<PlannedStep> out = new ArrayList<>();
        for (String id : opIds) {
            OperationSpec op = catalog.operation(id);
            Availability av = Availability.AVAILABLE;
            if (op.requiredCapability() != null) {
                Capability cap = snap.get(op.requiredCapability());
                av = availability(op, cap, snap);
                if (av != Availability.AVAILABLE) d.add(capabilityDiagnostic(op, cap, av, soft, snap, span));
            }
            out.add(new PlannedStep(op.id(), simulate ? AdapterKind.SIMULATION : op.adapter(), op.adapter(), op.risk(),
                    op.readOnly(), op.reversible(), av, params, op.verification(), op.description()));
        }
        return out;
    }

    static Availability availability(OperationSpec op, Capability cap, CapabilitySnapshot snap) {
        CapabilityStatus s = cap.status();
        switch (s) {
            case SUPPORTED: return Availability.AVAILABLE;
            case READ_ONLY: return op.readOnly() ? Availability.AVAILABLE : Availability.UNSUPPORTED;
            case UNSUPPORTED: return Availability.UNSUPPORTED;
            case UNKNOWN: return Availability.UNVERIFIED;
            default: return snap.isSatisfied(cap) ? Availability.AVAILABLE : Availability.NEEDS_PRIVILEGE;
        }
    }

    private Diagnostic capabilityDiagnostic(OperationSpec op, Capability cap, Availability av, boolean soft,
                                            CapabilitySnapshot snap, Span span) {
        Severity sev = soft ? Severity.WARNING : Severity.ERROR;
        String alt = alternatives(snap);
        switch (av) {
            case NEEDS_PRIVILEGE:
                return new Diagnostic(DiagnosticCode.PERMISSION_MISSING, sev,
                        "a operação '" + op.id() + "' exige " + describe(cap.status(), cap) + ", que não está concedido",
                        enableHint(cap), span);
            case UNSUPPORTED:
                return new Diagnostic(DiagnosticCode.CAPABILITY_UNSUPPORTED, sev,
                        "a operação '" + op.id() + "' exige a capacidade '" + cap.id() + "', "
                                + (cap.status() == CapabilityStatus.READ_ONLY ? "que é somente leitura neste aparelho" : "não suportada neste aparelho"),
                        alt, span);
            default:
                return new Diagnostic(DiagnosticCode.CAPABILITY_UNVERIFIED, sev,
                        "a capacidade '" + cap.id() + "' (operação '" + op.id() + "') não foi validada neste aparelho; o Nexus não presume suporte",
                        "Execute a descoberta de capacidades e use 'NEXUS inspect capabilities'. " + alt, span);
        }
    }

    private static String describe(CapabilityStatus s, Capability c) {
        switch (s) {
            case SUPPORTED_WITH_PERMISSION: return "a permissão" + (c.requiredPermission() == null ? "" : " " + c.requiredPermission());
            case SUPPORTED_WITH_ADB: return "autorização via ADB";
            case SUPPORTED_WITH_SHIZUKU: return "autorização do Shizuku";
            case SUPPORTED_WITH_ROOT: return "acesso root";
            default: return s.name();
        }
    }

    private static String enableHint(Capability c) {
        switch (c.status()) {
            case SUPPORTED_WITH_PERMISSION:
                return "Conceda " + (c.requiredPermission() == null ? "a permissão necessária" : c.requiredPermission())
                        + " ao Nexus pelos meios oficiais do Android (configurações do sistema ou, quando a permissão for de desenvolvedor, pelo ADB que você mesmo autorizou).";
            case SUPPORTED_WITH_ADB:
                return "Ative a depuração USB/sem fio, autorize este computador/aparelho e inicie o serviço do Nexus via ADB.";
            case SUPPORTED_WITH_SHIZUKU:
                return "Inicie o Shizuku e conceda autorização ao Nexus na tela do Shizuku.";
            case SUPPORTED_WITH_ROOT:
                return "Requer root já presente no aparelho e autorizado por você; o root é opcional no Nexus.";
            default: return null;
        }
    }

    private String alternatives(CapabilitySnapshot snap) {
        List<String> ok = new ArrayList<>();
        for (CommandSpec c : catalog.commands()) {
            if (c.kind() != CommandKind.INSPECT) continue;
            boolean all = true;
            for (String id : c.operations()) {
                OperationSpec op = catalog.operation(id);
                if (op.requiredCapability() != null && availability(op, snap.get(op.requiredCapability()), snap) != Availability.AVAILABLE) all = false;
            }
            if (all) ok.add("NEXUS inspect " + c.targetLiteral());
        }
        return ok.isEmpty() ? "Nenhuma consulta está disponível ainda; rode a descoberta de capacidades."
                : "Disponíveis agora: " + String.join("; ", ok) + ".";
    }

    private void checkPolicy(Plan plan, Ast.CommandNode n, List<Diagnostic> d) {
        for (PlannedStep s : plan.steps()) {
            if (s.risk() == Risk.L4_CRITICAL && !policy.allowLevel4()) {
                d.add(Diagnostic.error(DiagnosticCode.BLOCKED_BY_POLICY,
                        "a operação '" + s.operationId() + "' é de nível 4 (crítica) e está bloqueada por padrão",
                        "Operações de nível 4 exigem revisão e habilitação explícita na política; use 'NEXUS explain permissions "
                                + s.operationId() + "' para entender as condições.", n.span()));
            }
        }
    }
}
