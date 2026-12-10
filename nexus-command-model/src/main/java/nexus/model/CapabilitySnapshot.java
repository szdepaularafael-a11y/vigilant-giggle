package nexus.model;

import java.util.*;

/** Estado imutável das capacidades e dos privilégios efetivamente concedidos. */
public final class CapabilitySnapshot {
    private final Map<String, Capability> caps;
    private final Set<Privilege> granted;
    private final Set<String> grantedPermissions;

    private CapabilitySnapshot(Map<String, Capability> caps, Set<Privilege> granted, Set<String> perms) {
        this.caps = Collections.unmodifiableMap(new LinkedHashMap<>(caps));
        EnumSet<Privilege> g = EnumSet.noneOf(Privilege.class);
        g.addAll(granted);
        this.granted = Collections.unmodifiableSet(g);
        this.grantedPermissions = Collections.unmodifiableSet(new LinkedHashSet<>(perms));
    }

    public static CapabilitySnapshot empty() {
        return new CapabilitySnapshot(Map.of(), Set.of(), Set.of());
    }

    public CapabilitySnapshot with(Capability c) {
        Map<String, Capability> m = new LinkedHashMap<>(caps);
        m.put(c.id(), c);
        return new CapabilitySnapshot(m, granted, grantedPermissions);
    }

    public CapabilitySnapshot grant(Privilege p) {
        EnumSet<Privilege> g = EnumSet.noneOf(Privilege.class);
        g.addAll(granted);
        g.add(p);
        return new CapabilitySnapshot(caps, g, grantedPermissions);
    }

    /** Registra uma permissão Android específica efetivamente concedida (ex.: android.permission.WRITE_SECURE_SETTINGS). */
    public CapabilitySnapshot grantPermission(String permission) {
        Set<String> p = new LinkedHashSet<>(grantedPermissions);
        p.add(permission);
        return new CapabilitySnapshot(caps, granted, p);
    }

    /** Verdadeiro se o que a capacidade exige (permissão específica, ADB, Shizuku ou root) está concedido. */
    public boolean isSatisfied(Capability c) {
        Privilege need = c.status().requiredPrivilege();
        if (need == null) return true;
        if (need == Privilege.PERMISSION)
            return c.requiredPermission() != null && grantedPermissions.contains(c.requiredPermission());
        return granted.contains(need);
    }

    /** Capacidade ausente do snapshot é UNKNOWN: nunca presumida como funcional. */
    public Capability get(String id) {
        Capability c = caps.get(id);
        return c != null ? c : new Capability(id, CapabilityStatus.UNKNOWN, "", null);
    }

    public boolean has(Privilege p) { return granted.contains(p); }
    public Set<Privilege> granted() { return granted; }
    public Collection<Capability> all() { return caps.values(); }
}
