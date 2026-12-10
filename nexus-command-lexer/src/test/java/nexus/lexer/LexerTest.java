package nexus.lexer;

import nexus.model.DiagnosticCode;
import nexus.testkit.*;
import java.util.List;

public class LexerTest {
    private static List<Token> toks(String s) { return Lexer.lex(s).tokens(); }

    @Test void wordsAndFlags() {
        List<Token> t = toks("NEXUS apply profile gaming --dry-run");
        Assert.eq(TokenType.WORD, t.get(0).type());
        Assert.eq("gaming", t.get(3).text());
        Assert.eq(TokenType.FLAG, t.get(4).type());
        Assert.eq("dry-run", t.get(4).text());
        Assert.eq(TokenType.EOF, t.get(5).type());
    }
    @Test void flagWithValueAndQuotedValue() {
        List<Token> t = toks("--a=1 --b=\"x y\"");
        Assert.eq("1", t.get(0).value());
        Assert.eq("x y", t.get(1).value());
    }
    @Test void stringWithEscapes() {
        Token s = toks("\"a \\\"b\\\" c\\\\\"").get(0);
        Assert.eq(TokenType.STRING, s.type());
        Assert.eq("a \"b\" c\\", s.text());
    }
    @Test void commentsAreSkippedAndNewlinesKept() {
        List<Token> t = toks("NEXUS inspect device # comentário\nNEXUS inspect battery");
        long nl = t.stream().filter(x -> x.type() == TokenType.NEWLINE).count();
        Assert.eq(1L, nl);
        Assert.eq(8, t.size()); // 3 palavras + NL + 3 palavras + EOF
    }
    @Test void unterminatedStringIsReported() {
        LexResult r = Lexer.lex("NEXUS diagnose command \"abc");
        Assert.eq(1, r.diagnostics().size());
        Assert.eq(DiagnosticCode.UNTERMINATED_STRING, r.diagnostics().get(0).code());
    }
    @Test void bareDoubleDashIsReported() {
        LexResult r = Lexer.lex("NEXUS inspect device --");
        Assert.eq(DiagnosticCode.UNEXPECTED_TOKEN, r.diagnostics().get(0).code());
    }
    @Test void positionsAreTracked() {
        List<Token> t = toks("a\n  bb");
        Assert.eq(2, t.get(2).span().line());
        Assert.eq(3, t.get(2).span().column());
    }
    @Test void nullAndEmptyInput() {
        Assert.eq(1, Lexer.lex(null).tokens().size());
        Assert.eq(1, Lexer.lex("").tokens().size());
    }
}
