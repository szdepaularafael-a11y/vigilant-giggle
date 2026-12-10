package nexus.model;

/** Resultado de compilação/execução. A ordem define a prioridade (menor ordinal = mais grave). */
public enum Outcome {
    SYNTAX_ERROR("erro de sintaxe"),
    UNKNOWN_COMMAND("comando desconhecido"),
    INVALID_ARGUMENT("argumento inválido"),
    BLOCKED("operação bloqueada"),
    UNSUPPORTED("recurso não suportado"),
    PERMISSION_MISSING("permissão ausente"),
    OK("compilado com sucesso"),
    EXECUTED("execução concluída");

    private final String pt;
    Outcome(String pt) { this.pt = pt; }
    public String pt() { return pt; }
}
