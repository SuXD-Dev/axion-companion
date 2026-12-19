# DESIGN-REF.md — referência visual dos apps reais (v2.1 target)

> Pesquisa feita em 18-19/12/2026 pra próxima rodada de skins do Axion Companion.
> Fontes: OpenDesignMD / UI Skillbook (DESIGN.md derivado de capturas de tela),
> Kimi Brand Book oficial (kimi.com), claude.ai Help Center, chat.qwen.ai (texto).
> ⚠️ Guias de terceiros baseados em screenshots do site/desk — o app nativo mobile
> pode divergir em detalhes. Onde não há verificação, está marcado.

## Resumo executivo (o que vale pra TODAS as skins)

| Padrão | ChatGPT | Claude | Gemini | Kimi |
| --- | --- | --- | --- | --- |
| Bolha do usuário | neutra cinza | neutra baixo-contraste | neutra Surface Soft | neutra |
| Resposta do assistente | texto solto | texto solto | texto solto + ✦ | texto solto |
| Gradiente de marca | NÃO (quase zero) | NÃO | SIM, mas racionado (✦/greeting/shimmer/ring de foco) | acentos elétricos pontuais |
| Botão enviar | círculo branco/preto MONO | pequeno, contido | círculo azul sólido ↑ | — |
| Composer | pill grande com borda sutil | borda fina 1px, send pequeno | Surface Soft 26pt + ring de foco | glass discreto |
| Regra de ouro | pesos > escala; sem cromado | "cream is the brand"; serif só em headline | flat-first; gradiente = cue de elevação | warm white + azul elétrico |

Consenso dos apps reais: **bolha do usuário NEUTRA** (nunca a cor da marca) e
**resposta sem contêiner** — o Axion COLD é a exceção proposital (bolha azul, orbes).

---

## 1. ChatGPT (skin Open) — opendesignmd.com/designs/chatgpt (ago/2026)

### Cores (dark)
| Papel | Hex |
| --- | --- |
| canvas (atrás de tudo) | `#000000` |
| rail (sidebar) | `#181818` |
| surface (composer, controles) | `#212121` |
| surface-quiet (cards secundários) | `#2F2F2F` |
| surface-elevated (≈ bolha do usuário) | `#303030` |
| border | `#414141` |
| ink (texto primário + botão enviar) | `#FFFFFF` |
| ink-muted (timestamps/labels) | `#AFAFAF` |
| ink-soft (corpo suavizado) | `#CDCDCD` |
| accent-blue / violet / lilac / green | `#66B5FF` / `#643CAE` / `#BE95FA` / `#66D492` |
| **verde da marca #10A37F** | **NÃO aparece mais no shell** — só accents locais |

Light: canvas branco puro, superfícies de documento `#FCFCFC` / `#F3F3F3`, borda `#E3E3E3`, ink-on-light `#181818`.

### Tipografia
- Display: **OpenAI Sans** (Dinamo) — 4rem/500, tracking −0.03em; USO RARO.
- Corpo/UI: system-ui (SF/Poppins-like), **peso faz mais trabalho que escala**.
- Código: monospace separada (0.875rem).
- Escala: body 1rem/400 lh1.5 · label 0.875rem · fine-print 0.75rem.

### Formas e componentes
- Composer: **pill ~1.75rem de raio**, preenchimento `#212121` + borda sutil; anatomia: [+ | placeholder | seletor de modelo | mic | **enviar circular branco** à direita].
- Enviar: **100% circular**, `#FFFFFF` no dark (a ação mais forte), preto no light.
- Chips de sugestão: 0.875rem, raio 0.75–1.375rem, tom levemente mais claro que o shell, ícone à esquerda; destaque = "brighter and more enclosed".
- Raios: superfícies amplas 1.75rem; botões pequenos 0.5–0.75rem.
- Mensagens: coluna central com MUITO espaço em branco ("the empty black space is part of the composition"); separação por borda/tom, nunca sombra grande.
- **Sem motion definido** (guias externos) — iOS app é "deliberate minimalism".

### Deltas pro Axion (skin Open atual)
- [x] já certo: bolha `#303030`, enviar MONO branco ↑, empty centralizado, chips outline.
- [ ] raio do composer → 28dp já ok; considerar `#181818` de rail na drawer (hoje `#191919`).
- [ ] verde `#10A37F` só como accent raro (links/seleção) — hoje é o `primary` inteiro: em v2.1, considerar `ink/branco` como ação e verde como accent pequeno.
- [ ] accents opcionais: azul `#66B5FF` para estados ativos.

---

## 2. Claude (skin Crail) — opendesignmd /designs/claude + /designs/claude-ai (ago/2026)

### Cores
| Papel | Hex |
| --- | --- |
| fundo marfim (workspace) | `#FAF9F5` |
| papel variação | `#F2F0EA` / `#ECEAE4` |
| card | `#EFE9DE` · soft `#F5F0E8` · cream-strong `#E8E0D2` |
| hairline light | `#DEDCD1` / `#E6DFD8` / `#EBE6DF` (1px — "uma elevação, não tinta") |
| coral/acento | `#D97757` (app) · `#CC785C` (marketing) · pressed `#C6613F`/`#A9583E` |
| **azul de ação primária** | `#2C84DB` (pressed `#256ABF`, suave `#74ABE2`) |
| ink | `#141413` · body `#3D3D3A` · muted `#6C6A64` |
| dark shell | `#0F0C08` / `#141413` · elevated `#252320` · border `#30302E` |
| on-dark | `#FAF9F5` (creme, NÃO branco puro) · soft `#A09D96` |
| sucesso/alerta | `#4A7B00` / `#B93535` · warning `#FFC130` |

### Tipografia
- **Anthropic Serif** (= Copernicus; fallback Tiempos): headlines, greeting, "statements emocionais" — weight 400, NUNCA bold, tracking −0.02em a −1.5px.
- **Anthropic Sans** (= StyreneB; fallback Inter): corpo, UI, respostas — "serif owns the emotional statement; sans owns the interface".
- Mono: JetBrains Mono.
- Escala: display 64/48/36/28 · title 22/18/16(500) · body 16/14 lh1.55 · caption 13/500 · botão 14/500.

### Formas e componentes
- Raios: inputs/botões **8px** · cards **12px** · painéis grandes **2rem** · pills 9999.
- Composer: **borda hairline 1px, fundo canvas, raio 8, altura 40, padding 10×14**; foco = borda coral + ring externo coral-15%; "small send control" (NÃO botão grande).
- Sombra quase nula: `0 1px 3px rgba(20,20,19,0.08)`; profundidade por blocos de cor.
- Chat: "stacked message blocks, low-contrast composer", chips como tags de contexto.
- Símbolo: **asterisco radial de 4 pontas** (✳) — prefixo do wordmark.
- Trinity: "cream + coral + dark navy" — nada de roxo/verde; jamás canvas cinza-frio ou branco puro.

### Deltas pro Axion (skin Crail atual)
- [x] já certo: serif no greeting/resposta, composer com borda, bolha neutra, send BRAND terracota pequeno.
- [ ] dark do Crail: usar creme `#FAF9F5` como texto (não branco puro) e border `#30302E` (hoje `#3B3935`) — aperta fidelidade.
- [ ] raio dos inputs: 8px (hoje 16) — composer baixo e retangular é o jeito Claude.
- [ ] considerar serif APENAS em greeting/empty e sans no corpo (regra oficial) — decisão de produto: manter serif no corpo é a "assinatura Claude" que o usuário reconhece; documentar trade-off.

---

## 3. Gemini (skin Spark) — uiskillbook.com/design-md/gemini (ago/2026)

### Cores
| Papel | Light | Dark |
| --- | --- | --- |
| canvas | `#FFFFFF` | `#1E1E1E` (iOS; web usa `#131314`) |
| Surface Soft (bolha do usuário, composer, chips, drawer) | `#F0F4F9` | `#282A2C` |
| hairline | `#E3E3E3` | `#3C3C3C` |
| texto primário | `#1F1F1F` | `#E3E3E3` |
| texto secundário | `#5F6368` | `#9AA0A6` |
| Google Blue (send ativo, links, seleção) | `#4285F4` (pressed `#3367D6`) | `#8AB4F8` |
| **gradiente Gemini** | `#4285F4 → #9B72CB → #D96570` (linear, idêntico nos 2 temas) | idem |
| semânticas | sucesso `#1E8E3E` · aviso `#F9AB00` · erro `#D93025` | variants claros |

**Regras do gradiente**: USO RACIONADO — sparkles ✦, shimmer do streaming, focus ring do composer, hairline de chips destacados. **"Never as a flat fill behind body text"** e nunca fundo de botão.

### Tipografia
- **Google Sans** (produto) + **Google Sans Text** (corpo); fallback Inter; código Roboto Mono.
- Pesos só 400/500/700. Greeting hero **28pt w500 lh1.2 tracking −0.2pt** · corpo 16pt w400 lh1.55 · user turn 16pt w400 lh1.45 · chip 14pt w500.
- Tracking negativo SÓ em greeting/títulos; gradiente jamais tinge corpo de texto.

### Formas e componentes
- Raios: chips **18pt** · **user turn 20pt com 4pt no canto inferior-trailing** (apontando pro remetente) · composer **26pt** · pills 500pt · send 50%.
- **User turn chip**: fundo Surface Soft, 16pt w400, padding 12v/16h, máx ~80% da coluna, à direita, sem avatar.
- Assistant turn: texto solto full-width 16pt lh1.55, precedido por **✦ gradiente 20pt**; footer Copy/Regenerate/Share; durante stream: shimmer gradiente ~120pt + 3 dots.
- **Composer**: Surface Soft raio 26pt, min 52pt, leading "+" `#5F6368`, placeholder "Ask Gemini", trailing mic+send; **focado = ring gradiente 1.5pt**; cresce ~5 linhas; ÚNICO com sombra.
- **Send**: círculo 36pt; vazio = ↑ `#9AA0A6` sem fundo; **com texto = sólido `#4285F4` seta branca**; pressed scale 0.92; **durante streaming morfa em quadrado-stop azul**.
- Greeting: "Hello, <nome>" 28pt + **hero sparkle gradiente 40–56pt acima**.
- Chips: 3–4 em scroll HORIZONTAL (gap 8), Surface Soft + hairline, raio 18pt, padding 10v/16h, tap preenche o composer.
- Navegação: top bar 44pt (menu · "Gemini ⌄" 17pt w500 CENTRALIZADO · novo chat+avatar à direita); **só drawer (~82%), sem bottom tabs**; canvas flat, conversa como documento.
- Ritmo: 24pt entre user→resposta, 32pt entre trocas; flat-first (gradiente = cue de elevação).

### Deltas pro Axion (skin Spark atual)
- [x] já certo: send azul sólido ↑, gradiente só no greeting, bolha neutra, composer grande.
- [ ] dark canvas: `#1E1E1E` iOS vs nosso `#131314` (web) — decisão: manter `#131314` (usuário compara com o app Android/web atual, e `#131314` é o dark histórico do Gemini web); documentar.
- [ ] Surface Soft exato: `#282A2C` dark / `#F0F4F9` light (hoje surfaceContainerHighest `#242527`/`#ECEEEF`) — apertar em v2.1.
- [ ] canto 4pt no trailing do user chip (hoje userTail 8dp) — barato e reconhecível.
- [ ] ring de foco gradiente no composer + send que morfa em stop durante streaming (os dois "momentos assinatura" que faltam).
- [ ] hero ✦ grande acima do greeting no empty.

---

## 4. Kimi (NOVA skin candidata) — Brand Book oficial kimi.com/en/resources/kimi-brand

### Cores
| Tipo | Hex |
| --- | --- |
| azul primário | **`#007CFF`** |
| navy profundo | `#002F5B` |
| espectro azul | `#00A1FF` · `#A0DAF7` · **`#00F6FF` (ciano elétrico — highlight de dados)** |
| pastéis (acentos suaves) | lavanda `#DFC8F5` · rosa `#FFD1D4` · menta `#B3F4A8` · amarelo `#F4F9A7` |
| neutros | `#121212` · `#707070` · `#C3C3C3` · `#E1E3E6` · `#FFFFFF` · `#8D9390` |

"Azul elétrico preciso contra neutros cinza" — mas acentos com moderação.

### Tipografia (tríade)
- **Inter** — UI geral ("eficiência funcional").
- **Geist Mono** — código/terminal ("developer-grade precision").
- **Sentient** — textos expressivos/editoriais ("literary warmth").
- Grid matemático base + grid expressivo pra telas visuais.

### Tom e UI
- "Rigor de tecnologia com calor humanista" — parceiro confiável, científico e curioso.
- **Light-first**: home em "warm white" (branco QUENTE, não cinza-azulado).
- **Glassmorphism discreto no mobile** ("glass blends right in") — glass sutil é oficial no Kimi!
- Textura orgânica em pixels (ruído reduzido) em web/terminal; símbolo "blinks"; ícones pulsam.
- Símbolo geométrico central (forma exata não publicada na página — assets em download).

### Esboço da skin (proposta v2.1 — "Vega"?)
- Light: canvas branco quente (`#FBFBF9`-ish), dark: `#121212`.
- primary `#007CFF` · acento `#00F6FF` raro (stats/highlights) · bolha neutra `#E1E3E6`/`#1E1E1E`.
- Fonte: Inter UI + serif Sentient no greeting (monospace Geist no terminal do modo Work).
- Composer com glass sutil (glassDefault=true) — única skin realista com vidro.
- Chips outline com ícone; enviar BRAND azul ↑.

---

## 5. Qwen (NOVA skin candidata) — chat.qwen.ai (extração textual, 19/12/2026)

⚠️ **Sem spec de cores verificável** (não há DESIGN.md público; extração da home
deslogada não traz hex). O que é verificado:

- **Estrutura**: header com logo "Qwen" à esquerda; **empty state centrado no composer** ("How can I help you?"); **seletor de modelo como chip** (pill "Auto" — roteamento automático entre Qwen3.7-Plus etc.) junto ao greeting.
- **Família de modelos viva**: Qwen3.7-Plus como ativo do chat, Qwen-Image-3.0 (suporta layout texto-imagem denso, 12 idiomas), Qwen Code (agente CLI estilo Claude Code), Artifacts/Qwen Studio (apps HTML/SVG interativos embutidos).
- **App oficial mobile** separado ("Designed for mobile devices, offering better experience and more features") com modal de download/QR na web.

### Hipótese de marca (NÃO VERIFICADA — confirmar com captura antes de implementar)
- Identidade visual conhecida da família Qwen (site/Instruct/OpenAI-compat docs) usa **violeta/roxo** como acento em fundo escuro frio; mas SEM hex verificado não implementar cor nenhuma.
- **Plano de captura**: renderizar chat.qwen.ai num browser headless (agent-browser) e extrair `getComputedStyle` do composer/chips/bolha — mesmo método dos DESIGN.md.

### Esboço condicional (só após captura)
- Skin "Nebula": dark frio, acento violeta, chip "Auto" de modelo em destaque no composer, empty com pergunta + cards de capacidade (imagem/código/artifacts).

---

## Plano sugerido pra v2.1 (próxima rodada de skins)

1. **Apertar hexes existentes** (Spark `#282A2C`/`#F0F4F9`, Crail dark creme/borda `#30302E`, Open rail `#181818`).
2. **Detalhes assinatura baratos**: canto 4pt no user chip Spark, ring de foco no composer Spark, send→stop morfando durante stream (todas as skins), ✳ asterisco no header Crail, ✦ hero no Spark.
3. **Send stop-universal**: durante geração, enviar vira quadrado-stop (ChatGPT/Gemini fazem) — melhora usabilidade E fidelidade.
4. **Kimi = 5ª skin** (dados completos, brand book oficial) — nome sugerido: **Vega**.
5. **Qwen = 6ª skin** — BLOQUEADA até captura de cores reais.
6. Não implementar: ring de foco no ChatGPT (não existe), sombras grandes (proibidas em todos).

## Fontes abertas nesta pesquisa

- opendesignmd.com/designs/chatgpt (spec completa, ago/2026)
- uiskillbook.com/design-md/chatgpt (iOS app)
- opendesignmd.com/designs/claude (marketing) + /designs/claude-ai (site/chat)
- anthropic.com Help Center — "Response font: Anthropic Serif" (09/12/2026)
- uiskillbook.com/design-md/gemini (spec completa, ago/2026)
- kimi.com/en/resources/kimi-brand (Brand Book oficial)
- chat.qwen.ai (estrutura; cores não extraíveis por texto)
