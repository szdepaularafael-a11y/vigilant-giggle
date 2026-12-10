package nexus.intent;

import nexus.compiler.CompilationResult;
import nexus.compiler.Compiler;
import nexus.model.CapabilitySnapshot;
import java.util.ArrayList;
import java.util.List;

/**
 * Entrada → intenção → compilação de CADA comando proposto. Termina no plano: a execução
 * é uma etapa posterior, separada, que exige autorização do usuário.
 */
public final class IntentPipeline {
    public record Result(IntentProposal proposal, List<CompilationResult> compiled) {}

    private final IntentEngine engine;
    private final Compiler compiler;

    public IntentPipeline(IntentEngine engine, Compiler compiler) { this.engine = engine; this.compiler = compiler; }

    public Result run(String text, CapabilitySnapshot snap) {
        IntentProposal p = engine.interpret(text);
        List<CompilationResult> out = new ArrayList<>();
        for (String c : p.commands()) out.add(compiler.compile(c, snap));
        return new Result(p, out);
    }
}
