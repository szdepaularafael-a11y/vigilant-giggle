package nexus.intent;

import nexus.compiler.Compiler;
import nexus.model.*;
import nexus.testkit.*;
import java.util.*;

public class IntentEngineTest {
    final RuleBasedIntentEngine e = new RuleBasedIntentEngine();
    final IntentPipeline pipe = new IntentPipeline(e, new Compiler());

    static final String[] PHRASES = {
        "Otimize meu celular para jogos sem desativar notificações importantes.",
        "Identifique o que está consumindo bateria e proponha uma otimização.",
        "Crie um perfil de desempenho para jogos.",
        "Mostre todas as configurações visuais que meu aparelho realmente permite alterar.",
        "Reduza atividades desnecessárias em segundo plano.",
        "Analise a fluidez do sistema e identifique possíveis gargalos.",
        "Explique quais modificações precisam de ADB, Shizuku ou root.",
        "Desfaça as alterações aplicadas pelo último perfil.",
        "Crie um comando técnico novo para uma operação que ainda não existe no catálogo.",
        "quero cores mais vívidas",
        "blablabla"
    };

    @Test void everyProposedCommandIsValidNclAndNeverAnApply() {
        for (String p : PHRASES) {
            IntentPipeline.Result r = pipe.run(p, CapabilitySnapshot.empty());
            Assert.isFalse(r.proposal().commands().isEmpty() && r.proposal().reviewQueue().isEmpty(), p);
            for (int i = 0; i < r.proposal().commands().size(); i++) {
                String cmd = r.proposal().commands().get(i);
                Assert.isFalse(cmd.toLowerCase().startsWith("nexus apply"), "a IA não pode propor aplicar: " + cmd);
                Outcome o = r.compiled().get(i).outcome();
                Assert.isTrue(o != Outcome.SYNTAX_ERROR && o != Outcome.UNKNOWN_COMMAND && o != Outcome.INVALID_ARGUMENT,
                        "comando inventado pela IA: " + cmd + " -> " + o);
            }
        }
    }
    @Test void gamingDoesNotPromiseFpsAndAsksAboutNotifications() {
        IntentProposal p = e.interpret(PHRASES[0]);
        Assert.isTrue(p.commands().contains("NEXUS plan profile gaming"));
        Assert.isTrue(p.rationalePt().contains("não promete aumento de FPS"));
        Assert.isFalse(p.questions().isEmpty());
    }
    @Test void backgroundAsksWhichAppsToPreserve() {
        Assert.isFalse(e.interpret(PHRASES[4]).questions().isEmpty());
    }
    @Test void undoMapsToRollback() {
        Assert.isTrue(e.interpret(PHRASES[7]).commands().contains("NEXUS rollback last"));
    }
    @Test void newCommandRequestGoesToReviewQueueAsTextOnly() {
        IntentProposal p = e.interpret(PHRASES[8]);
        Assert.eq(1, p.reviewQueue().size());
        Assert.isTrue(p.commands().isEmpty());
    }
    @Test void permissionQuestionCanReferenceAnOperationId() {
        IntentProposal p = e.interpret("explique as permissoes de settings.animation.scale.set");
        Assert.isTrue(p.commands().contains("NEXUS explain permissions settings.animation.scale.set"));
        IntentPipeline.Result r = pipe.run("explique as permissoes de settings.animation.scale.set", CapabilitySnapshot.empty());
        Assert.eq(Outcome.OK, r.compiled().get(r.compiled().size() - 1).outcome());
    }
    @Test void unknownIntentFallsBackToCapabilitiesAndAsks() {
        IntentProposal p = e.interpret("blablabla");
        Assert.eq(List.of("NEXUS inspect capabilities"), p.commands());
        Assert.isFalse(p.questions().isEmpty());
        Assert.isTrue(p.confidence() < 0.3);
    }
    @Test void accentsAreIgnored() {
        Assert.isTrue(e.interpret("diagnóstico").commands().contains("NEXUS plan profile safe"));
        Assert.isTrue(e.interpret("diagnostico").commands().contains("NEXUS plan profile safe"));
    }
}
