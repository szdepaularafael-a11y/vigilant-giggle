package nexus.model;

/** Níveis de risco do modelo de segurança (SECURITY_MODEL.md). */
public enum Risk {
    L0_QUERY, L1_SIMULATION, L2_REVERSIBLE_LOW, L3_PRIVILEGED, L4_CRITICAL;

    public int level() { return ordinal(); }
    public boolean atLeast(Risk other) { return compareTo(other) >= 0; }
    public static Risk max(Risk a, Risk b) { return a.compareTo(b) >= 0 ? a : b; }
}
