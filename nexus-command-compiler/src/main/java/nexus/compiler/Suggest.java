package nexus.compiler;

import java.util.*;

final class Suggest {
    private Suggest() {}

    static int distance(String a, String b) {
        int[] prev = new int[b.length() + 1], cur = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) prev[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            cur[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int c = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                cur[j] = Math.min(Math.min(cur[j - 1] + 1, prev[j] + 1), prev[j - 1] + c);
            }
            int[] t = prev; prev = cur; cur = t;
        }
        return prev[b.length()];
    }

    static Optional<String> closest(String input, Collection<String> options) {
        String best = null; int bd = Integer.MAX_VALUE;
        for (String o : options) {
            int d = distance(input.toLowerCase(Locale.ROOT), o.toLowerCase(Locale.ROOT));
            if (d < bd) { bd = d; best = o; }
        }
        return best != null && bd <= Math.max(2, input.length() / 3) ? Optional.of(best) : Optional.empty();
    }
}
