# IMPLEMENTATION_PLAN (próximos passos)
1. Num ambiente com Android SDK + Gradle + acesso a Maven Central/Google Maven: criar projeto Android (Kotlin/Compose) consumindo os módulos JVM como bibliotecas (podem ser convertidos para Kotlin ou mantidos em Java).
2. Capability Discovery: implementar sondas no aparelho (Build, Display, BatteryManager, UsageStatsManager, Settings.Global, Shizuku, ADB) registrando evidência real, preenchendo `CapabilitySnapshot`.
3. Adaptadores reais, um por vez, cada um com teste instrumentado em aparelho: Diagnostic RO → Public API → Settings (animações) → Shizuku → ADB → Brevent Compat.
4. Persistir `TransactionManager` e `AuditLog` (Room/arquivo).
5. UI Compose: editor com realce, campo natural, Validar/Simular/Planejar/Executar, diálogo de confirmação que mostra o Plan, histórico com `TxFilter`, comparação antes/depois (`StepResult.before/after`).
6. Interoperar com o Brevent apenas por superfícies estáveis, após análise dinâmica.
7. Build debug → testes em aparelho → release assinado com chave do desenvolvedor.
