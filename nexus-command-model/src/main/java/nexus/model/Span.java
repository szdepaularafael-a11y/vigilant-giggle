package nexus.model;

public record Span(int offset, int length, int line, int column) {
    public static final Span NONE = new Span(0, 0, 0, 0);
    @Override public String toString() { return line == 0 ? "-" : line + ":" + column; }
}
