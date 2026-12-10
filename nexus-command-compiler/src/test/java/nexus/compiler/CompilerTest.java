package nexus.compiler;

import nexus.model.*;
import nexus.testkit.*;
import java.util.*;

public class CompilerTest {
    static final String WSS = "android.permission.WRITE_SECURE_SETTINGS";
    static final String PUS = "android.permission.PACKAGE_USAGE_STATS";

    public static CapabilitySnapshot full() {
        return CapabilitySnapshot.empty()
            .with(new Capability("device.info", CapabilityStatus.SUPPORTED, "Build.MODEL lido", null))
            .with(new Capability("performance.sample", CapabilityStatus.SUPPORTED, "amostra obtida", null))
            .with(new Capability("battery.status", CapabilityStatus.SUPPORTED, "intent de bateria recebida", null))
            .with(new Capability("display.info", CapabilityStatus.SUPPORTED, "Display.getMode", null))
            .with(new Capability("settings.animation.read", CapabilityStatus.SUPPORTED, "Settings.Global lido", null))
            .with(new Capability("usage.stats", CapabilityStatus.SUPPORTED_WITH_PERMISSION, "appops", PUS))
            .with(new Capability("settings.animation.write", CapabilityStatus.SUPPORTED_WITH_PERMISSION, "tentativa de escrita validada", WSS))
            .with(new Capability("display.color.mode.write", CapabilityStatus.UNSUPPORTED, "sem API", null))
            .with(new Capability("background.standby.write", CapabilityStatus.SUPPORTED_WITH_SHIZUKU, "", null))
            .grantPermission(PUS);
    }
    public static CapabilitySnapshot fullWithWrite() { return full().grantPermission(WSS); }

    final Compiler c = new Compiler();

    static boolean has(CompilationResult r, DiagnosticCode code) {
        return r.diagnostics().stream().anyMatch(d -> d.code() == code);
    }

    // ---- inspect
    @Test void inspect() {
        CompilationResult r = c.compile("NEXUS inspect device", full());
        Assert.eq(Outcome.OK, r.outcome());
        Plan p = r.firstPlan();
        Assert.eq(PlanMode.QUERY, p.mode());
        Assert.eq(Risk.L0_QUERY, p.maxRisk());
        Assert.isFalse(p.requiresConfirmation());
    }
    @Test void inspectUnverifiedCapabilityIsNotAssumedWorking() {
        CompilationResult r = c.compile("NEXUS inspect battery", CapabilitySnapshot.empty());
        Assert.eq(Outcome.UNSUPPORTED, r.outcome());
        Assert.isTrue(has(r, DiagnosticCode.CAPABILITY_UNVERIFIED));
        Assert.eq(null, r.firstPlan());
    }
    @Test void inspectMissingPermissionExplainsHowToEnable() {
        CompilationResult r = c.compile("NEXUS inspect background", CapabilitySnapshot.empty()
            .with(new Capability("usage.stats", CapabilityStatus.SUPPORTED_WITH_PERMISSION, "", PUS)));
        Assert.eq(Outcome.PERMISSION_MISSING, r.outcome());
        Diagnostic d = r.diagnostics().get(0);
        Assert.isTrue(d.suggestion().contains(PUS));
    }
    @Test void inspectTypoSuggestsClosestTarget() {
        CompilationResult r = c.compile("NEXUS inspect devise", full());
        Assert.eq(Outcome.UNKNOWN_COMMAND, r.outcome());
        Assert.isTrue(r.diagnostics().get(0).suggestion().contains("inspect device"));
    }
    @Test void readOnlyCapabilityStillAllowsReads() {
        CapabilitySnapshot s = full().with(new Capability("battery.status", CapabilityStatus.READ_ONLY, "x", null));
        Assert.eq(Outcome.OK, c.compile("NEXUS inspect battery", s).outcome());
    }

    // ---- erros de linguagem
    @Test void unknownCommand() {
        CompilationResult r = c.compile("NEXUS optimise device", full());
        Assert.eq(Outcome.UNKNOWN_COMMAND, r.outcome());
        Assert.isTrue(r.diagnostics().get(0).suggestion().contains("plan") || r.diagnostics().get(0).suggestion().contains("inspect"));
    }
    @Test void invalidArgumentSuggestsValue() {
        CompilationResult r = c.compile("NEXUS plan profile gamming", full());
        Assert.eq(Outcome.INVALID_ARGUMENT, r.outcome());
        Assert.isTrue(r.diagnostics().get(0).suggestion().contains("gaming"));
    }
    @Test void missingArgument() {
        CompilationResult r = c.compile("NEXUS plan profile", full());
        Assert.eq(Outcome.INVALID_ARGUMENT, r.outcome());
        Assert.isTrue(has(r, DiagnosticCode.MISSING_ARGUMENT));
    }
    @Test void tooManyArguments() {
        Assert.isTrue(has(c.compile("NEXUS plan profile gaming battery", full()), DiagnosticCode.TOO_MANY_ARGUMENTS));
    }
    @Test void unknownFlag() {
        CompilationResult r = c.compile("NEXUS plan profile gaming --force", full());
        Assert.isTrue(has(r, DiagnosticCode.UNKNOWN_FLAG));
    }
    @Test void flagWithBadValue() {
        Assert.eq(Outcome.INVALID_ARGUMENT, c.compile("NEXUS apply profile safe --dry-run=maybe", full()).outcome());
    }
    @Test void syntaxErrors() {
        Assert.eq(Outcome.SYNTAX_ERROR, c.compile("inspect device", full()).outcome());
        Assert.eq(Outcome.SYNTAX_ERROR, c.compile("NEXUS diagnose command \"abc", full()).outcome());
    }
    @Test void verbMissingSuggestsFullForms() {
        CompilationResult r = c.compile("NEXUS profile gaming", full());
        Assert.eq(Outcome.UNKNOWN_COMMAND, r.outcome());
        String s = r.diagnostics().get(0).suggestion();
        Assert.isTrue(s.contains("NEXUS plan profile gaming") && s.contains("NEXUS apply profile gaming"));
    }

    // ---- plan
    @Test void planProfile() {
        CompilationResult r = c.compile("NEXUS plan profile gaming", full());
        Assert.eq(Outcome.OK, r.outcome());
        Plan p = r.firstPlan();
        Assert.eq(PlanMode.PLAN, p.mode());
        Assert.eq("gaming", p.profileId());
        Assert.isFalse(p.requiresConfirmation());
        Assert.isTrue(p.explanationPt().contains("Não garantido"));
        Assert.isTrue(p.explanationPt().contains("Aumento de FPS"));
    }
    @Test void planShowsUnavailableStepsAsWarningsNotErrors() {
        CompilationResult r = c.compile("NEXUS plan profile fluidity", full());
        Assert.eq(Outcome.OK, r.outcome());
        Assert.isTrue(has(r, DiagnosticCode.PERMISSION_MISSING));
        Assert.isTrue(r.diagnostics().stream().filter(d -> d.code() == DiagnosticCode.PERMISSION_MISSING).allMatch(d -> d.severity() == Severity.WARNING));
        Assert.isTrue(r.firstPlan().steps().stream().anyMatch(s -> s.availability() == Availability.NEEDS_PRIVILEGE));
    }
    @Test void planDisplay() {
        CompilationResult r = c.compile("NEXUS plan display vivid", full());
        Assert.eq(Outcome.OK, r.outcome());
        PlannedStep s = r.firstPlan().steps().get(0);
        Assert.eq(Availability.UNSUPPORTED, s.availability());
        Assert.eq("vivid", s.params().get("value"));
        Assert.isTrue(has(r, DiagnosticCode.CAPABILITY_UNSUPPORTED));
    }
    @Test void planDisplayRejectsUnknownMode() {
        Assert.eq(Outcome.INVALID_ARGUMENT, c.compile("NEXUS plan display neon", full()).outcome());
    }

    // ---- simulate
    @Test void simulate() {
        CompilationResult r = c.compile("NEXUS simulate profile fluidity", fullWithWrite());
        Assert.eq(Outcome.OK, r.outcome());
        Plan p = r.firstPlan();
        Assert.eq(PlanMode.SIMULATION, p.mode());
        Assert.eq(Risk.L1_SIMULATION, p.maxRisk());
        Assert.isFalse(p.requiresConfirmation());
        for (PlannedStep s : p.steps()) {
            Assert.eq(AdapterKind.SIMULATION, s.adapter());
            Assert.isTrue(s.intendedAdapter() != AdapterKind.SIMULATION);
        }
        Assert.isTrue(p.explanationPt().contains("SIMULAÇÃO"));
    }

    // ---- apply
    @Test void applyNeedsPrivilegeAndSaysSo() {
        CompilationResult r = c.compile("NEXUS apply profile fluidity", full());
        Assert.eq(Outcome.PERMISSION_MISSING, r.outcome());
        Assert.eq(null, r.firstPlan());
        Assert.isTrue(r.diagnostics().get(0).suggestion().contains(WSS));
    }
    @Test void applyWithPermissionRequiresConfirmation() {
        CompilationResult r = c.compile("NEXUS apply profile fluidity", fullWithWrite());
        Assert.eq(Outcome.OK, r.outcome());
        Plan p = r.firstPlan();
        Assert.eq(PlanMode.APPLY, p.mode());
        Assert.isTrue(p.requiresConfirmation());
        Assert.eq(Risk.L2_REVERSIBLE_LOW, p.maxRisk());
    }
    @Test void applyReadOnlyProfileDoesNotNeedConfirmation() {
        Plan p = c.compile("NEXUS apply profile gaming", full()).firstPlan();
        Assert.eq(PlanMode.APPLY, p.mode());
        Assert.isFalse(p.requiresConfirmation());
    }
    @Test void dryRunBecomesSimulationEvenWithoutPrivileges() {
        CompilationResult r = c.compile("NEXUS apply profile fluidity --dry-run", full());
        Assert.eq(Outcome.OK, r.outcome());
        Assert.eq(PlanMode.SIMULATION, r.firstPlan().mode());
        Assert.isTrue(has(r, DiagnosticCode.DRY_RUN_NOTICE));
    }
    @Test void everyProfileCompilesInEveryMode() {
        for (Profile p : c.catalog().profiles())
            for (String verb : new String[]{"plan", "simulate"})
                Assert.eq(Outcome.OK, c.compile("NEXUS " + verb + " profile " + p.id(), CapabilitySnapshot.empty()).outcome(), verb + " " + p.id());
    }

    // ---- bloqueio por política
    private Compiler withCriticalOp(boolean allow) {
        OperationSpec crit = new OperationSpec("test.critical.op", "Operação crítica de teste.", AdapterKind.ROOT, Risk.L4_CRITICAL, null, false, false, "-", null);
        Profile prof = new Profile("crit", "CRIT", "teste", List.of(new Profile.Step("test.critical.op")), List.of(), List.of(), List.of());
        CommandSpec spec = new CommandSpec("apply.profile", "apply", "profile", List.of(ParamSpec.enumOf("perfil", List.of("crit"))), Set.of(), Risk.L2_REVERSIBLE_LOW,
            ImplState.COMPILES, CommandKind.APPLY_PROFILE, "t", List.of(), List.of(), "-", "-", List.of());
        return new Compiler(new Catalog(List.of(crit), List.of(prof), List.of(spec)), new Policy(allow));
    }
    @Test void level4IsBlockedByDefault() {
        CompilationResult r = withCriticalOp(false).compile("NEXUS apply profile crit", CapabilitySnapshot.empty());
        Assert.eq(Outcome.BLOCKED, r.outcome());
        Assert.eq(DiagnosticCode.BLOCKED_BY_POLICY, r.diagnostics().get(0).code());
        Assert.eq(null, r.firstPlan());
    }
    @Test void level4CanOnlyPassWhenPolicyExplicitlyAllows() {
        Assert.eq(Outcome.OK, withCriticalOp(true).compile("NEXUS apply profile crit", CapabilitySnapshot.empty()).outcome());
    }

    // ---- rollback / explain / diagnose
    @Test void rollback() {
        Plan p = c.compile("NEXUS rollback last", full()).firstPlan();
        Assert.eq(PlanMode.ROLLBACK, p.mode());
        Assert.isTrue(p.requiresConfirmation());
        Assert.eq("last", p.steps().get(0).params().get("ref"));
        Assert.eq("tx-12", c.compile("NEXUS rollback TX-12", full()).firstPlan().steps().get(0).params().get("ref"));
        Assert.eq(Outcome.INVALID_ARGUMENT, c.compile("NEXUS rollback tudo", full()).outcome());
        Assert.eq(Outcome.INVALID_ARGUMENT, c.compile("NEXUS rollback", full()).outcome());
    }
    @Test void explain() {
        CompilationResult r = c.compile("NEXUS explain permissions settings.animation.scale.set", full());
        Assert.eq(Outcome.OK, r.outcome());
        String t = r.firstPlan().explanationPt();
        Assert.isTrue(t.contains("ANDROID_SETTINGS") && t.contains("NEEDS_PRIVILEGE") && t.contains("Reversão"));
        CompilationResult bad = c.compile("NEXUS explain permissions display.vivid", full());
        Assert.eq(Outcome.INVALID_ARGUMENT, bad.outcome());
        Assert.isTrue(bad.diagnostics().get(0).suggestion().contains("display.color.mode.set"));
    }
    @Test void diagnose() {
        CompilationResult r = c.compile("NEXUS diagnose command \"profile gaming\"", full());
        Assert.eq(Outcome.OK, r.outcome());
        Plan p = r.firstPlan();
        Assert.eq(PlanMode.EXPLAIN, p.mode());
        Assert.isTrue(p.steps().isEmpty());
        Assert.isTrue(p.explanationPt().contains("comando desconhecido"));
        Assert.isTrue(has(r, DiagnosticCode.DIAGNOSED));
    }
    @Test void diagnoseDoesNotNest() {
        CompilationResult r = c.compile("NEXUS diagnose command \"diagnose command x\"", full());
        Assert.isTrue(r.firstPlan() != null);
        Assert.isTrue(r.firstPlan().explanationPt().contains("aninhado"));
    }

    // ---- programa e catálogo
    @Test void oneBadLineDoesNotHideTheGoodOne() {
        CompilationResult r = c.compile("NEXUS inspect device\nNEXUS inspect nada\nNEXUS inspect battery", full());
        Assert.eq(3, r.commands().size());
        Assert.eq(Outcome.OK, r.commands().get(0).outcome());
        Assert.eq(Outcome.UNKNOWN_COMMAND, r.commands().get(1).outcome());
        Assert.eq(Outcome.OK, r.commands().get(2).outcome());
        Assert.eq(Outcome.UNKNOWN_COMMAND, r.outcome());
    }
    @Test void autocompleteComesFromTheCatalog() {
        List<String> a = c.catalog().complete("apply profile g");
        Assert.eq(List.of("apply profile gaming"), a);
        Assert.isTrue(c.catalog().complete("ins").contains("inspect battery"));
        Assert.isTrue(c.catalog().complete("zzz").isEmpty());
    }
    @Test void everyCommandHasContractFields() {
        for (CommandSpec s : c.catalog().commands()) {
            Assert.isTrue(!s.id().isEmpty() && !s.description().isEmpty() && s.baseRisk() != null && s.state() != null, s.id());
            Assert.isTrue(!s.postValidation().isEmpty() && !s.rollbackStrategy().isEmpty() && !s.tests().isEmpty(), s.id());
            Assert.isTrue(s.state() != ImplState.EXECUTABLE, "nenhum comando pode se declarar EXECUTABLE sem adaptador real verificado: " + s.id());
        }
    }
    @Test void renderedOutputIsPortuguese() {
        String out = c.compile("NEXUS inspect nada", full()).render();
        Assert.isTrue(out.contains("comando desconhecido") && out.contains("NCL-E100"));
    }
}
