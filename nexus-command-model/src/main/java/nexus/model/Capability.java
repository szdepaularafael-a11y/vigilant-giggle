package nexus.model;

import java.util.Objects;

/**
 * Uma capacidade descoberta no aparelho. {@code evidence} descreve COMO o status foi
 * obtido (ex.: "leitura de Settings.Global retornou 1.0"); vazio significa não validado.
 */
public record Capability(String id, CapabilityStatus status, String evidence, String requiredPermission) {
    public Capability {
        Objects.requireNonNull(id);
        Objects.requireNonNull(status);
        evidence = evidence == null ? "" : evidence;
    }
}
