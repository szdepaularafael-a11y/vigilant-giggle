package nexus.tx;

import nexus.model.AdapterKind;
import nexus.model.Risk;
import java.time.Instant;

/** Filtros do histórico: data, perfil, resultado, adaptador e nível de risco (qualquer campo nulo é ignorado). */
public record TxFilter(Instant from, Instant to, String profileId, TxStatus status, AdapterKind adapter, Risk minRisk) {
    public static TxFilter all() { return new TxFilter(null, null, null, null, null, null); }
}
