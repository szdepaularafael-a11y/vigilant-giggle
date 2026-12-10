package nexus.parser;

import nexus.model.*;
import nexus.testkit.*;

public class ParserTest {
    @Test void parsesActionTargetArgsAndFlags() {
        ParseResult r = Parser.parse("NEXUS apply profile gaming --dry-run");
        Assert.isFalse(r.hasErrors());
        Ast.CommandNode n = r.program().commands().get(0);
        Assert.eq("apply", n.action());
        Assert.eq("profile", n.target());
        Assert.eq("gaming", n.args().get(0).value());
        Assert.isTrue(n.flags().containsKey("dry-run"));
    }
    @Test void keywordsAreCaseInsensitive() {
        Ast.CommandNode n = Parser.parse("nexus INSPECT Device").program().commands().get(0);
        Assert.eq("inspect", n.action());
    }
    @Test void multipleLinesAndBlankLines() {
        ParseResult r = Parser.parse("NEXUS inspect device\n\n# x\nNEXUS inspect battery\n");
        Assert.eq(2, r.program().commands().size());
    }
    @Test void missingNexusKeyword() {
        ParseResult r = Parser.parse("inspect device");
        Assert.eq(DiagnosticCode.MISSING_NEXUS_KEYWORD, r.diagnostics().get(0).code());
        Assert.eq(0, r.program().commands().size());
    }
    @Test void missingAction() {
        ParseResult r = Parser.parse("NEXUS");
        Assert.eq(DiagnosticCode.UNEXPECTED_TOKEN, r.diagnostics().get(0).code());
    }
    @Test void quotedFirstArgIsNotATarget() {
        Ast.CommandNode n = Parser.parse("NEXUS diagnose \"profile gaming\"").program().commands().get(0);
        Assert.eq(null, n.target());
        Assert.isTrue(n.args().get(0).quoted());
    }
    @Test void duplicateFlagDropsTheLineButKeepsOthers() {
        ParseResult r = Parser.parse("NEXUS apply profile safe --dry-run --dry-run\nNEXUS inspect device");
        Assert.eq(DiagnosticCode.DUPLICATE_FLAG, r.diagnostics().get(0).code());
        Assert.eq(1, r.program().commands().size());
    }
}
