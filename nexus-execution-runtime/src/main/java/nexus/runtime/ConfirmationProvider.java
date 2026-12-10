package nexus.runtime;

import nexus.model.Plan;

/** A UI implementa isto exibindo o plano. Sem confirmação positiva, nada que altera o aparelho roda. */
public interface ConfirmationProvider {
    boolean confirm(Plan plan);
}
