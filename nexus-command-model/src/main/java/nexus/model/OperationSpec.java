package nexus.model;

/** Operação atômica executável por um adaptador. Contrato verificável, não código. */
public record OperationSpec(
        String id, String description, AdapterKind adapter, Risk risk,
        String requiredCapability, boolean readOnly, boolean reversible,
        String verification, String rollbackNote) {}
