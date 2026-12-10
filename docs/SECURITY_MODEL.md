# SECURITY_MODEL

Níveis: L0 consulta; L1 simulação; L2 alteração reversível de baixo risco; L3 privilegiada com confirmação; L4 crítica, **bloqueada por padrão**.

Controles implementados e testados (`./build.sh`):
- A IA só emite texto NCL; o `RuleBasedIntentEngine` nunca emite `apply` (teste) e todo comando proposto é compilado pelo mesmo compilador. Pedido de "novo comando" vai para fila de revisão como texto, nunca código.
- O compilador nunca executa. O `ExecutionEngine` **revalida cada passo contra o catálogo**: plano forjado, operação inexistente (ex.: `shell.run`), divergência de risco/adaptador, indisponível, L4 ou consulta que muta → `REFUSED_BLOCKED`.
- Confirmação obrigatória para APPLY que muta e para ROLLBACK; sem confirmação, zero chamadas a adaptadores.
- Simulação só usa `SimulationAdapter` (saída prefixada `[SIMULADO]`); plano de simulação com adaptador real é recusado.
- Não altera sem estado anterior legível (`NO_SAFE_ROLLBACK`); verifica estado depois; em falha/timeout/cancelamento reverte o que já aplicou e reporta `FAILED_PARTIAL` se a reversão for incompleta. Reversão só vale se o estado relido bater com o anterior.
- Timeout por passo, cancelamento, log de auditoria só-anexar com redação de token/senha/Bearer/chave.

Não implementado: persistência do log e do histórico, assinatura do log, adaptadores reais (portanto nenhuma proteção específica de ADB/Shizuku/root), UI de confirmação.
