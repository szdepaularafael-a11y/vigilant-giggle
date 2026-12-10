package dev.nexus.app;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.hardware.display.DisplayManager;
import android.os.BatteryManager;
import android.os.Build;
import android.view.Display;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import nexus.model.AdapterKind;
import nexus.model.Capability;
import nexus.model.CapabilitySnapshot;
import nexus.runtime.ExecutionAdapter;

/** Adaptadores SOMENTE LEITURA reais. Não alteram nada no aparelho. */
final class AndroidAdapters {
    private AndroidAdapters() {}

    abstract static class ReadOnly implements ExecutionAdapter {
        @Override public Optional<String> readCurrent(String op, Map<String, String> p) { return Optional.empty(); }
        @Override public boolean verify(String op, Map<String, String> p) { return true; }
        @Override public boolean restore(String op, Map<String, String> p, String previous) { return false; }
    }

    static final class Diagnostic extends ReadOnly {
        private final Context ctx; private final CapabilitySnapshot snap;
        private static final Set<String> OPS = Set.of("diag.device.info", "diag.battery.status", "diag.capabilities.report");
        Diagnostic(Context ctx, CapabilitySnapshot snap) { this.ctx = ctx; this.snap = snap; }
        @Override public AdapterKind kind() { return AdapterKind.DIAGNOSTIC_READ_ONLY; }
        @Override public boolean supports(String op) { return OPS.contains(op); }
        @Override public String execute(String op, Map<String, String> p) {
            switch (op) {
                case "diag.device.info":
                    return Build.MANUFACTURER + " " + Build.MODEL + " | Android " + Build.VERSION.RELEASE
                            + " (API " + Build.VERSION.SDK_INT + ") | ABIs " + String.join(",", Build.SUPPORTED_ABIS);
                case "diag.battery.status": {
                    Intent b = ctx.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
                    if (b == null) throw new IllegalStateException("bateria indisponível");
                    int t = b.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Integer.MIN_VALUE);
                    return "nível " + b.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) + "% | status " + b.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                            + " | temperatura " + (t == Integer.MIN_VALUE ? "não exposta" : (t / 10.0) + " °C");
                }
                default: {
                    StringBuilder sb = new StringBuilder();
                    for (Capability c : snap.all()) sb.append(c.id()).append(" = ").append(c.status()).append(" (").append(c.evidence()).append(")\n");
                    sb.append("Demais capacidades: UNKNOWN (não validadas neste aparelho).");
                    return sb.toString();
                }
            }
        }
    }

    static final class Display_ extends ReadOnly {
        private final Context ctx;
        Display_(Context ctx) { this.ctx = ctx; }
        @Override public AdapterKind kind() { return AdapterKind.ANDROID_PUBLIC_API; }
        @Override public boolean supports(String op) { return op.equals("diag.display.info"); }
        @Override public String execute(String op, Map<String, String> p) {
            DisplayManager dm = (DisplayManager) ctx.getSystemService(Context.DISPLAY_SERVICE);
            Display d = dm.getDisplay(Display.DEFAULT_DISPLAY);
            StringBuilder sb = new StringBuilder("taxa atual anunciada: " + d.getRefreshRate() + " Hz\nmodos expostos pelo sistema:");
            for (Display.Mode m : d.getSupportedModes())
                sb.append("\n  ").append(m.getPhysicalWidth()).append("x").append(m.getPhysicalHeight()).append(" @ ").append(m.getRefreshRate()).append(" Hz");
            return sb.toString();
        }
    }
}
