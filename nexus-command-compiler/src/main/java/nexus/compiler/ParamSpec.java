package nexus.compiler;

import java.util.List;

public record ParamSpec(String name, ParamType type, List<String> enumValues, boolean required) {
    public ParamSpec { enumValues = List.copyOf(enumValues); }
    public static ParamSpec enumOf(String name, List<String> values) { return new ParamSpec(name, ParamType.ENUM, values, true); }
    public static ParamSpec of(String name, ParamType t) { return new ParamSpec(name, t, List.of(), true); }
}
