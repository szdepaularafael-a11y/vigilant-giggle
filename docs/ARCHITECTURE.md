# ARCHITECTURE

Fluxo: texto → Lexer → Parser(AST) → Compiler(catálogo, tipos, capacidades, política) → Plan → [confirmação] → ExecutionEngine → Adapter → verificação → TransactionManager/AuditLog.
Linguagem natural: IntentEngine → comandos NCL sugeridos → mesmo Compiler.

## Módulos (Java 17, sem dependências externas)
| Módulo | Estado |
|---|---|
| nexus-command-model | implementado (tipos, AST, diagnósticos, snapshot) |
| nexus-command-lexer / parser | implementado + testes |
| nexus-command-compiler | implementado + testes (catálogo, perfis, autocompletar, explicações em pt-BR) |
| nexus-intent-engine | implementado: motor local por regras + pipeline; interface pronta para modelo local/externo opcional |
| nexus-execution-runtime | implementado: engine + SimulationAdapter + contrato `ExecutionAdapter` |
| nexus-transaction-manager | implementado (memória) |
| nexus-audit-log | implementado (memória) |
| nexus-testkit | auxiliar de testes (JUnit indisponível aqui) |
| nexus-capability-discovery, nexus-android-adapter, nexus-adb-adapter, nexus-shizuku-adapter, nexus-root-adapter, nexus-brevent-compatibility, nexus-ui, nexus-diagnostics, nexus-execution-planner | **não criados** (dependem do SDK Android; planejamento hoje vive no compilador) |
