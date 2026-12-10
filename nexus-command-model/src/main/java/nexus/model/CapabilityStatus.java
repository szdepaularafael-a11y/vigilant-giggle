package nexus.model;

public enum CapabilityStatus {
    SUPPORTED, SUPPORTED_WITH_PERMISSION, SUPPORTED_WITH_ADB, SUPPORTED_WITH_SHIZUKU,
    SUPPORTED_WITH_ROOT, READ_ONLY, UNSUPPORTED, UNKNOWN;

    /** Privilégio necessário para o status, ou null se nenhum. */
    public Privilege requiredPrivilege() {
        switch (this) {
            case SUPPORTED_WITH_PERMISSION: return Privilege.PERMISSION;
            case SUPPORTED_WITH_ADB: return Privilege.ADB;
            case SUPPORTED_WITH_SHIZUKU: return Privilege.SHIZUKU;
            case SUPPORTED_WITH_ROOT: return Privilege.ROOT;
            default: return null;
        }
    }
}
