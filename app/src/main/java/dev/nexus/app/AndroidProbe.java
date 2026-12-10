package dev.nexus.app;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.hardware.display.DisplayManager;
import android.os.BatteryManager;
import android.os.Build;
import android.view.Display;
import nexus.model.Capability;
import nexus.model.CapabilitySnapshot;
import nexus.model.CapabilityStatus;

/** Descoberta REAL e mínima: só marca SUPPORTED o que foi efetivamente lido neste aparelho. O resto fica UNKNOWN. */
final class AndroidProbe {
    private AndroidProbe() {}

    static CapabilitySnapshot probe(Context c) {
        CapabilitySnapshot s = CapabilitySnapshot.empty();
        s = s.with(new Capability("device.info", CapabilityStatus.SUPPORTED,
                "Build lido: " + Build.MANUFACTURER + " " + Build.MODEL + ", API " + Build.VERSION.SDK_INT, null));
        Intent b = c.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (b != null && b.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) >= 0) {
            s = s.with(new Capability("battery.status", CapabilityStatus.SUPPORTED,
                    "ACTION_BATTERY_CHANGED retornou nível " + b.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) + "%", null));
        }
        DisplayManager dm = (DisplayManager) c.getSystemService(Context.DISPLAY_SERVICE);
        Display d = dm == null ? null : dm.getDisplay(Display.DEFAULT_DISPLAY);
        if (d != null) {
            s = s.with(new Capability("display.info", CapabilityStatus.SUPPORTED,
                    "Display padrão lido, taxa anunciada " + d.getRefreshRate() + " Hz", null));
        }
        return s;
    }
}
