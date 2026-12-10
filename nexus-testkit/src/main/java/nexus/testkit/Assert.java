package nexus.testkit;

import java.util.Objects;

public final class Assert {
    private Assert() {}
    public static void isTrue(boolean c, String msg) { if (!c) throw new AssertionError(msg); }
    public static void isTrue(boolean c) { isTrue(c, "esperado true"); }
    public static void isFalse(boolean c, String msg) { if (c) throw new AssertionError(msg); }
    public static void isFalse(boolean c) { isFalse(c, "esperado false"); }
    public static void eq(Object expected, Object actual) {
        if (!Objects.equals(expected, actual))
            throw new AssertionError("esperado <" + expected + "> mas foi <" + actual + ">");
    }
    public static void eq(Object expected, Object actual, String msg) {
        if (!Objects.equals(expected, actual))
            throw new AssertionError(msg + ": esperado <" + expected + "> mas foi <" + actual + ">");
    }
    public static void fail(String msg) { throw new AssertionError(msg); }
}
