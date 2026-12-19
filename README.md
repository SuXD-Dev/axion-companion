<div align="center">

# AxionApp

**Cliente Android nativo do axiond — sua IA pessoal rodando no seu próprio celular.**

Kotlin · Jetpack Compose · Material 3 · minSdk 31 (Android 12) · targetSdk 36

[![Android CI](https://github.com/SuXD-Dev/axion-companion/actions/workflows/android.yml/badge.svg)](https://github.com/SuXD-Dev/axion-companion/actions/workflows/android.yml)
[![Release](https://img.shields.io/badge/release-v2.1.1-blue)](https://github.com/SuXD-Dev/axion-companion/releases)
[![Licença das fontes](https://img.shields.io/badge/fontes-OFL-orange)](app/src/main/res/font)

</div>

---

O Axion é sua IA pessoal que roda **no seu aparelho**: o daemon [`axiond`](https://github.com/SuXD-Dev/Axion) (C++17 + llama.cpp) sobe no Termux e o AxionApp conversa com ele pela API local — streaming token a token, sem nuvem de terceiros (a menos que você mesmo configure chaves de provedores no daemon). Este app é **cliente puro**: não modifica o daemon nem o site, consome a mesma API pública que o site Next.js consome.

## Destaques

- **💬 Chat com streaming real** — `POST /api/chat` via SSE: tokens em tempo real, `reasoning` (raciocínio) em linha recolhível separada, evento `erase` do AxionAI (a IA apaga e reescreve), fontes da busca web clicáveis, uso de tokens por resposta.
- **🎨 8 skins completas (v2.1)** — cada uma é um design inteiro: paleta dark+light (hex conferidos nos brand books), formas, tipografia, marca da resposta, composer e botão de enviar próprios:
  - **Open** (ChatGPT): grafite `#212121`, verde `#10A37F`, enviar branco com ↑, resposta em texto solto;
  - **Crail** (Claude): marfim `#FAF9F5` + terracota `#D97757`, respostas em **serif** com a marca ✻ desenhada à mão;
  - **Spark** (Gemini): `#131314` chapado, gradiente `#4285F4→#9B72CB→#D96570` no wordmark, marca ✦;
  - **Kimi** (Moonshot): azul `#007CFF` + ciano `#00F6FF` — direto do brand book da Kimi;
  - **Qwen** (Alibaba): violeta oficial `#615CED`, enviar em gradiente roxo;
  - **Zai** (Z.ai · Zhipu): azul de marca `#1F8AFF` sobre quase-preto, dark-first, marca "Z";
  - **Zcode** (ZCode · o harness da Z.ai): **mono JetBrains** em tudo, painéis com borda, IDE de bolso;
  - **Axion** (COLD EDITION): azul/violeta sobre `#0a0d14`, orbes no fundo, Liquid Glass, dark-first sempre.
- **🫧 Live Blur OneUI (v2.1)** — enquanto a resposta gera, o blur **vivo** aplica sem parar no histórico (RenderEffect real, Android 12+): *respirando*, *pulso* ou *foco*, com intensidade e velocidade configuráveis.
- **⌨️ Modo Code (v2.1)** — canvas de código com **5 designs** (Codex, Claude Code, Claude Desktop, Qwen Code, Qwen Coder — tudo mono JetBrains) e o protocolo `RUN:` de verdade: aprovação ✓/✗ antes do axiond rodar comando, saída `exit N` na resposta.
- **🖥 Terminal (v2.1)** — bash na mão: **PTY do axiond** (mesmo motor do `/term` da web, saída ANSI colorida) ou `sh` local; `Ctrl+C`, parser ANSI incremental que engole escape cortado no meio.
- **🔌 MCPs · Skills · Plugins (v2.1)** — as ativas entram no prompt de cada turno (`[FERRAMENTAS CONECTADAS]`); custom adicionável por seção.
- **🩹 Auto-resume do stream (v2.1)** — caiu no meio da resposta? O app retoma **sozinho** do ponto exato (badge ⤾ na bolha), sem erro na sua cara. Par do axiond 1.0.1, que ganhou heartbeat SSE e blindagem de exceções.
- **✨ Ícone novo + animações caras (v2.1)** — monograma Λ com gradiente COLD + spark; transições direcionais com spring hero, partículas no envio, `animateItem` na lista.
- **🎨 Monet por cima** — recolore qualquer skin (`off` · dynamic color `system` · paleta `axion` extraída do wallpaper pela visão do daemon), **nunca** re-forma.
- **🫧 Liquid Glass** — blur real de fundo (Haze) no chrome funcional; fallback flat automático em hardware fraco; nunca vidro sobre vidro.
- **🩺 Painel de saúde + widget** — `/api/health` (versão, modelo, threads, ctx, OS, provedores, busy), widget clássico (RemoteViews) na home com cache honesto (cache velho ≠ online) e botão ↻.
- **⏻ Controle do daemon** — sobe/para o `axiond` (`COLD.sh --run/--stop`) pelo terminal PTY real do servidor, com log ao vivo.
- **🔄 Sync entre dispositivos** — `GET/PUT /api/prefs` no mesmo blob do site, com merge (nunca apaga prefs do site) e last-write-wins por timestamp.
- **🔐 Token no cofre** — sessão de 30 dias criptografada com AES/GCM no AndroidKeyStore; nunca logado, nunca em backup.
- **🧪 30 testes JVM** do contrato com o daemon (health, sessões, paleta por visão, parseHex, enums, glass por era) rodam no CI junto com o build.

## Estrutura

```
app/src/main/java/com/suxddev/axion/
  MainActivity.kt          # host: tema + AppRoot
  api/                     # AxionApi (Bearer + SSE) e modelos do contrato real
  vm/                      # AxionViewModel — estado único do app
  data/                    # DataStore, TokenVault (Keystore), CloudSync (merge /api/prefs)
  theme/                   # skins (Open/Crail/Spark/Axion), Monet, paletas, Liquid Glass
  ui/                      # login, chat, saúde, ajustes + componentes
  daemon/                  # toggle do axiond via PTY real
  widget/                  # widget de saúde (RemoteViews clássico)
```

Documentação profunda (arquitetura, contrato com o daemon, regras do sistema visual, bugs conhecidos e roadmap) em **[CLAUDE.md](CLAUDE.md)** e [docs/CONTEXT.md](docs/CONTEXT.md).

## Build

**GitHub Actions (recomendado)** — o workflow [Android CI](.github/workflows/android.yml) roda em todo push: instala o platform android-37.2, monta os APKs **debug e release** (mesma assinatura estável — instalar por cima do anterior sempre funciona, nunca mais precisa desinstalar), roda `testDebugUnitTest` e sobe tudo como artifact `axion-companion-v<versão>`. Também é possível disparar manualmente em *Actions → Android CI → Run workflow*.

**Local** — JDK 17 + Android SDK 36:

```bash
./gradlew assembleDebug          # APK
./gradlew testDebugUnitTest      # suite do contrato (18 testes)
```

## Configuração no primeiro uso

1. No Termux, suba o daemon: `bash COLD.sh --run` (porta padrão **3001**).
2. Crie seu acesso (uma vez): `bash COLD.sh --add-user seu-nome`.
3. No app, na tela de login:
   - **Endereço**: `http://<ip-do-celular>:3001` (ex.: `http://192.168.1.234:3001`);
   - **Usuário e senha** do passo 2.

O token de 30 dias fica no cofre (AES/GCM + AndroidKeyStore). Se o axiond estiver parado, o app **abre mesmo assim** e mostra o estado offline — o painel ⓘ ajuda a diagnosticar e dá o botão de subir o daemon. HTTP cleartext é permitido por ser LAN (ver `network_security_config.xml`); não aponte o app para um host público em HTTP.

## Requisitos

| | |
| --- | --- |
| Android | 12+ (minSdk 31) |
| Servidor | [axiond](https://github.com/SuXD-Dev/Axion) V1.0+ rodando no Termux na mesma rede |
| Dark mode | Open/Crail/Spark seguem o sistema; Axion é dark-first sempre |

## Créditos

- Servidor: **axiond** (C++17 + llama.cpp) — projeto [Axion](https://github.com/SuXD-Dev/Axion)
- [Haze](https://github.com/chrisbanes/haze) (Apache 2.0) — blur real · Compose / OkHttp + okhttp-sse (Apache 2.0)
- Fontes OFL embutidas em `res/font` (nada de CDN): Space Grotesk, Inter, Manrope, PT Serif

**Axion · SuXD-Dev · [suxd@sm-a576b]**
