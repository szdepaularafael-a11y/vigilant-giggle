package nexus.intent;

import java.text.Normalizer;
import java.util.*;
import java.util.regex.Pattern;

/**
 * Motor local, sem rede e sem custo, baseado em regras para português. Só emite comandos que
 * existem na gramática e NUNCA emite 'apply': aplicar exige decisão e confirmação do usuário.
 */
public final class RuleBasedIntentEngine implements IntentEngine {
    private static final Pattern OP_ID = Pattern.compile("\\b([a-z]+(?:\\.[a-z]+)+)\\b");

    static String norm(String s) {
        String n = Normalizer.normalize(s == null ? "" : s, Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
        return n.toLowerCase(Locale.ROOT);
    }

    private static boolean any(String t, String... keys) {
        for (String k : keys) if (t.contains(k)) return true;
        return false;
    }

    @Override public IntentProposal interpret(String userText) {
        String t = norm(userText);
        LinkedHashSet<String> cmds = new LinkedHashSet<>();
        List<String> why = new ArrayList<>();
        List<String> questions = new ArrayList<>();
        List<String> review = new ArrayList<>();
        int hits = 0;

        if (any(t, "desfaz", "desfac", "desfeit", "reverter", "reversao", "voltar atras")) {
            cmds.add("NEXUS rollback last"); hits++;
            why.add("Você pediu para desfazer: proponho reverter a última transação (exige confirmação).");
        }
        if (any(t, "jogo", "jogos", "game", "gaming", "fps")) {
            cmds.add("NEXUS inspect performance"); cmds.add("NEXUS plan profile gaming"); cmds.add("NEXUS simulate profile gaming"); hits++;
            why.add("Perfil de jogos: o Nexus mede e sugere; não promete aumento de FPS.");
            if (any(t, "notificac")) questions.add("Quais aplicativos de notificação devem ser preservados? O perfil de jogos só lê dados e não desativa notificações.");
        }
        if (any(t, "bateria", "consumo", "energia", "autonomia")) {
            cmds.add("NEXUS inspect battery"); cmds.add("NEXUS plan profile battery"); hits++;
            why.add("Consumo de bateria: começo pelo diagnóstico de leitura.");
        }
        if (any(t, "fluidez", "fluido", "animac", "gargalo", "travando", "taxa de atualiz", "hz")) {
            cmds.add("NEXUS inspect performance"); cmds.add("NEXUS plan profile fluidity"); hits++;
            why.add("Fluidez: analiso animações e a taxa de atualização anunciada; não desbloqueio taxas maiores.");
        }
        if (any(t, "visual", "cor ", "cores", "saturac", "vivid", "vivido", "brilho")) {
            cmds.add("NEXUS plan profile visual");
            if (any(t, "vivid", "vivido", "saturac")) cmds.add("NEXUS plan display vivid");
            hits++;
            why.add("Configurações visuais: listo o que o aparelho realmente expõe.");
        }
        if (any(t, "segundo plano", "background", "atividades desnecessarias")) {
            cmds.add("NEXUS inspect background"); cmds.add("NEXUS plan profile background"); hits++;
            why.add("Segundo plano: faço o inventário antes de qualquer restrição.");
            questions.add("Quais aplicativos você quer preservar (notificações/funções essenciais)? Nenhuma restrição será aplicada sem essa escolha.");
        }
        if (any(t, "permissao", "permissoes", "adb", "shizuku", "root")) {
            cmds.add("NEXUS inspect capabilities"); hits++;
            java.util.regex.Matcher m = OP_ID.matcher(t);
            if (m.find()) cmds.add("NEXUS explain permissions " + m.group(1));
            why.add("Permissões: mostro o que o aparelho permite e o que depende de ADB/Shizuku/root.");
        }
        if (any(t, "somente leitura", "so leitura", "diagnostico", "modo seguro")) {
            cmds.add("NEXUS plan profile safe"); hits++;
            why.add("Modo seguro: apenas leitura.");
        }
        if (t.contains("comando") && any(t, "crie", "criar", "novo", "nova", "adicion", "inventar")) {
            review.add(userText);
            why.add("Novos comandos não são criados automaticamente: a ideia foi para a fila de revisão como texto.");
            hits++;
        }
        if (hits == 0) {
            cmds.add("NEXUS inspect capabilities");
            questions.add("Não entendi a intenção. Você quer diagnosticar (bateria, desempenho, segundo plano), ver configurações visuais ou desfazer algo?");
            why.add("Sem correspondência: sugiro ver primeiro o que o aparelho permite.");
        }
        double conf = hits == 0 ? 0.1 : Math.min(0.9, 0.5 + 0.1 * hits);
        return new IntentProposal(userText, new ArrayList<>(cmds), String.join(" ", why), questions, review, conf);
    }
}
