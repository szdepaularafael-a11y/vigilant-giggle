package nexus.intent;

import java.util.List;

/**
 * Proposta da IA: comandos NCL SUGERIDOS (nunca executados), justificativa e perguntas pendentes.
 * Novos comandos pedidos pelo usuário vão para {@code reviewQueue} como texto, nunca como código.
 */
public record IntentProposal(String input, List<String> commands, String rationalePt,
                             List<String> questions, List<String> reviewQueue, double confidence) {
    public IntentProposal {
        commands = List.copyOf(commands); questions = List.copyOf(questions); reviewQueue = List.copyOf(reviewQueue);
    }
}
