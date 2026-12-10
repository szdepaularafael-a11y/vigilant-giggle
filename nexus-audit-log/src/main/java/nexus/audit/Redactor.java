package nexus.audit;

import java.util.regex.Pattern;

/** Remove segredos antes de qualquer registro. */
public final class Redactor {
    private Redactor() {}
    private static final Pattern KV = Pattern.compile("(?i)\\b(token|password|passwd|senha|secret|api[_-]?key|authorization|pairing[_-]?code|cookie)\\s*[=:]\\s*\\S+");
    private static final Pattern BEARER = Pattern.compile("(?i)bearer\\s+[A-Za-z0-9._~+/=-]+");
    private static final Pattern SENSITIVE_KEY = Pattern.compile("(?i).*(token|password|passwd|senha|secret|api[_-]?key|authorization|pairing|cookie).*");

    public static String text(String s) {
        if (s == null) return null;
        String r = KV.matcher(s).replaceAll("$1=***");
        return BEARER.matcher(r).replaceAll("Bearer ***");
    }
    public static String field(String key, String value) {
        return SENSITIVE_KEY.matcher(key).matches() ? "***" : text(value);
    }
}
