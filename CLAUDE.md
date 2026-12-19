# CLAUDE.md — AxionApp

Guia completo do aplicativo e do código, em um único arquivo. Se você (agente ou humano) vai tocar neste repo, leia isto primeiro; o histórico de decisões e bugs está em `docs/CONTEXT.md`.

## 1. O que é este app

**AxionApp** (antes Axion Companion) é o cliente Android nativo do **axiond** — o daemon da IA pessoal Axion que roda no próprio celular do usuário (Samsung Galaxy A57 5G, via Termux; ver repo [Axion](https://github.com/SuXD-Dev/Axion)). O daemon é C++17 + llama.cpp e expõe uma API HTTP local (porta padrão **3001**); o site Next.js e este app consomem a **mesma API pública**.

Regras de projeto (invioláveis):

1. **Cliente puro** — o app nunca modifica o daemon, nem o site, nem depende de nada deles além da API pública documentada no contrato (`api/ApiModels.kt` + testes `ContractTest.kt`).
2. **Sem nuvem de terceiros** — todo tráfego é LAN (cleartext HTTP permitido por isso; ver `res/xml/network_security_config.xml`). Nada de analytics, telemetry ou CDN de fontes (todas embutidas em `res/font`, licença OFL).
3. **Um caminho só para cada coisa** — sync de prefs é SÓ via `GET/PUT /api/prefs` (nunca um segundo mecanismo); geração é SÓ via `POST /api/chat` SSE.
4. **O token nunca vaza** — cofre AES/GCM no AndroidKeyStore (`TokenVault`), nunca em log, nunca em backup (`backup_rules.xml`), nunca no JSON do widget.

## 2. Stack e dimensões

- Kotlin 2.x, Jetpack Compose + Material 3, arquitetura MVVM de um único `AndroidViewModel`.
- minSdk 31 (Android 12 — dynamic color precisa), targetSdk 36, JDK 17, Gradle version catalog (`gradle/libs.versions.toml`).
- OkHttp + okhttp-sse (HTTP e SSE), DataStore Preferences (config local), widget clássico em RemoteViews (zero Compose no launcher), Haze (blur real do Liquid Glass) e crashlogger (`AxionApp` → `files/last_crash.txt`).
- 30 testes JVM do contrato (`ContractTest.kt`) rodam no CI junto com os builds (debug + release).
- versionCode 8 / versionName 2.1.1.

## 3. Visão geral do fluxo

```
MainActivity ──► AxionTheme(skin, monet, glass, cores) ──► AppRoot(vm)
                                                        │
        ┌───────────────────────────────────────────────┤
   Auth.CHECKING → Splash · Auth.OPEN → LoginScreen · Auth.OK → Chat/Health/Settings
```

`AxionViewModel` é o estado único do app: auth, health, sessões, mensagens, streaming, daemon, toasts. A UI é 100% estado-driven — nenhum composable guarda estado global próprio (só estado de edição local via `remember`).

## 4. O código, arquivo por arquivo

### `MainActivity.kt` (30 linhas)
Host único. `enableEdgeToEdge()` + `setContent`. Observa `vm.settings` e envolve `AppRoot` no `AxionTheme` com os 4 parâmetros visuais (skin, monet, glass, axionCores). Nenhuma lógica aqui.

### `api/AxionApi.kt` (263) — o cliente HTTP
Réplica fiel de `axion-site/lib/api.ts`. Pontos que importam:

- **Dois OkHttpClients**: o normal (connect 10s / read 30s) e o `sseClient` com `readTimeout(0)` (o stream fica aberto por minutos) e `retryOnConnectionFailure(false)` **de propósito** — re-POSTar `/api/chat` em silêncio duplicaria a resposta; reconexão é manual (erro na tela, usuário reenvia).
- `request(path)` injeta `Authorization: Bearer <token>` em TODA chamada; o token vem de `tokenProvider` (lambda → `TokenVault.load`), nunca é campo nem log.
- Erros: corpo `{error:"..."}` vira `ApiException(msg, httpCode)`; senão `"HTTP <code>"`.
- `login(user, pass)` → `POST /api/login` → guarda o token de 30 dias. `me()` valida o token no boot (`{enabled, me:{name}}`). `logout()` é best-effort (revogar no servidor pode falhar; o token local é limpo sempre).
- Endpoints: `/api/health`, `/api/sessions` (lista), `/api/session` (GET/POST/DELETE), `/api/stop`, `/api/prefs` (GET/PUT), `/api/vision/palette` (POST dataUrl), `/api/term/new|input|stream` (PTY real).
- `chat(...)`: monta o JSON do contrato (`session_id, content, mode, temp, max_tokens, auto, model, web, think, persona{assistant,user,instructions}`). **Modo work vai como `"code"`** (contrato do servidor); **NoThinking força `think:false`** (senão manda o `think` normal). Retorna o `EventSource` aberto — quem chamou guarda e pode cancelar (botão parar / logout).
- SSE callbacks: `onEvent(type, json)` com o mesmo tratamento de eventos do site (ver §5), `onFailure` que distingue cancelamento local ("Canceled" okhttp 4/5) de erro real, `onClosed`.

### `api/ApiModels.kt` (113) — o contrato, tipado
`Health, SessionRow, ChatMsg, Sess, Source, Usage, PaletteResult, ApiException` — todos com `from(JSONObject)` tolerante (`optString` etc., nunca lança). Detalhe: `Sess.from` **descarta** mensagens do HARNESS via `isHarnessMessage()` — `[SAÍDA DO TERMINAL`, `[SKILL CARREGADO`, `[RESUMO DA CONVERSA`, `[RESULTADO DA BUSCA WEB` (não viram bolha — mesma regra do site). **O prefixo NÃO tem `]` depois de TERMINAL**: o axiond grava `[SAÍDA DO TERMINAL — rodou em …`; o filtro antigo comparava com `]` e nunca casava, e o dump do terminal aparecia como bolha do usuário (v2.2.1, nunca mais).

### `vm/AxionViewModel.kt` (540) — o cérebro
- `Auth` enum: `CHECKING → OPEN | OK` (igual ao site). Boot: sem token → login; token + `/api/me` ok → dentro; **401 → limpa cofre e login**; qualquer outro erro (offline) → entra mesmo assim com estado offline.
- **Health**: loop a cada 12s (mesmo intervalo do site) com guarda `healthFetching` (timeout 30s > intervalo 12s ⇒ sem sobreposição). Cada health bom grava um JSON **sem token** no DataStore (`last_health`) — é o que o widget lê.
- **Sessões**: lista/abrir/criar/apagar; `openSession` bloqueia durante streaming.
- **Streaming**: `handleEv` aplica os eventos SSE na última mensagem assistente:
  - `delta` → anexa texto; `erase` → apaga N caracteres do fim (AxionAI "rabisca e corrige"); `reasoning` → anexa raciocínio; `stats` → marca `done`; `sources` → anexa links (só http/https); `usage`/`model` → tag na última; `reset` → zera conteúdo; `error` → bolha de erro inline + toast.
  - `manualStop` distingue "eu parei" (queda do SSE esperada, sem erro na tela) de queda real.
  - Eventos de terminal interativo (`cmd/approval/...`) são ignorados no app V1 (chat puro) — ver roadmap.
- **Daemon**: `DaemonController` com log em janela deslizante de 400 linhas (stream PTY longo sem jank); ao terminar, um health refresh.
- **Prefs**: toda mudança local (skin, monet, glass, gen, persona, baseUrl) grava no DataStore e faz `cloud.push()` — com exceção de `setBaseUrl`, que seta `api.baseUrl` **síncrono** antes (o health seguinte precisa bater no endereço novo) e não sincroniza endereço (é por dispositivo).
- `applyWallpaperPalette(dataUrl)`: redimensiona (máx 1440px, JPEG 82) → base64 → `/api/vision/palette` → 6 cores viram `axionCores` + `MonetMode.AXION`.
- `onCleared()` cancela chat stream, health job e daemon.

### `data/TokenVault.kt` (74) — o cofre
AES/GCM 256 com chave no AndroidKeyStore (alias `axion_token_key`), IV salvo junto. `load` falhou (troca de lock screen, restore de outro aparelho) → limpa e reloga. `object` sem dependências — equivalente nativo do EncryptedSharedPreferences.

### `data/SettingsStore.kt` (147) — config local
DataStore `axion_settings`. `AppSettings` junta tudo: `baseUrl`, `skin`, `monet`, `glassOverride: Boolean?` (null = padrão da skin; só a skin Axion tem vidro por padrão), `axionCores` (6 hex; senão `AXION_CORES_FIXAS`), `userName`, `cloudTs`, `gen` (`GenPrefs`: temp 0–1.2, maxTok 128–2048 alinhado a 64, auto, model, web, think, noThink), `persona` (`Persona`: nomes ≤24, instruções ≤2000 — mesmos limites do site). Sanitização na leitura (`coerceIn`, `take`), não na escrita.

### `data/CloudSync.kt` (118) — sync honesto
- Blob `{v:1, updatedAt, ...}` no `/api/prefs` da conta — **o mesmo blob do site**; o app mora na chave `"app"` dentro dele.
- `push()` lê o blob atual e faz **merge** (só troca envelope + `"app"`) — nunca apaga as prefs do site.
- `pull()` só aplica se `updatedAt` > último `cloudTs` visto (nunca reverte edit local recém-feito — mesma regra do `ax_cloud_ts` do site).
- Silencioso por design: offline/401/servidor velho = não sincroniza e o app segue local.

### `theme/Skins.kt` (504) — o sistema visual v2.0
Cada skin é um `SkinSpec` completo: `dark` + `light` ColorScheme, `Shapes`, `Typography`, `SkinTraits` e `SkinMotion`.

| Skin | Base | Assinatura | Resposta | Enviar |
| --- | --- | --- | --- | --- |
| **Open** (ChatGPT) | grafite `#212121` / verde `#10A37F` | texto solto, sem borda | Inter | círculo branco, ↑ |
| **Crail** (Claude) | marfim `#F0EEE6` / terracota `#D97757` | bordas finas, serif | **PT Serif** | terracota, ↑ |
| **Spark** (Gemini) | `#131314` | springs (0.8/320) | Manrope | gradiente azul→roxo→rosa, ✦ |
| **Axion** (COLD) | `#0a0d14` + azul/violeta | orbes, vidro, bolhas 2 lados | Inter | gradiente azul→violeta, ➤ |

- `SkinTraits` decidi cada traço não-cor: `assistantPlain` (resposta sem bolha), `assistantFont`, `userCorner/userTail`, `composerShape`, `sendStyle` (MONO/BRAND/GRADIENT), `sendGlyph` (UP/SPARKLE/SEND), `brandGradient`, `glassDefault`, `orbs`, `followsSystemDark`, `bordered`, `sugestões` do empty state.
- `SkinMotion`: 120–300ms, ease-out entra / ease-in sai, springs onde a skin pede (`useSprings`).
- `Skin.fromId` migra prefs de era antigas ("expressive-2" etc.) para Axion — migração silenciosa.
- Fontes: `SpaceGrotesk, Inter, Manrope, PTSerif` — todas OFL, de `res/font`.

### `theme/AxionTheme.kt` (92) — a composição
`AxionTheme(skin, monet, glassEnabled, axionCores)`: resolve o `ColorScheme` (OFF = paleta da skin · SYSTEM = dynamic color · AXION = paleta derivada das 6 cores), decide dark (sistema ou dark-first da skin), aplica shapes/typography da skin e fornece `LocalSkin, LocalSkinSpec, LocalHazeState, LocalGlassEnabled`. `isLowRamDevice` → hardware fraco cai no visual flat. **Monet recolore, NUNCA re-forma**: shapes/tipografia/traits vêm sempre da skin.

### `theme/Glass.kt` (92) — Liquid Glass
`GlassSurface` hand-rolled sobre Haze: blur real (`hazeBlur`, noise 0.04, tint α 0.40) quando `LocalGlassEnabled && depth==0 && !solid`. Regras: vidro só em **chrome funcional** (composer, toast) — conteúdo que se lê usa `solid=true`; `LocalGlassDepth` impede vidro sobre vidro; fallback flat quase opaco (α 0.97), com borda fina só se a skin tem `bordered` (Crail).

### `theme/AxionPalettes.kt` (135) — Monet AXION
`parseHex` (puro, testável na JVM, nunca lança), `darken/lighten/mix` por lerp, `paletteFromCores` reproduz `paletteFromAI` do site (6 cores → ColorScheme dark+light completos por mistura), `axionFixedPalette` = identidade COLD fixa (também fallback). Semânticas fixas em qualquer paleta: sucesso/aviso/erro/info.

### `ui/Root.kt` (173) — árvore de telas
`WallpaperBackground`: skin Axion = gradiente + 3 orbes radiais (é o que o vidro borra); outras skins = fundo chapado, como os apps reais. `AppRoot`: `Auth` decide a tela; o fundo é `hazeSource` (fica ATRÁS de tudo — vidro nunca é ancestral de vidro); toast global de vidro com `imePadding` (sobe com o teclado). Logout volta sempre pro CHAT.

### `ui/LoginScreen.kt` (172)
Campos com `remember` de edição **nullable** (enquanto não editou, mostra o valor carregado do DataStore — o load é async; sem isso o campo "não aceitava" texto). Erro em card vermelho, dica do `--add-user`, wordmark com gradiente da skin (brush OU color, nunca os dois).

### `ui/ChatScreen.kt` (563) — o coração
- Drawer de conversas com CTA "nova conversa" no topo (padrão dos apps reais) e lixeira por item.
- TopAppBar com status online/offline/…; ações: saúde (ⓘ) e ajustes.
- Lista: usuário em bolha (largura pelo conteúdo, máx 84%, canto rabo da skin), assistente em texto solto (ChatBubble). Scroll: rola junto **só se já está perto do fim** (usuário lendo histórico não é arrastado); 1º frame rola pro fim (sessão antiga abre no fim, como os apps reais); durante streaming usa `scrollToItem` seco (animate por token custa caro e treme).
- Erro inline acima do composer com X (anti-toast).
- `Composer`: vidro real na skin Axion / chapado com borda na Crail; chips de modo inline; botão enviar vira ⏹ durante streaming; `SendButton` desenha por skin (MONO/BRAND/GRADIENT + glifo).
- `EmptyState` por skin: saudações e chips de sugestão diferentes (Axion não tem sugestões — mostra o aviso de daemon offline).

### `ui/HealthScreen.kt` (244)
Offline → card vermelho com instrução (`COLD.sh --run`). Online → hero de status (online/gerando…, modelo) + grid de tiles (versão, motor, threads·ctx, sistema, memórias, provedores, estado). Controle do daemon: ▶ subir / ■ parar via `DaemonController`, log PTY em `LazyColumn` monospace com auto-scroll pro fim. BackHandler volta pro chat.

### `ui/SettingsScreen.kt` (492)
Cards: **skin** (linha com mini-mockup: fundo escuro da skin + bolha + botão enviar + nome na tipografia da própria skin — o nome já mostra a fonte), **Monet** (off/system/axion + swatches das 6 cores + extrair do wallpaper), **Liquid Glass** (padrão/ligado/desligado), **geração** (sliders temp/maxTok, switches web/think/auto, campo modelo), **AxionAI** (nomes + instruções personalizadas), **conexão** (endereço), **conta** (logout). Rodapé com versão.

### `ui/components/ChatBubble.kt` (202)
Usuário: `BoxWithConstraints` → bolha `widthIn(max=84%)`, `RoundedCornerShape` com `bottomEnd = userTail`. Assistente: coluna sem contêiner — raciocínio recolhível (ícone + "raciocínio", aberto em itálico), corpo na `assistantFont` da skin, fontes clicáveis (só http/https, `LocalUriHandler`), actions row quando `done`: copiar de verdade (`LocalClipboardManager`), modelo, `N tok · Xs`.

### `ui/components/ModeChips.kt` (81)
Chats chat/work/lol (work = `"code"` no contrato). **NoThinking é modo separado** com pop-up de aviso ao ativar (pode consumir mais tokens/errar mais) — nunca misturado com outro toggle; ativo → `think:false` real.

### `daemon/DaemonController.kt` (96)
Abre PTY (`/api/term/new`), escuta o stream (`/api/term/stream`), no evento `hello` envia `cd ~/Axion && bash COLD.sh --run|--stop`, log com strip de ANSI. **A queda da conexão após --stop é o resultado esperado** (o stop derruba o próprio servidor que segura o stream) — tratada como tal na UI.

### `widget/AxionHealthWidget.kt` — RemoteViews clássico (zero Compose no launcher)
`AppWidgetProvider` + `RemoteViews`. **Por quê não Glance**: o Glance compõe o widget com o runtime do Compose do app — com o BOM 2026.12 (Compose 1.13) a combinação Glance 1.2 × Compose 1.13 quebra EM RUNTIME, e o OneUI re-renderiza o widget quando o app abre/atualiza: o processo morre junto (o crash "app não abre" da v2.1.0). Lê `last_health` do DataStore. **Status honesto**: cache sem refresh há 2min+ = "há HH:mm", não "online"; ↻ falhou = grava marca `offline` em vez de exibir falso positivo. Sem token na tela — só status. O ↻ é broadcast explícito ao próprio receiver; o toque no widget abre o app.

### `app/src/test/.../ContractTest.kt` (256)
18 testes JVM do contrato com o axiond: parse de health/sessões/paleta, `parseHex`, enums com fallback (ids de era antigos → Axion), traits de glass por skin, gradiente por skin. Roda no CI (`testDebugUnitTest`) — quebra se o contrato mudar.

### Config de build
`app/build.gradle.kts`: compose BOM, okio/okhttp-sse, haze, datastore; **assinatura estável** (`keystores/axionapp.keystore` comitado — debug e release assinam igual, instalar por cima nunca exige desinstalar); `versionName "2.1.1"`, `versionCode 8`. `.github/workflows/android.yml`: push/PR/dispatch → JDK 17 Temurin → `platforms;android-37.2` via sdkmanager → `assembleDebug` + `assembleRelease` + `testDebugUnitTest` → artifact `axion-companion-v<versão>` com os dois APKs (14 dias).

## 5. Contrato SSE do `/api/chat` (como o app trata)

| Evento | Campo | Ação |
| --- | --- | --- |
| `delta` | `text` | anexa no conteúdo da última resposta |
| `erase` | `n` | apaga N chars do fim (AxionAI) |
| `reasoning` | `text` | anexa no raciocínio (recolhível) |
| `stats` | — | marca a mensagem como done |
| `sources` | `results[]` | links (http/https apenas) |
| `usage` | `prompt, generated, ms` | rodapé "N tok · Xs" |
| `model` | `model` | rodapé |
| `reset` | — | zera conteúdo+raciocínio |
| `error` | `message` | bolha de erro inline + toast |

## 6. Regras do sistema visual (resumo operacional)

1. Skin manda em TUDO visual; Monet só recolore; Glass é camada por cima.
2. Axion dark-first sempre; Open/Crail/Spark seguem o dark do sistema.
3. Movimento 120–300ms; ease-out entra, ease-in sai; springs só onde a skin pede (Spark 0.8/320, Axion 0.6/400).
4. Vidro só em chrome funcional, nunca vidro sobre vidro, fallback flat em hardware fraco.
5. Conteúdo que se LÊ é sempre sólido (`solid=true`) — fundo firme atrás de texto.

## 7. Como trabalhar neste repo

- **Build/teste local**: `./gradlew assembleDebug testDebugUnitTest` (JDK 17 + SDK 36). No CI, o `chmod +x gradlew` já existe no workflow — se criar workflow novo, lembre dele.
- **Mudou o contrato do axiond?** Atualize `ApiModels.kt` E `ContractTest.kt` — os testes são a rede de segurança.
- **Nova skin?** Tudo mora em `Skins.kt`: paletas dark+light, `SkinSpec` com traits+motion, gradiente em `SkinBrandGradient`. A UI inteira se adapta pelos traits; nada de `if (skin == X)` espalhado.
- **Mudou prefs?** `SettingsStore` (chaves e sanitize) + `CloudSync.appBlob/pull` (o que sincroniza) devem andar juntos.
- **Idioma**: UI e comentários em pt-BR; nomes de código em inglês.
- Commits: mensagem descritiva no estilo `feat:/fix:/docs:/test:`.
