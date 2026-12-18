# AxionApp v2.0 — O mais novo app Android da [AxionAI](https://github.com/SuXD-Dev/Axion)

**Cliente Android nativo do axiond** — sua IA pessoal rodando no seu próprio celular
(Samsung Galaxy A57 5G via Termux), sem nuvem de terceiros. (depende se vc usar API Keys)

Kotlin 2.5 · Jetpack Compose · Material 3 · Liquid Glass dark-first · minSdk 31 (Android 12) · targetSdk 36

> O app é **cliente puro**: não modifica o `axiond` nem o site. Tudo que ele faz usa a API
> pública do servidor, no mesmo origin/porta do site (padrão `http://192.168.1.234:3001`).

## O que tem na V2.0

- **4 skins completas** — aparência inteira selecionável nos ajustes, cada uma com paleta,
  formas, tipografia, estilo de bolha e composer próprios:
  - **Open** (inspirada no ChatGPT): grafite `#212121`, verde `#10A37F`, botão de enviar
    branco com seta pra cima, resposta em texto solto;
  - **Crail** (inspirada no Claude): marfim `#F0EEE6` + terracota `#D97757`, respostas em
    **serif** (PT Serif, no espírito de Tiempos), bordas finas;
  - **Spark** (inspirada no Gemini): `#131314`, gradiente azul→roxo→rosa no enviar com ✦,
    springs elásticos;
  - **Axion** (COLD EDITION original): azul/violeta sobre `#0a0d14`, orbes, Liquid Glass,
    dark-first sempre.
- **Chat refeito na anatomia dos apps reais**: bolha do usuário pelo conteúdo (canto
  rabo), resposta do assistente SEM bolha, raciocínio recolhível, botão copiar real,
  fontes clicáveis, erro inline com X, empty state com sugestões, drawer com CTA
  "nova conversa".
- Migração silenciosa: prefs de "era" antigas caem na skin Axion — nada quebra.

## O que vem da V1.0

- **Chat com streaming** — `POST /api/chat` (SSE): tokens em tempo real, `reasoning`
  à parte da resposta, AxionAI `erase` (a IA apaga e reescreve), fontes, uso de tokens.
- **Chips de modo** no composer: chat / work / lol (work vai como `code`, como no site).
- **NoThinking separado** — botão próprio com pop-up de aviso; manda `think:false` real.
- **Painel de saúde** — `/api/health`: versão, modelo, threads, OS, provedores, busy.
- **Widget Glance na home** — status do daemon, cache do último health + botão ↻.
- **Toggle do daemon** — `COLD.sh --run` / `--stop` via PTY real (`/api/term/*`), com log.
- **Sync de prefs** — `GET/PUT /api/prefs`, mesmo blob do site (merge, sem apagar nada).
- **Paleta por visão** — `POST /api/vision/palette`: o app manda o wallpaper e recebe
  6 cores que viram o tema.

## Sistema de tema (3 dimensões independentes)

| Dimensão | O que manda | Opções |
| --- | --- | --- |
| **Skin** | TUDO visual: paleta, formas, tipografia, bolhas, composer, fundo | Open · Crail · Spark · Axion |
| **Monet** | cores (recolore, **nunca re-forma**) | `off` (paleta da skin) · `system` (dynamic color Android 12+) · `axion` (visão) |
| **Liquid Glass** | camada de vidro por cima de tudo | padrão da skin · ligado · desligado |

Regras fixas: Axion é dark-first sempre; Open/Crail/Spark seguem o dark do sistema ·
movimento 120–300 ms com ease-out/ease-in e springs onde a skin pede · blur real via
Haze com fallback "flat" em hardware fraco · vidro só em chrome funcional, nunca
vidro sobre vidro · as skins são inspiradas nos apps reais de IA (ChatGPT, Claude,
Gemini) com paletas/formas próprias, levemente modificadas.

## Build (GitHub Actions — recomendado)

O projeto compila inteiro no CI, sem precisar de SDK/JDK na sua máquina:

1. Crie um repositório no GitHub e suba este projeto na branch `main`.
2. O workflow `.github/workflows/android.yml` roda sozinho no push
   (ou manualmente em *Actions → Android CI → Run workflow*). Ele monta o APK
   **e** roda a suite JVM de testes do contrato (`testDebugUnitTest`).
3. Baixe o APK em *Actions → <run> → Artifacts → `axion-companion-debug`*.
4. Instale no aparelho (permite instalar apps de fontes desconhecidas).

Build local opcional: JDK 17 + Android SDK 36, depois `./gradlew assembleDebug`.

## Configuração no primeiro uso

1. No Termux, suba o daemon: `bash COLD.sh --run` (porta padrão **3001**).
2. Crie seu acesso (uma vez só): `bash COLD.sh --add-user seu-nome`.
3. No app, na tela de login:
   - **Endereço**: `http://<ip-do-celular>:3001` (ex.: `http://192.168.1.234:3001`);
   - **Usuário e senha** do passo 2.
4. O token de 30 dias fica criptografado (AES/GCM no AndroidKeyStore) e nunca é logado.

Se o axiond estiver parado, o app **abre mesmo assim** e mostra o estado offline —
o painel de saúde (ⓘ) ajuda a diagnosticar. HTTP cleartext é permitido por ser LAN;
não aponte o app para um host público em HTTP.

## Widget

Adicione o widget **"Axion · saúde do daemon"** na home. Ele mostra o último health
conhecido (o app atualiza o cache a cada 12 s quando aberto) e tem botão ↻ para
buscar na hora. Atualização periódica em background fica para a próxima versão
(ver `CONTEXT.md`).

## Prints das 4 skins

Pendente: capturar no aparelho após o primeiro build do CI (ver checklist em `CONTEXT.md`).
Cada skin troca paleta/formas/tipografia/bolhas/composer de forma visível; o Monet só recolore.

## Estrutura

```
app/src/main/java/com/suxddev/axion/
  MainActivity.kt          # tema + root
  api/                     # AxionApi (Bearer + SSE), modelos do contrato real
  data/                    # DataStore, TokenVault (Keystore), CloudSync (merge /api/prefs)
  theme/                   # skins (Open/Crail/Spark/Axion), Monet, paletas, Liquid Glass
  ui/                      # login, chat, saúde, ajustes + componentes
  daemon/                  # toggle do axiond via PTY
  widget/                  # widget Glance de saúde
```

## Créditos

- Servidor: **axiond** (C++17 + llama.cpp), projeto Axion V1.0
- [Haze](https://github.com/chrisbanes/haze) (Apache 2.0) — blur real
- Glance / Jetpack Compose (Apache 2.0) · OkHttp + okhttp-sse (Apache 2.0)
- Fontes OFL: Space Grotesk, Inter, Manrope (embutidas em `res/font`, nada de CDN)

**Axion · SuXD-Dev · [suxd@sm-a576b]**
