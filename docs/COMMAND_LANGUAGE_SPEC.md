# COMMAND_LANGUAGE_SPEC — NCL (Nexus Command Language)

A NCL é uma linguagem **nova**; seus comandos não são comandos do Brevent nem do Android.

## Gramática
```
program  := line*
line     := "NEXUS" action [target] (arg | flag)*     # palavras-chave sem distinção de maiúsculas
arg      := WORD | STRING                             # STRING: "..." com escapes \" e \\
flag     := "--" name [ "=" (WORD | STRING) ]
comentário: "#" até o fim da linha
```
Um STRING nunca é alvo. Linhas com erro são descartadas e reportadas; as demais seguem.

## Comandos (catálogo padrão)
| Comando | Modo do plano | Risco | Observação |
|---|---|---|---|
| `inspect device\|capabilities\|performance\|battery\|background` | QUERY | L0 | somente leitura |
| `plan profile <gaming\|battery\|fluidity\|visual\|background\|safe>` | PLAN | L0 | só texto, nunca executa |
| `plan display <vivid\|natural\|standard>` | PLAN | L0 | só texto |
| `simulate profile <p>` | SIMULATION | L1 | adaptador de simulação, nada é alterado |
| `apply profile <p> [--dry-run]` | APPLY (ou SIMULATION com `--dry-run`) | L2+ | exige confirmação se alterar algo |
| `rollback <last\|tx-N>` | ROLLBACK | L2 | exige confirmação |
| `explain permissions <operation-id>` | EXPLAIN | L0 | |
| `diagnose command "<texto>"` | EXPLAIN | L0 | compila o texto interno sem executar; sem aninhamento |

## Resultados distintos
SYNTAX_ERROR, UNKNOWN_COMMAND, INVALID_ARGUMENT, BLOCKED, UNSUPPORTED, PERMISSION_MISSING, OK (compilado) e EXECUTED (execução concluída, só no runtime).
Códigos: NCL-E000..E002 sintaxe; E100 desconhecido; E101/E110–E113 argumentos; E200/E201 capacidade; E300 permissão; E400 política; I001–I004 avisos.

## Regras de capacidade
- Capacidade ausente do snapshot = UNKNOWN = **não presumida funcional** (E201).
- `SUPPORTED_WITH_*` só vale se o privilégio/permissão específica foi concedido.
- Em PLAN/SIMULATION, indisponibilidades viram avisos e cada passo mostra sua disponibilidade; em QUERY/APPLY/ROLLBACK viram erros e **nenhum plano é gerado**.
