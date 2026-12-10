# CAPABILITY_MATRIX

Status possíveis: SUPPORTED, SUPPORTED_WITH_PERMISSION/ADB/SHIZUKU/ROOT, READ_ONLY, UNSUPPORTED, UNKNOWN.
**O Capability Discovery Engine para Android NÃO foi implementado** (exige SDK). O que existe é o modelo (`CapabilitySnapshot`) e o consumo dele pelo compilador. Cada linha abaixo é o que a operação **exige**; o status real só pode ser obtido no aparelho.

| Operação | Adaptador | Risco | Capacidade exigida | Reversível |
|---|---|---|---|---|
| diag.device.info | Diagnostic RO | L0 | device.info | — |
| diag.capabilities.report | Diagnostic RO | L0 | nenhuma | — |
| diag.performance.sample | Diagnostic RO | L0 | performance.sample | — |
| diag.battery.status | Diagnostic RO | L0 | battery.status | — |
| diag.background.inventory | Diagnostic RO | L0 | usage.stats (PACKAGE_USAGE_STATS) | — |
| diag.display.info | Android Public API | L0 | display.info | — |
| diag.animation.read | Android Settings | L0 | settings.animation.read | — |
| settings.animation.scale.set | Android Settings | L2 | settings.animation.write (WRITE_SECURE_SETTINGS) | sim |
| display.color.mode.set | Android Settings | L2 | display.color.mode.write | sim |
| bg.standby.bucket.set | Shizuku | L3 | background.standby.write | sim |
| bg.app.restrict | Brevent Compat | L3 | brevent.session | sim |
| tx.rollback | Transaction Manager | L2 | — | — |

`bg.standby.bucket.set` e `bg.app.restrict` estão no catálogo, mas **nenhum perfil as usa**, pois exigem escolha explícita de aplicativos pelo usuário (sem parâmetro de alvo ainda).
