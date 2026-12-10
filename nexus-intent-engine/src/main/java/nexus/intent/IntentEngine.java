package nexus.intent;

/** Interface para motores de intenção: regras locais, modelo local ou provedor externo opcional. */
public interface IntentEngine {
    IntentProposal interpret(String userText);
}
