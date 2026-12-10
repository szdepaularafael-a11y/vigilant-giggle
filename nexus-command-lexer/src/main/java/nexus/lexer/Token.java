package nexus.lexer;

import nexus.model.Span;

/** Para FLAG, {@code text} é o nome (sem "--") e {@code value} o valor após "=", ou null. */
public record Token(TokenType type, String text, String value, Span span) {}
