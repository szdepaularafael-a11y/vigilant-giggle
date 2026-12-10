package nexus.lexer;

import nexus.model.*;
import java.util.*;

/**
 * Léxico da NCL: palavras, strings entre aspas ("..." com escapes \" e \\), flags (--nome[=valor]),
 * comentários (# até o fim da linha) e quebras de linha.
 */
public final class Lexer {
    private final String src;
    private int i = 0, line = 1, col = 1;
    private final List<Token> out = new ArrayList<>();
    private final List<Diagnostic> diags = new ArrayList<>();

    private Lexer(String src) { this.src = src; }

    public static LexResult lex(String src) {
        Lexer lx = new Lexer(src == null ? "" : src);
        lx.run();
        return new LexResult(List.copyOf(lx.out), List.copyOf(lx.diags));
    }

    private static boolean wordChar(char c) { return !Character.isWhitespace(c) && c != '"'; }

    private void adv() { i++; col++; }

    private void run() {
        int n = src.length();
        while (i < n) {
            char c = src.charAt(i);
            if (c == '\n') {
                out.add(new Token(TokenType.NEWLINE, "\n", null, new Span(i, 1, line, col)));
                i++; line++; col = 1;
                continue;
            }
            if (Character.isWhitespace(c)) { adv(); continue; }
            if (c == '#') { while (i < n && src.charAt(i) != '\n') adv(); continue; }
            int start = i, sl = line, sc = col;
            if (c == '"') {
                String s = readString(sl, sc, start);
                if (s != null) out.add(new Token(TokenType.STRING, s, null, new Span(start, i - start, sl, sc)));
                continue;
            }
            if (c == '-' && i + 1 < n && src.charAt(i + 1) == '-') {
                adv(); adv();
                int ns = i;
                while (i < n && wordChar(src.charAt(i)) && src.charAt(i) != '=') adv();
                String name = src.substring(ns, i);
                String value = null;
                boolean ok = true;
                if (i < n && src.charAt(i) == '=') {
                    adv();
                    if (i < n && src.charAt(i) == '"') {
                        value = readString(sl, sc, i);
                        ok = value != null;
                    } else {
                        int vs = i;
                        while (i < n && wordChar(src.charAt(i))) adv();
                        value = src.substring(vs, i);
                    }
                }
                if (name.isEmpty()) {
                    diags.add(Diagnostic.error(DiagnosticCode.UNEXPECTED_TOKEN, "flag sem nome ('--')",
                            "Use --nome ou --nome=valor, por exemplo --dry-run.", new Span(start, i - start, sl, sc)));
                } else if (ok) {
                    out.add(new Token(TokenType.FLAG, name.toLowerCase(Locale.ROOT), value, new Span(start, i - start, sl, sc)));
                }
                continue;
            }
            while (i < n && wordChar(src.charAt(i))) adv();
            out.add(new Token(TokenType.WORD, src.substring(start, i), null, new Span(start, i - start, sl, sc)));
        }
        out.add(new Token(TokenType.EOF, "", null, new Span(i, 0, line, col)));
    }

    /** Lê uma string a partir da aspa de abertura. Retorna null (e emite diagnóstico) se não terminada. */
    private String readString(int sl, int sc, int start) {
        int n = src.length();
        StringBuilder sb = new StringBuilder();
        adv(); // aspa de abertura
        while (i < n) {
            char d = src.charAt(i);
            if (d == '\n') break;
            if (d == '\\' && i + 1 < n && (src.charAt(i + 1) == '"' || src.charAt(i + 1) == '\\')) {
                sb.append(src.charAt(i + 1)); adv(); adv(); continue;
            }
            if (d == '"') { adv(); return sb.toString(); }
            sb.append(d); adv();
        }
        diags.add(Diagnostic.error(DiagnosticCode.UNTERMINATED_STRING, "string sem aspas de fechamento",
                "Feche a string com \" antes do fim da linha.", new Span(start, i - start, sl, sc)));
        return null;
    }
}
