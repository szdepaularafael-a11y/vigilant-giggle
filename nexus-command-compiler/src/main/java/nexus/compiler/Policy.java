package nexus.compiler;

/** Política de compilação. Nível 4 é bloqueado por padrão. */
public record Policy(boolean allowLevel4) {
    public static final Policy DEFAULT = new Policy(false);
}
