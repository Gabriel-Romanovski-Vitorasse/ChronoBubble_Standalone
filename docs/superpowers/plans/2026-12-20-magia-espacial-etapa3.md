# Magia Espacial, etapa 3 — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** O slot 4 da Magia Espacial jogável: **Domínio do Espaço** — barreira (toque, liga/desliga), **Dissipar**
(Shift) e **Levar** (Alt) — e os **pontos marcados** (até 3, escolhidos numa aba do menu M), com o portal que leva
o mago (e o alvo da mira) até o ponto escolhido.

**Architecture:** Classes de servidor `SpatialDominion` (barreira e dissipar), `SpatialMarks` (pontos e portal),
chamadas por `SpatialMagic` no padrão das etapas 1 e 2. Os pontos ficam num attachment novo do jogador
(`chrono_bubble:spatial_marks`, copiado na morte) e vão ao cliente por um payload; o menu manda as ações (marcar,
escolher, apagar) por um payload cliente → servidor validado no servidor. Contas puras em `MarkRules` e
`DominionRules` (JUnit). Visual por geometria no `ClientSpatialFx`, com prévia antes.

**Tech Stack:** Java 25, NeoForge 26.3.0.118 (Minecraft 26.3), JUnit 5, Python 3 + Pillow (prévias).

**Spec:** `docs/superpowers/specs/2026-12-19-magia-espacial-design.md` (seções "4 — Domínio do Espaço" e "Pontos
marcados"). Partida: `claude/spatial-stage2` (PR #51) até ele entrar na `main`.

## Global Constraints

- Tudo das etapas 1 e 2 continua valendo (seção `[spatial]`, nomes não mudam, pt-BR e en-US, geometria, prévia ao
  autor antes de cada visual).
- Teleporte **só para pontos marcados**, **na mesma dimensão**; abrir o portal **custa bastante mana e leva alguns
  segundos** (não serve de fuga). Sem portal com "janela" para o outro lado (não-meta do spec).
- Pontos marcados: até **3**, salvos no jogador, **continuam depois de morrer**.
- Chefes não podem ser levados.
- O Dissipar reaproveita os `negate` de cada magia (como a `Negation`), **não tira buffs de aliados** e tira deles
  só as magias ruins (Chrono Stasis, sapo, encolhido...).
- Ações do menu chegam ao servidor como pedido; o servidor confere tudo (índice válido, magia certa, dimensão).
- Versão: PR #52 → `mod_version=2.5.2`; payload `VERSION` 22 → 23.

## Review Focus

1. **Portal como fuga:** levar dano, mexer mais de 1,5 bloco ou trocar de magia durante a abertura cancela (mana já
   gasta não volta). Teste puro em `MarkRules.keepsOpening`.
2. **Destino bloqueado:** o ponto ficou dentro de uma parede (alguém construiu em cima): procura o primeiro lugar livre
   até 3 blocos acima; sem lugar, não teleporta e devolve a mana. Teste puro em `MarkRules.safeOffset`.
3. **Ponto em outra dimensão:** aparece no menu marcado como "em outra dimensão" e não abre portal.
4. **Barreira sem mana:** desliga sozinha com aviso; não fica negativa. Teste em `DominionRules.drain`.
5. **Dissipar em aliado com buff:** só sai o que é ruim (lista fixa); o `Sustain` e os buffs do aliado ficam.

---

### Task 1: Contas puras da etapa 3
- `MarkRules`: `add(List<Mark>, Mark, int max)` (substitui o mais antigo quando cheio? **não**: recusa e o menu pede
  para apagar um), `keepsOpening(double moved, boolean hurt, boolean sameMagic)`, `safeOffset(boolean[] free, int max)`
  (primeiro `i` com `free[i]` e `free[i+1]`, ou -1), `openTicks`.
- `DominionRules.drain(float mana, float perTick) -> float` (nunca abaixo de 0) e `approaching(pos, vel, center, r)`
  (projétil vindo na direção do mago dentro do raio).
- Testes primeiro: `MarkRulesTest`, `DominionRulesTest`.

### Task 2: Pontos marcados (dados, rede e menu)
- Attachment `SpatialMarks(List<Mark> marks, int selected)` com `Mark(String dim, BlockPos pos, String name)`,
  `copyOnDeath`.
- Payload servidor → cliente `SpatialMarksSync(...)` (ao entrar, ao mudar e ao renascer).
- Payload cliente → servidor `SpatialMarkAction(int action, int index)`: MARK (marca onde o mago está), SELECT,
  DELETE; o servidor valida.
- Aba "Pontos marcados" no menu M da Magia Espacial: 3 linhas com coordenadas, dimensão, botões **Marcar aqui**,
  **Escolher**, **Apagar**; o escolhido fica destacado.

### Task 3: Barreira (toque, liga/desliga)
- Liga e desliga no mesmo botão; gasta `barrier_mana_per_second` (padrão 3) enquanto ligada.
- Projéteis vindo na direção do mago a até `barrier_radius` (3) se desfazem (flechas e tridentes batem e caem, como
  na prisão: ninguém perde item); também desfaz as magias projéteis das outras escolas (bolas, raios a caminho).
- Desliga sozinha sem mana, ao morrer, ao trocar de magia ou ao sair.

### Task 4: Dissipar (Shift)
- Cubo de `dissipate_size` (≈ 8, ou seja, ~4 blocos para cada lado) em volta do ponto da mira.
- **Aliados:** tira os efeitos ruins de magia (Chrono Stasis, sapo, encolhido, prisão de vidro de outro mago).
- **Inimigos:** desfaz invocações, projéteis e zonas (os `negate` de cada magia, como a `Negation.area`, mas sem
  tocar no que é do próprio mago e dos aliados).
- Ganha 1 fragmento se desfez alguma coisa de inimigo.

### Task 5: Levar (Alt) — o portal para o ponto escolhido
- Precisa de um ponto escolhido na mesma dimensão; senão, mensagem e nada é gasto.
- Paga `portal_mana` (alto, 60); abre em `portal_open_ticks` (60 = 3 s), com o portal crescendo na frente do mago
  e outro no destino; durante a abertura vale `MarkRules.keepsOpening`.
- Leva junto **o alvo na mira a até 8 blocos** (não chefe), se houver; sem alvo, vai só o mago.
- Destino seguro com `safeOffset`; sem lugar, cancela e devolve a mana.

### Task 6: Visual (com prévia antes)
- Barreira: casca de placas de vidro quadradas girando devagar em volta do mago, que trincam onde um projétil some.
- Dissipar: o cubo da área se desenha e "varre" de fora para dentro, com cacos onde algo foi desfeito.
- Portal: um corte vertical que abre como a fenda do Corte (vidro e vazio), crescendo até a altura do mago; o
  destino recebe um igual; ao atravessar, os dois fecham em zíper.

### Task 7: Conferência final, documentação e PR
- README (slot 4 e pontos marcados), CHANGELOG `2.5.2`, versão, build, servidor (RCON), revisão final e PR.
