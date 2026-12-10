package nexus.parser;

import nexus.lexer.*;
import nexus.model.*;
import java.util.*;

/**
 * Gramática (ver COMMAND_LANGUAGE_SPEC.md):
 * <pre>
 * program  := line*
 * line     := "NEXUS" action [target] (arg | flag)*
 * arg      := WORD | STRING
 * flag     := "--" name [ "=" (WORD | STRING) ]
 * </pre>
 * Linhas com erro são descartadas do programa (e reportadas); as demais continuam válidas.
 */
public final class Parser {
    private Parser() {}

    public static ParseResult parse(String source) {
        LexResult lr = Lexer.lex(source);
        List<Diagnostic> diags = new ArrayList<>(lr.diagnostics());
        List<Ast.CommandNode> cmds = new ArrayList<>();
        List<Token> line = new ArrayList<>();
        for (Token t : lr.tokens()) {
            if (t.type() == TokenType.NEWLINE || t.type() == TokenType.EOF) {
                if (!line.isEmpty()) { parseLine(line, cmds, diags); line = new ArrayList<>(); }
            } else line.add(t);
        }
        return new ParseResult(new Ast.Program(cmds), List.copyOf(diags));
    }

    private static void parseLine(List<Token> t, List<Ast.CommandNode> cmds, List<Diagnostic> diags) {
        Token first = t.get(0);
        if (first.type() != TokenType.WORD || !first.text().equalsIgnoreCase("NEXUS")) {
            diags.add(Diagnostic.error(DiagnosticCode.MISSING_NEXUS_KEYWORD,
                    "o comando deve começar com NEXUS, mas começa com '" + first.text() + "'",
                    "Escreva: NEXUS " + (first.type() == TokenType.WORD ? first.text() : "<ação> <alvo>"), first.span()));
            return;
        }
        if (t.size() < 2 || t.get(1).type() != TokenType.WORD) {
            diags.add(Diagnostic.error(DiagnosticCode.UNEXPECTED_TOKEN,
                    "esperada uma ação depois de NEXUS (ex.: inspect, plan, simulate, apply, rollback, explain, diagnose)",
                    "Exemplo: NEXUS inspect device", t.size() < 2 ? first.span() : t.get(1).span()));
            return;
        }
        String action = t.get(1).text().toLowerCase(Locale.ROOT);
        String target = null;
        List<Ast.Arg> args = new ArrayList<>();
        Map<String, String> flags = new LinkedHashMap<>();
        boolean bad = false;
        boolean targetTaken = false;
        for (int k = 2; k < t.size(); k++) {
            Token x = t.get(k);
            switch (x.type()) {
                case WORD:
                    if (!targetTaken) { target = x.text(); targetTaken = true; }
                    else args.add(new Ast.Arg(x.text(), false, x.span()));
                    break;
                case STRING:
                    targetTaken = true; // string nunca é alvo: o alvo fica ausente
                    args.add(new Ast.Arg(x.text(), true, x.span()));
                    break;
                case FLAG:
                    if (flags.containsKey(x.text())) {
                        diags.add(Diagnostic.error(DiagnosticCode.DUPLICATE_FLAG, "flag --" + x.text() + " repetida",
                                "Remova a repetição.", x.span()));
                        bad = true;
                    } else flags.put(x.text(), x.value());
                    break;
                default:
                    break;
            }
        }
        if (!bad) cmds.add(new Ast.CommandNode(action, target, args, flags, first.span()));
    }
}
