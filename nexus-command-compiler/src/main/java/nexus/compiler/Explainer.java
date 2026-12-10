package nexus.compiler;

import nexus.model.*;

/** Saída explicativa em português. */
final class Explainer {
    private Explainer() {}

    static String plan(Plan p, Profile profile) {
        StringBuilder sb = new StringBuilder();
        switch (p.mode()) {
            case QUERY: sb.append("Consulta somente leitura"); break;
            case PLAN: sb.append("PLANO (nada é executado)"); break;
            case SIMULATION: sb.append("SIMULAÇÃO (não altera o aparelho)"); break;
            case APPLY: sb.append("APLICAÇÃO REAL (altera o aparelho após confirmação)"); break;
            case ROLLBACK: sb.append("REVERSÃO (restaura valores registrados)"); break;
            default: sb.append("Explicação");
        }
        if (profile != null) sb.append(" — perfil ").append(profile.name());
        sb.append("\nRisco máximo: ").append(p.maxRisk()).append(p.requiresConfirmation() ? " | exige confirmação explícita" : "").append('\n');
        int i = 1;
        for (PlannedStep s : p.steps()) {
            sb.append(i++).append(". ").append(s.description()).append("\n   operação: ").append(s.operationId());
            if (!s.params().isEmpty()) sb.append(' ').append(s.params());
            sb.append(" | adaptador: ").append(s.adapter());
            if (s.adapter() != s.intendedAdapter()) sb.append(" (real: ").append(s.intendedAdapter()).append(')');
            sb.append(" | risco: ").append(s.risk()).append(" | ").append(s.availability());
            sb.append(s.reversible() ? " | reversível" : s.readOnly() ? "" : " | NÃO reversível").append('\n');
        }
        if (profile != null) {
            if (!profile.expectedEffects().isEmpty()) sb.append("Efeitos esperados: ").append(String.join("; ", profile.expectedEffects())).append('\n');
            if (!profile.notGuaranteed().isEmpty()) sb.append("Não garantido: ").append(String.join("; ", profile.notGuaranteed())).append('\n');
        }
        return sb.toString();
    }

    static String permissions(OperationSpec op, CapabilitySnapshot snap, Catalog cat) {
        StringBuilder sb = new StringBuilder();
        sb.append("Operação ").append(op.id()).append(": ").append(op.description()).append('\n');
        sb.append("Adaptador: ").append(op.adapter()).append(" | risco: ").append(op.risk())
          .append(" | ").append(op.readOnly() ? "somente leitura" : "altera o aparelho")
          .append(" | ").append(op.reversible() ? "reversível" : "sem reversão").append('\n');
        if (op.requiredCapability() == null) {
            sb.append("Capacidade exigida: nenhuma.\n");
        } else {
            Capability c = snap.get(op.requiredCapability());
            sb.append("Capacidade exigida: ").append(c.id()).append(" — status neste aparelho: ").append(c.status());
            sb.append(c.evidence().isEmpty() ? " (sem evidência registrada)" : " (evidência: " + c.evidence() + ")").append('\n');
            Availability av = Compiler.availability(op, c, snap);
            sb.append("Disponibilidade agora: ").append(av).append('\n');
        }
        if (op.verification() != null) sb.append("Verificação posterior: ").append(op.verification()).append('\n');
        if (op.rollbackNote() != null) sb.append("Reversão: ").append(op.rollbackNote()).append('\n');
        return sb.toString();
    }

    static String diagnosis(String inner, CompilationResult cr) {
        StringBuilder sb = new StringBuilder("Diagnóstico de: ").append(inner).append("\nResultado: ").append(cr.outcome().pt()).append('\n');
        for (Diagnostic d : cr.diagnostics()) sb.append(d.render()).append('\n');
        if (cr.diagnostics().isEmpty()) sb.append("Sem diagnósticos.\n");
        return sb.toString();
    }
}
