package nexus.compiler;

import nexus.model.*;
import java.util.*;

/** Catálogo de comandos, operações e perfis. Única fonte de verdade para validação e autocompletar. */
public final class Catalog {
    private final Map<String, OperationSpec> ops = new LinkedHashMap<>();
    private final Map<String, Profile> profiles = new LinkedHashMap<>();
    private final List<CommandSpec> commands = new ArrayList<>();

    public Catalog(Collection<OperationSpec> ops, Collection<Profile> profiles, Collection<CommandSpec> commands) {
        for (OperationSpec o : ops) this.ops.put(o.id(), o);
        for (Profile p : profiles) {
            for (Profile.Step s : p.steps())
                if (!this.ops.containsKey(s.operationId()))
                    throw new IllegalArgumentException("perfil " + p.id() + " usa operação inexistente " + s.operationId());
            this.profiles.put(p.id(), p);
        }
        for (CommandSpec c : commands) {
            for (String o : c.operations())
                if (!this.ops.containsKey(o)) throw new IllegalArgumentException("comando " + c.id() + " usa operação inexistente " + o);
            this.commands.add(c);
        }
    }

    public OperationSpec operation(String id) { return ops.get(id); }
    public Collection<OperationSpec> operations() { return Collections.unmodifiableCollection(ops.values()); }
    public Profile profile(String id) { return profiles.get(id); }
    public Collection<Profile> profiles() { return Collections.unmodifiableCollection(profiles.values()); }
    public List<CommandSpec> commands() { return Collections.unmodifiableList(commands); }

    public List<CommandSpec> byAction(String action) {
        List<CommandSpec> r = new ArrayList<>();
        for (CommandSpec c : commands) if (c.action().equals(action)) r.add(c);
        return r;
    }

    public Set<String> actions() {
        Set<String> s = new TreeSet<>();
        for (CommandSpec c : commands) s.add(c.action());
        return s;
    }

    /** Candidatos de autocompletar para um prefixo de linha após "NEXUS " (baseado no catálogo real). */
    public List<String> complete(String prefix) {
        String p = prefix.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
        Set<String> out = new TreeSet<>();
        for (CommandSpec c : commands) {
            List<String> forms = new ArrayList<>();
            if (c.params().isEmpty() || c.params().get(0).type() != ParamType.ENUM || c.targetLiteral() == null) {
                String base = c.action() + (c.targetLiteral() == null ? "" : " " + c.targetLiteral());
                forms.add(base);
            }
            if (!c.params().isEmpty() && c.params().get(0).type() == ParamType.ENUM && c.targetLiteral() != null) {
                for (String v : c.params().get(0).enumValues()) forms.add(c.action() + " " + c.targetLiteral() + " " + v);
            }
            for (String f : forms) if (f.startsWith(p)) out.add(f);
        }
        return new ArrayList<>(out);
    }

    // ------------------------------------------------------------------ catálogo padrão

    private static OperationSpec op(String id, String desc, AdapterKind a, Risk r, String cap, boolean ro, boolean rev,
                                    String verify, String rollback) {
        return new OperationSpec(id, desc, a, r, cap, ro, rev, verify, rollback);
    }

    public static Catalog defaultCatalog() {
        List<OperationSpec> ops = List.of(
            op("diag.device.info", "Ler fabricante, modelo, versão do Android e ABI.", AdapterKind.DIAGNOSTIC_READ_ONLY, Risk.L0_QUERY,
               "device.info", true, false, "Valores lidos de android.os.Build.", null),
            op("diag.capabilities.report", "Listar capacidades descobertas e a evidência de cada uma.", AdapterKind.DIAGNOSTIC_READ_ONLY, Risk.L0_QUERY,
               null, true, false, "Relatório gerado a partir do snapshot atual.", null),
            op("diag.performance.sample", "Amostrar carga de CPU/memória acessível a aplicativos comuns.", AdapterKind.DIAGNOSTIC_READ_ONLY, Risk.L0_QUERY,
               "performance.sample", true, false, "Amostras com carimbo de tempo; sem inferir ganho de FPS.", null),
            op("diag.battery.status", "Ler nível, estado de carga e temperatura da bateria (quando exposta).", AdapterKind.DIAGNOSTIC_READ_ONLY, Risk.L0_QUERY,
               "battery.status", true, false, "BatteryManager / intent ACTION_BATTERY_CHANGED.", null),
            op("diag.background.inventory", "Inventariar aplicativos em uso recente e estado em segundo plano.", AdapterKind.DIAGNOSTIC_READ_ONLY, Risk.L0_QUERY,
               "usage.stats", true, false, "UsageStatsManager (exige acesso especial concedido pelo usuário).", null),
            op("diag.display.info", "Ler taxa de atualização anunciada, modos de tela e modos de cor expostos.", AdapterKind.ANDROID_PUBLIC_API, Risk.L0_QUERY,
               "display.info", true, false, "Display.getSupportedModes / getMode.", null),
            op("diag.animation.read", "Ler as escalas de animação atuais.", AdapterKind.ANDROID_SETTINGS, Risk.L0_QUERY,
               "settings.animation.read", true, false, "Settings.Global *_animation_scale.", null),
            op("settings.animation.scale.set", "Definir as escalas de animação (janela, transição, duração).", AdapterKind.ANDROID_SETTINGS, Risk.L2_REVERSIBLE_LOW,
               "settings.animation.write", false, true, "Reler as três escalas e comparar com o valor pretendido.", "Restaurar os três valores anteriores registrados."),
            op("display.color.mode.set", "Alterar o modo de cor, se o sistema permitir.", AdapterKind.ANDROID_SETTINGS, Risk.L2_REVERSIBLE_LOW,
               "display.color.mode.write", false, true, "Reler o modo de cor ativo.", "Restaurar o modo de cor anterior."),
            op("bg.standby.bucket.set", "Alterar o bucket de standby de um aplicativo.", AdapterKind.SHIZUKU, Risk.L3_PRIVILEGED,
               "background.standby.write", false, true, "Reler o bucket do aplicativo.", "Restaurar o bucket anterior."),
            op("bg.app.restrict", "Restringir um aplicativo via serviço compatível com o Brevent.", AdapterKind.BREVENT_COMPAT, Risk.L3_PRIVILEGED,
               "brevent.session", false, true, "Consultar o estado do aplicativo no servidor Brevent.", "Remover a restrição aplicada pelo Nexus."),
            op("tx.rollback", "Reverter uma transação registrada.", AdapterKind.TRANSACTION_MANAGER, Risk.L2_REVERSIBLE_LOW,
               null, false, false, "Reler cada estado restaurado e comparar com o valor anterior.", null)
        );

        List<Profile> profiles = List.of(
            new Profile("gaming", "NEXUS GAMING", "Diagnóstico de desempenho, inventário de processos e consumo.",
                List.of(new Profile.Step("diag.device.info"), new Profile.Step("diag.performance.sample"),
                        new Profile.Step("diag.background.inventory"), new Profile.Step("diag.battery.status")),
                List.of("Relatório de desempenho, processos recentes e consumo/temperatura quando expostos."),
                List.of("Aumento de FPS", "Redução de temperatura", "Encerramento de aplicativos (este perfil só lê dados)."),
                List.of()),
            new Profile("battery", "NEXUS BATTERY", "Identificação de consumo e recomendações compatíveis com as políticas do Android.",
                List.of(new Profile.Step("diag.battery.status"), new Profile.Step("diag.background.inventory")),
                List.of("Lista de aplicativos ativos e estado da bateria para embasar recomendações."),
                List.of("Aumento de autonomia"), List.of()),
            new Profile("fluidity", "NEXUS FLUIDITY", "Análise de animações e taxa de atualização anunciada, com ajuste acessível das animações.",
                List.of(new Profile.Step("diag.display.info"), new Profile.Step("diag.animation.read"),
                        new Profile.Step("diag.performance.sample"),
                        new Profile.Step("settings.animation.scale.set", Map.of("value", "0.5"))),
                List.of("Animações com escala 0.5x (reversível)."),
                List.of("Desbloqueio de taxa de atualização maior", "Redução de engasgos"), List.of()),
            new Profile("visual", "NEXUS VISUAL", "Inventário de modos de cor, brilho e recursos de imagem disponíveis.",
                List.of(new Profile.Step("diag.display.info")),
                List.of("Lista dos modos de tela e de cor que o sistema expõe."),
                List.of("Saturação global", "Qualquer alteração de cor (use 'plan display <modo>')"), List.of()),
            new Profile("background", "NEXUS BACKGROUND CONTROL", "Análise de aplicativos em segundo plano. Alterações exigem escolha explícita de aplicativos.",
                List.of(new Profile.Step("diag.background.inventory")),
                List.of("Inventário de aplicativos recentes."),
                List.of("Preservação automática de notificações (precisa de lista de aplicativos escolhida pelo usuário)"), List.of()),
            new Profile("safe", "NEXUS SAFE MODE", "Diagnóstico somente de leitura, sem alterações no dispositivo.",
                List.of(new Profile.Step("diag.device.info"), new Profile.Step("diag.capabilities.report"),
                        new Profile.Step("diag.battery.status")),
                List.of("Nenhuma alteração; apenas relatório."), List.of(), List.of())
        );

        List<String> profileIds = profiles.stream().map(Profile::id).collect(java.util.stream.Collectors.toList());
        Set<String> dry = Set.of("dry-run");
        List<CommandSpec> cmds = new ArrayList<>();
        String[][] inspects = {
            {"device", "diag.device.info", "Informações do dispositivo."},
            {"capabilities", "diag.capabilities.report", "Capacidades descobertas e evidências."},
            {"performance", "diag.performance.sample", "Amostra de desempenho acessível."},
            {"battery", "diag.battery.status", "Estado da bateria."},
            {"background", "diag.background.inventory", "Inventário de segundo plano."}};
        for (String[] i : inspects)
            cmds.add(new CommandSpec("inspect." + i[0], "inspect", i[0], List.of(), Set.of(), Risk.L0_QUERY, ImplState.COMPILES,
                CommandKind.INSPECT, i[2], List.of(i[1]), List.of("Capacidade da operação disponível no snapshot."),
                "Saída do adaptador de leitura conferida contra o tipo esperado.", "Não se aplica (somente leitura).",
                List.of("CompilerTest.inspect")));
        ParamSpec profileParam = ParamSpec.enumOf("perfil", profileIds);
        cmds.add(new CommandSpec("plan.profile", "plan", "profile", List.of(profileParam), Set.of(), Risk.L0_QUERY, ImplState.COMPILES,
            CommandKind.PLAN_PROFILE, "Mostrar o plano de um perfil sem executar nada.", List.of(), List.of(),
            "Não se aplica.", "Não se aplica.", List.of("CompilerTest.planProfile")));
        cmds.add(new CommandSpec("plan.display", "plan", "display",
            List.of(ParamSpec.enumOf("modo", List.of("vivid", "natural", "standard"))), Set.of(), Risk.L0_QUERY, ImplState.COMPILES,
            CommandKind.PLAN_DISPLAY, "Planejar a troca do modo de cor (somente se o aparelho permitir).", List.of("display.color.mode.set"),
            List.of(), "Não se aplica.", "Não se aplica.", List.of("CompilerTest.planDisplay")));
        cmds.add(new CommandSpec("simulate.profile", "simulate", "profile", List.of(profileParam), Set.of(), Risk.L1_SIMULATION, ImplState.COMPILES,
            CommandKind.SIMULATE_PROFILE, "Simular um perfil. Nenhuma alteração é feita no aparelho.", List.of(), List.of(),
            "Relatório marcado como SIMULADO.", "Não se aplica.", List.of("CompilerTest.simulate")));
        cmds.add(new CommandSpec("apply.profile", "apply", "profile", List.of(profileParam), dry, Risk.L2_REVERSIBLE_LOW, ImplState.COMPILES,
            CommandKind.APPLY_PROFILE, "Aplicar um perfil (com confirmação). Com --dry-run equivale a simular.", List.of(),
            List.of("Todas as operações do perfil disponíveis no snapshot.", "Confirmação explícita do usuário."),
            "Reler o estado após cada alteração.", "Transaction Manager restaura valores anteriores registrados.",
            List.of("CompilerTest.apply", "ExecutionEngineTest.applyAndRollback")));
        cmds.add(new CommandSpec("rollback", "rollback", null, List.of(ParamSpec.of("transacao", ParamType.TX_REF)), Set.of(),
            Risk.L2_REVERSIBLE_LOW, ImplState.COMPILES, CommandKind.ROLLBACK, "Reverter a última transação ('last') ou uma pelo id.",
            List.of("tx.rollback"), List.of("Transação existente e reversível."), "Reler estados restaurados.",
            "Não há reversão da reversão; uma nova alteração gera nova transação.", List.of("CompilerTest.rollback", "ExecutionEngineTest.applyAndRollback")));
        cmds.add(new CommandSpec("explain.permissions", "explain", "permissions", List.of(ParamSpec.of("operacao", ParamType.OPERATION_ID)),
            Set.of(), Risk.L0_QUERY, ImplState.COMPILES, CommandKind.EXPLAIN_PERMISSIONS,
            "Explicar adaptador, risco e permissões de uma operação.", List.of(), List.of(), "Não se aplica.", "Não se aplica.",
            List.of("CompilerTest.explain")));
        cmds.add(new CommandSpec("diagnose.command", "diagnose", "command", List.of(ParamSpec.of("texto", ParamType.FREE_TEXT)),
            Set.of(), Risk.L0_QUERY, ImplState.COMPILES, CommandKind.DIAGNOSE,
            "Compilar um comando entre aspas e explicar o resultado sem executá-lo.", List.of(), List.of(), "Não se aplica.", "Não se aplica.",
            List.of("CompilerTest.diagnose")));
        return new Catalog(ops, profiles, cmds);
    }
}
