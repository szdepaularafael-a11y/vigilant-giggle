package nexus.runtime;

import nexus.model.AdapterKind;
import java.util.Map;
import java.util.Optional;

/**
 * Cada adaptador declara explicitamente as operações que suporta. Adaptadores reais (Android, ADB,
 * Shizuku, root, Brevent) vivem em módulos de plataforma; este contrato é o ponto de integração.
 */
public interface ExecutionAdapter {
    AdapterKind kind();
    boolean supports(String operationId);
    /** Estado atual relevante para a operação, ou vazio se não puder ser lido com segurança. */
    Optional<String> readCurrent(String operationId, Map<String, String> params);
    /** Executa e devolve um detalhe legível. Lança exceção em caso de falha. */
    String execute(String operationId, Map<String, String> params) throws Exception;
    /** Confere, relendo o estado do sistema, se o efeito pretendido de fato ocorreu. */
    boolean verify(String operationId, Map<String, String> params);
    boolean restore(String operationId, Map<String, String> params, String previous);
}
