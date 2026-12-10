package nexus.compiler;

import nexus.model.*;
import java.util.*;

public record CompilationResult(Outcome outcome, List<Diagnostic> diagnostics, List<CommandResult> commands) {
    public boolean ok() { return outcome == Outcome.OK; }
    public Plan firstPlan() { return commands.isEmpty() ? null : commands.get(0).plan(); }

    /** Pior resultado entre os diagnósticos de severidade ERROR; OK se não houver. */
    public static Outcome worst(Collection<Diagnostic> ds) {
        Outcome w = Outcome.OK;
        for (Diagnostic d : ds) if (d.isError() && d.outcome().ordinal() < w.ordinal()) w = d.outcome();
        return w;
    }
    public String render() {
        StringBuilder sb = new StringBuilder("resultado: " + outcome.pt() + "\n");
        for (Diagnostic d : diagnostics) sb.append(d.render()).append('\n');
        for (CommandResult c : commands) if (c.plan() != null) sb.append(c.plan().explanationPt()).append('\n');
        return sb.toString();
    }
}
