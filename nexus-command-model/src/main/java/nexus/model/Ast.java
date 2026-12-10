package nexus.model;

import java.util.*;

/** Árvore sintática abstrata da NCL. */
public final class Ast {
    private Ast() {}

    public record Arg(String value, boolean quoted, Span span) {}

    /**
     * {@code NEXUS <action> [target] [args...] [--flag[=value]...]}.
     * action é normalizada em minúsculas; target preserva a grafia original (pode ser um id de transação).
     */
    public record CommandNode(String action, String target, List<Arg> args, Map<String, String> flags, Span span) {
        public CommandNode {
            args = List.copyOf(args);
            flags = Collections.unmodifiableMap(new LinkedHashMap<>(flags));
        }
    }

    public record Program(List<CommandNode> commands) {
        public Program { commands = List.copyOf(commands); }
    }
}
