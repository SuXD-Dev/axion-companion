# CONTEXT — AxionApp v2.1.1

> Para qualquer IA/pessoa que continue este trabalho. Registra decisões, o que NÃO foi
> verificado e pendências. Versão do app mora em UM lugar: `app/build.gradle.kts` (`versionName`).
> 
> **v2.1.0 — EXPRESSIVE**: 8 skins (novas: KIMI `#007CFF` brand book Moonshot, QWEN `#615CED`
> oficial, ZAI `#1F8AFF` dark-first, ZCODE mono/harness), Live Blur OneUI (`theme/LiveBlur.kt`,
> RenderEffect direto — minSdk 31), Modo Code com 5 designs (`theme/CodeDesign.kt`) + aprovação
> `RUN:` via `POST /api/step`, Terminal (`terminal/TerminalSession.kt` — parser ANSI incremental
> + LocalShell; remoto usa /api/term/*), Tools = MCPs/Skills/Plugins no prompt (DataStore local,
> NÃO vai no blob do site), auto-resume do stream (1 retomada silenciosa por turno, badge ⤾),
> ícone novo (monograma Λ), partículas no envio, `SkinTraits.assistantMark` + `userMaxWidth`.
> **axiond 1.0.1** (repo Axion): heartbeat SSE `: hb` + mutex de write, Connection: close honesto,
> close_grace (FIN+dreno), try/catch que impede daemon-morre-por-exceção, TCP keepalive/NODELAY;
> `COLD.sh` virou `start.sh` com `--app` (App Only, sem site) + wake-lock.
>
> **v2.0.0 — sistema de SKINS**: EraPreset foi substituído por `Skin` (OPEN/CRAIL/SPARK/AXION).
> Referências de design extraídas dos apps reais (ChatGPT `#212121`/`#10A37F`, Claude
> `#F0EEE6`/`#D97757` + respostas serif, Gemini `#131314` + gradiente no enviar), levemente
> modificadas. Clones RE no GitHub foram pesquisados e descartados (0–2★, mortos).
>
> **v2.1.1 — CRASH FIX (o app não abria)**: causa real = **Glance 1.2.0 × Compose 1.13.1**
> (BOM 2026.12): o Glance compõe o widget com o runtime do Compose do app e a
> combinação quebra em runtime; o OneUI re-renderiza o widget na hora que o app
> abre/atualiza → o processo morre junto. Widget reescrito em **RemoteViews
> clássico** (`AppWidgetProvider`, zero Compose no launcher), Glance removido do
> build (e o WorkManager/Room que vieram de carona), **crashlogger** (`AxionApp`
> → `files/last_crash.txt`) e **assinatura estável** (`keystores/axionapp.keystore`
> comitado; debug e release assinam igual — update nunca mais exige desinstalar).
> CI monta debug + release, artifact com os dois APKs.

## 1. O que este app é

Cliente Android **puro** do `axiond` (C++17, HTTP+SSE+PTY+SQLite, no Galaxy A57 5G via Termux).
O servidor e o site NÃO foram tocados. Todo o contrato abaixo foi lido no fonte real
(`~/Axion/axion-cpp/axiond.cpp` e `~/Axion/axion-site/lib/*`), não de memória.

## 2. Contrato verificado no fonte (2026-12-09)

- **Login**: `POST /api/login` `{user, pass}` → `{token, user, limit_s?}` (30 dias).
  Auth em toda chamada: `Authorization: Bearer <token>` (igual `lib/api.ts`; a chave do
  localStorage do site é `ax_tok` — o app guarda no cofre, não em localStorage).
- **Chat**: `POST /api/chat` SSE. Payload inclui `session_id, content, mode, temp,
  max_tokens, auto, model, web, think, persona{assistant,user,instructions}`.
  **Modo Work vai como `"code"`** (linha 4129 do axiond: `b.value("mode")=="code"`).
  Eventos: `delta, erase(n), reasoning, stats, sources(results), usage, model, reset,
  error`, além de `cmd/approval/denied/memory/search/pipeline` (ver pendência 3).
- **Health**: `{ok, version, model, engine, threads, ctx, busy, memories, auth, providers, ports, os}`.
- **Prefs**: `GET/PUT /api/prefs` — blob `{v, updatedAt, ...}`; o site usa as chaves
  `theme, themeCss, cursor, gen, persona, wallpaper, glassAdv, palettes`.
- **Paleta por visão**: `POST /api/vision/palette` `{data_url}` (ou `wallpaper_id`) →
  `{ok, model, nome, cores[6]}` na ordem `[fundo, fundo2, destaque1, destaque2, texto, texto suave]`.
- **Terminal**: `POST /api/term/new` → `{id}`; `POST /api/term/input {id,data}`;
  `GET /api/term/stream?id=` SSE com eventos `hello` e `out{text}` (ANSI incluso).
  O toggle do daemon manda `cd ~/Axion && bash COLD.sh --run|--stop` no PTY.

## 3. Decisões tomadas (e por quê)

1. **Prefs do app no MESMO blob do site, na chave `app`** — o PUT faz merge com o blob
   atual do servidor e nunca apaga as chaves do site. Só aplica blob mais novo
   (`updatedAt` > último visto), igual ao `ax_cloud_ts`. Não existe segundo caminho de prefs.
2. **Token em AndroidKeyStore (AES/GCM) próprio**, não EncryptedSharedPreferences:
   a API do security-crypto está descontinuada; o cofre é ~80 linhas e não adiciona
   dependência. Cofre fora de backup (`backup_rules.xml`). Nada de token em log.
3. **Haze 2.2.0 com API 2.x confirmada nos sources jars** (`hazeSource` no pacote
   `dev.chrisbanes.haze`; `hazeBlur`/`HazeBlurStyle` em `dev.chrisbanes.haze.blur`;
   `HazeInput.Sources(state)`). Vidro hand-rolled por cima, sem lib de glassmorphism.
4. **Fallback de vidro**: toggle do usuário + `isLowRamDevice`. Android ≤ 36 não expõe
   um `prefers-reduced-transparency` público como a web — aproximação conservadora,
   documentada aqui para não fingir paridade com o site.
5. **"Nunca vidro sobre vidro" é enforced em código** (`LocalGlassDepth`): superfície
   aninhada cai no visual flat. Sem `opacity`/`filter` em ancestral de vidro.
6. **Paletas replicam `customPalettes.ts`** (mix/darken/lighten com os mesmos fatores).
   A identidade fixa COLD usa as mesmas 6 cores de fallback do `paletteFromAI` do site.
7. **Fontes TTF variáveis do google/fonts** (Space Grotesk, Inter, Manrope, OFL) em
   `res/font` — Android não lê woff2. Sem CDN em runtime.
8. **Widget sem WorkManager na V1**: mostra o cache do último health + botão ↻ que busca
   na hora. Periodicidade real fica para a V1.1 (pendência 2).
9. **org.json em vez de kotlinx-serialization**: o contrato é dinâmico (blob de prefs,
   eventos SSE variados) e o parse manual espelha o site. Menos uma dependência/plugin.
10. **Pins de build** (checados em 2026-12-09): AGP 9.5.3 · Gradle 9.9.3 · Kotlin 2.5.0 ·
    Compose BOM 2026.12.00 · OkHttp 5.5.1 · Haze 2.2.0 · DataStore 1.3.0 ·
    core-ktx 1.19.1 · activity-compose 1.13.0 · lifecycle 2.11.1 · coroutines 1.10.2.
    **AGP 9 usa built-in Kotlin** (sem plugin `kotlin-android`; o `plugin.compose` alinha o KGP).
    **compileSdk 37.2** porque Compose 1.13/material3 1.5/Haze 2.2 exigem android-37.1+;
    targetSdk segue 36 e minSdk 31. O CI instala `platforms;android-37.2` via sdkmanager.
11. **AxionApp antigo** (`~/AxionApp`, package `com.suxddev.axion`): serviu de referência
    de package/identidade, mas este projeto é do zero (o antigo não tem eras/Monet/widget).

## 4. O que NÃO foi verificado (seja honesto)

- **`assembleDebug` VERDE no GitHub Actions** (run 48664355336, 2026-12-10) com artifact
  `axion-companion-debug` (~21 MB). Compilação local nunca foi feita (sem JDK/SDK na
  máquina, por decisão — quem compila é o CI). Correções que o CI exigiu: built-in
  Kotlin do AGP 9, `compileSdk=37 + compileSdkMinor=2`, import top-level do
  `provideContent` (Glance), renomear `setMode`→`selectMode` (clash JVM), sdkmanager
  por caminho absoluto no runner.
- **Nenhum teste contra o axiond real ainda** — login, SSE, prefs, paleta, toggle e
  widget precisam de validação no A57 com o daemon rodando. Compilar ≠ funcionar.
- **Revisão de runtime (2026-12-10, pós-build verde)**: 4 bugs corrigidos antes do
  teste no aparelho: logout agora cancela SSE+daemon; guarda contra sobreposição de
  health; `DaemonController.cancel()` no `onCleared`; `retryOnConnectionFailure=false`
  no cliente SSE (re-POST silencioso duplicaria a resposta). **Reconexão do chat é
  MANUAL por design** (erro na tela → reenviar); cancelamento via botão stop + `/api/stop`.
- **Prints das 6 eras**: pendentes de captura no aparelho (aceite do README).
- **Revisão de bugs (2026-12-15, v1.1.1)**: passada completa com 14 correções:
  1. **Login usava `mutableStateOf` SEM `remember`** — cada recomposição descartava o
     texto digitado (campo "não aceitava" digitação). Corrigido + campos agora seguem o
     settings carregado do DataStore (load é async) + toggle de visibilidade da senha.
  2. Composer do chat sob a barra de gestos (`navigationBarsPadding` faltando no
     bottomBar do Scaffold edge-to-edge).
  3. Sessão antiga abria no TOPO: o efeito de scroll lia `layoutInfo` antes do 1º layout
     (índice null → nunca rolava no primeiro frame). Agora: rola no 1º frame e segue o
     streaming com pulo seco (animate só ao entrar mensagem nova).
  4. `BackHandler` em saúde/ajustes: o voltar do sistema matava o app (targetSdk 36).
  5. Race ao salvar endereço: `api.baseUrl` agora é setado síncrono no `setBaseUrl`.
  6. URL sem esquema é normalizada (`192.168.0.2:3001` → `http://…`) no login e ajustes.
  7. Stop manual (botão) gerava bolha de erro falsa: "Canceled" era checado com
     case-sensitivo (okhttp 5 manda "canceled") + flag `manualStop` no VM.
  8. Widget Glance parou de mentir "online": cache 2 min+ mostra "há HH:mm" e o ↻ com
     falha grava marca `offline`.
  9. `parseHex` era `android.graphics.Color.parseColor` sem try — crash potencial com
     dado externo; agora é parser puro (e testável na JVM).
  10. Borda 1dp sumiu das superfícies sólidas nas eras sem `subtleBorders` (era só ruído
      visual; Refined continua com borda — traço da era).
  11. Log do daemon: auto-scroll + janela deslizante de 400 linhas (jank em stream longo).
  12. Toast sobe com o teclado (`imePadding`); bolha de erro ganhou X para fechar;
      logout volta sempre pro chat.
  13. Segundos do usage formatados com 1 decimal + Locale.
  14. Assinatura hardcoded virou `stringResource(R.string.signature)` (splash/login/ajustes).
- **Testes JVM do contrato**: `app/src/test/…/ContractTest.kt` (health, sessões, filtro
  de `[SAÍDA DO TERMINAL]`, paleta por visão, `parseHex`, fallbacks, enums, glass por
  era). Validado em build local (JDK 17 portátil + plataforma 37.2): assembleDebug verde
  e 16/16 testes passando antes do push. Teste no axiond REAL ainda pendente —
  compilar + contrato verde ≠ device ok.

## 5. Pendências para a próxima versão

1. **Eventos de terminal interativo no chat** (`cmd`, `approval`, `denied`, `search`,
   `memory`, `pipeline`): hoje ignorados na UI — o chat mostra texto/raciocínio/fontes.
   O site tem gaveta de logs e aprovação de comandos (`/api/step`); o app ainda não.
2. **Widget com atualização periódica** via WorkManager (15 min) — hoje é cache + ↻ (RemoteViews clássico desde a v2.1.1).
3. **Markdown nas respostas** (negrito/código/listas) — V1 renderiza texto puro.
4. **Shape morphing real entre telas** no Expressive 2 (hoje: springs + FAB menu +
   shapes grandes; morph geométrico entre destinos é parcial).
5. **MiuiX**: gradientes saturados e glow estão nos traits da era, mas aplicados de
   forma contida; falta uma passada visual fina com prints lado a lado com HyperOS.
6. **Sessões**: renomear e fixar não existem na V1 (só listar/abrir/criar/apagar).
7. Se um dia faltar algo na API (ex.: endpoint dedicado de daemon em vez de PTY),
   registrar aqui e pedir no servidor — NUNCA contornar pelo app.

## 6. Regras herdadas (não quebrar)

- Dark-first; light só no Material You seguindo o sistema.
- Monet recolore, nunca re-forma; a era manda em shape/motion/tipografia/densidade.
- Vidro só em chrome funcional; fallback flat verificável; nunca vidro sobre vidro.
- Assinatura exata: **Axion · SuXD-Dev · [suxd@sm-a576b]** (splash, sobre, README).
- Segredos fora de log/commit; HTTP cleartext só por ser LAN.
- Commits pequenos e descritivos; push para `main` quando o dono aprovar.

**Axion · SuXD-Dev · [suxd@sm-a576b]**
