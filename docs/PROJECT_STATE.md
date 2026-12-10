# PROJECT_STATE — Brevent 2.0 / NEXUS AI Command Engine

## Entregue e verificado
- Auditoria do APK (APK_AUDIT.md).
- Núcleo JVM completo e testado: **83 testes passando** (`./build.sh`; compila com `-Xlint:all -Werror`).
- Documentos: ARCHITECTURE, COMMAND_LANGUAGE_SPEC, CAPABILITY_MATRIX, SECURITY_MODEL, IMPLEMENTATION_PLAN.

## NÃO entregue (limitações reais)
- **APK de teste: não gerado.** O ambiente não tem Android SDK e bloqueia Maven Central e Gradle Plugin Portal (Kotlin/Compose/AndroidX não baixam). Nenhum APK foi compilado, instalado ou testado em aparelho.
- UI Kotlin/Compose, descoberta de capacidades no aparelho, adaptadores Android/ADB/Shizuku/root/Brevent: não implementados.
- Nenhum comando do catálogo está `EXECUTABLE` (um teste garante isso): todos estão `COMPILES`.
- Os testes de execução usam um aparelho falso em memória; o comportamento em Android real não foi validado.
- Não modifiquei o APK do Brevent (ofuscado, sem código-fonte; ver auditoria).

## Como compilar e testar
`cd nexus && ./build.sh` (requer só JDK 17+). Sem Gradle/Maven.
