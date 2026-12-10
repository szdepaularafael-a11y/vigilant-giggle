# APK_AUDIT — Brevent 4.2.32.1 (Fase A)

Origem: arquivo fornecido pelo usuário (APKPure). SHA-256 do APK: `c22d29e8297c48df1308b965873b01b9f7973a309db12626650d72f66805c4a7`.

## Identidade
- Pacote `me.piebridge.brevent`, versionName 4.2.32.1, versionCode 541, minSdk 23, targetSdk 37.
- Assinatura v1/v2/v3 presentes. Certificado: CN=Liu DongMiao, OU=piebridge.me, TianJin, CN. SHA-256 do cert: `B7AB38FA38C82EF3CB28B1F9044C0360794ABF109BCB2CE97E8AD939D736BD1F`.
- **Qualquer APK modificado terá outra assinatura e NÃO será o Brevent original**; não pode ser apresentado como tal e não receberá atualizações dele.
- Aplicação: `me.piebridge.brevent.ui.JianyuApplication`, `allowBackup=false`, `extractNativeLibs=false`.

## Permissões (13)
ACCESS_LOCAL_NETWORK, ACCESS_NETWORK_STATE, DUMP, FOREGROUND_SERVICE, INTERNET, PACKAGE_USAGE_STATS, POST_NOTIFICATIONS, QUERY_ALL_PACKAGES, READ_LOGS, RECEIVE_BOOT_COMPLETED, WRITE_SECURE_SETTINGS, INSTALL_SHORTCUT, com.android.vending.BILLING.
DUMP, READ_LOGS e WRITE_SECURE_SETTINGS só são concedidas via ADB/privilégio, não por diálogo.

## Componentes
- Activities: BreventActivity (MAIN, exportada), BreventCmd (exportada; ações `me.piebridge.brevent.intent.action.COMMAND` e `.DEVELOPER`), BreventShortcutInstant (exportada), BreventSettings, BreventLauncher, BreventGuide, BreventOps, BreventOps2, BreventLicenses, NativeActivity, WxApiActivity (pagamento, exportada).
- Serviço: BreventIntentService.
- Receivers: BreventServerReceiver (exige DEVICE_POWER; ações HOME_TID, ADD_PACKAGE, BREVENT), BreventBootReceiver, BreventDirectBootReceiver, BreventUsbReceiver, PairReceiver (não exportado, ação PAIR), ProfileInstallReceiver.
- Providers: BreventBinderProvider (exige DEVICE_POWER; recebe o Binder do servidor via `call("sendBinder")`), StatsFileProvider, InitializationProvider.

## Bibliotecas nativas (4 ABIs: arm64-v8a, armeabi-v7a, x86, x86_64)
- `libbrevent.so` (~18 KB): **executável** ELF (linker). Supervisor que reinicia o worker do servidor, contexto SELinux `u:r:shell:s0`, usa `logcat` com tags BreventLoader/BreventServer.
- `libspake2.so` (~10 KB): JNI de `me.piebridge.Spake2` (init, generate, process, hkdf) — pareamento SPAKE2.
- `libreader.so` (~75 KB).

## Arquitetura de comunicação (inferida do código decompilado)
1. A UI gera `brevent.sh` e o usuário/ADB o executa: `app_process /system/bin me.piebridge.brevent.server.BreventServer bootstrap` com `CLASSPATH` apontando para o próprio APK. O servidor roda como UID shell (2000).
2. O servidor (`BreventServer` → `server.m` → `HandlerC0645b`) usa APIs ocultas (`ActivityManagerNative.forceStopPackage`, `setAppStandbyBucket`) para gerenciar apps em segundo plano.
3. O servidor devolve um Binder à UI via `BreventBinderProvider.call("sendBinder")`; também abre `ServerSocket` na porta 59526 em modo ligado a um endereço configurável.
4. Eventos servidor→UI via broadcasts `me.piebridge.brevent.intent.action.*` (BREVENTED, ADD_PACKAGE, WORKING...).
5. Pareamento ADB sem fio via `PairReceiver` + SPAKE2.

## Viabilidade de modificar o APK
- O código é **fortemente ofuscado** (classes `a`, `AUX`, `C0654h`, `HandlerC0645b` com 4780 linhas). jadx gerou 1144 arquivos Java, mas não é um projeto-fonte recompilável.
- Não há código-fonte autorizado fornecido. **Conclusão:** não recomendo repackaging/smali do APK. Recomendo um app **companheiro** (Nexus) que usa seus próprios adaptadores e, no máximo, integra com o Brevent por superfícies estáveis (ex.: `BreventCmd` com `COMMAND`, hoje só aceita `launch-instant`/`launch-gms`). Interoperar com o protocolo interno do Binder exigiria engenharia reversa adicional e quebra a cada versão.
- Compatibilidade de ABI: libs presentes para 4 ABIs; minSdk 23.

## Pendências desta auditoria
Não foi feita análise dinâmica (sem aparelho), nem mapeamento completo de mensagens de erro nem do formato do Binder.
