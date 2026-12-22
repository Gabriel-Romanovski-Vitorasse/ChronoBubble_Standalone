# Magia Espacial, etapa 5 — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Fechar a Magia Espacial: bônus do **Rei Mago**, **colisão** entre feitiços espaciais de magos diferentes,
a **Antimagia** cortando a magia espacial e os **ajustes finais** (os pontos menores deixados nas etapas 2 a 4).

**Architecture:**
- Contas puras em `CollisionRules` e `SpatialRules` (JUnit).
- O desfazer da magia espacial fica em `SpatialNegate.negate(level, c, r)`, chamado pela `Negation.area`, como os
  `negate` das outras escolas.
- A colisão roda no tick do `SpatialMagic`.

**Tech Stack:** Java 25, NeoForge 26.3.0.118 (Minecraft 26.3), JUnit 5.

**Spec:** `docs/superpowers/specs/2026-12-19-magia-espacial-design.md` ("Relações com o resto do mod", "Etapas" 5).
Partida: `claude/spatial-stage4` (PR #53) até ele entrar na `main`.

## Global Constraints

- **Tudo das etapas anteriores continua valendo.**
- **Colisão:** dois feitiços espaciais de magos diferentes que se encontram se anulam com uma explosão, **sem quebrar
  blocos**.
- **Antimagia:** as espadas e os golpes especiais cortam o corte em tensão, os cubos, os orbes, a barreira, a prisão,
  o portal abrindo e a entidade.
- **Rei Mago:** uma coluna nova do Espaço nas 4 peças e no conjunto.
- **Versão:** PR #54, `mod_version=2.5.4`. O payload `VERSION` passa de 24 para 25.

## Rei Mago (Espaço)

| Peça | Bônus |
|---|---|
| Estrela | os Fragmentos de Espaço não somem fora de luta |
| Manto | a barreira gasta metade da mana |
| Vestes | o Corte Espacial recarrega 25% mais rápido (toque, Shift e Alt) |
| Botas | o Corte e Passo vai 50% mais longe |
| Conjunto | o Terço do Céu dura 50% mais |

## Review Focus

1. **Aliados não colidem:** dois magos espaciais aliados (PvP desligado) lutando juntos não anulam os orbes um do
   outro. A regra é a mesma do Dissipar (`DominionRules.spares`). Teste: `CollisionRules.collides`.
2. **A colisão nunca quebra blocos nem fere:** o "estouro" é só visual e som.
3. **Antimagia no Terço do Céu:** um corte da Antimagia que encosta na área da entidade (a até `r` do centro) a
   desfaz. Se havia um Apagar o Mundo a caminho, ele não sai.
4. **Pacote de blocos voltando:** nunca passa de 512 posições, mesmo com config extrema. Teste: `CollisionRules`
   não; teste em `common/` com uma função pura de lotes.
5. **Trocar de dimensão** limpa no cliente a entidade e a barreira desenhadas na dimensão antiga.

---

### Task 1: Contas puras
- **`CollisionRules`**
  - `segmentDistance(double[] a, double[] b, double[] p) -> double`: distância do ponto `p` ao segmento `ab`.
  - `collides(double dist, double reach, boolean sameOwner, boolean spared) -> boolean`: `!sameOwner && !spared && dist <= reach`.
- **`SpatialRules`** (bônus do Rei Mago)
  - `kingCooldown(int base, boolean legs) -> int`: `round(base * 0.75)` com as vestes.
  - `kingStep(int base, boolean boots) -> int`: `round(base * 1.5)` com as botas.
  - `kingBarrier(double perSecond, boolean robe) -> double`: a metade com o manto.
  - `kingThird(int ticks, boolean full) -> int`: `round(ticks * 1.5)` com o conjunto.
- **`common/Batches.split(int size, int max) -> int[]`**: os tamanhos dos lotes; cada um ≤ `max` e a soma = `size`.
- **Testes primeiro**, com os valores exatos:
  - segmento `(0,0,0)–(10,0,0)`: o ponto `(5,3,0)` dá 3; o ponto `(-4,3,0)` dá 5;
  - `collides(0.5, 0.6, false, false)` é verdadeiro; com `sameOwner` ou `spared`, é falso;
  - `kingCooldown(16, true) == 12`, `kingStep(10, true) == 15`, `kingBarrier(3, true) == 1.5`, `kingThird(600, true) == 900`;
  - `split(1200, 512)` dá `{512, 512, 176}`; `split(0, 512)` dá `{}`.

### Task 2: Rei Mago
- **Usos:**
  - Estrela: `SpaceFragments.tick` não faz os fragmentos sumirem com a estrela.
  - Manto: `SpatialDominion` (custo da barreira).
  - Vestes: `SpatialCut` (as 3 recargas).
  - Botas: `SpatialCut` (o alcance do passo).
  - Conjunto: `HeavenThird.summon` (a duração).
- **Tooltips:** `wizard_king_*.spatial` e `wizard_king.set_spatial` em pt_br e en_us, com a cor azul
  (`ChatFormatting.BLUE`).
- **README:** a coluna Espaço na tabela do Rei Mago.

### Task 3: Colisão
- **Orbe × orbe** de magos que não se poupam, a até 0,6: os dois somem.
- **Corte × orbes:** o estalo de um corte passa a até 0,6 dos orbes de outro mago e eles somem.
- **Terço × Terço:** centros mais perto que o raio. As duas entidades acabam, e um Apagar o Mundo a caminho não sai.
- **Em toda colisão:** `SpatialFx.CLASH` (13 → novo 15), som de vidro quebrando e nenhum dano nem bloco.
- **Visual:** um anel de cacos ciano e roxo que se expande (geometria, sem prévia nova: reaproveita o `biteFx`
  maior). Ruling registrada se mudar.

### Task 4: Antimagia
- **`SpatialNegate.negate(ServerLevel, Vec3 c, double r) -> int` desfaz:**
  - os orbes a até `r` (os de todos os magos);
  - as barreiras dos jogadores a até `r + barrier_radius`;
  - as celas a até `r` (quem estava preso sai);
  - os cubos e prismas em tensão (`SpaceCube.PENDING`) e os cortes em tensão (`SpatialCut.PENDING`) a até `r`;
  - os portais abrindo de magos a até `r`;
  - o Terço do Céu cujo centro está a até `r + third_radius`.
- **Uso:** a `Negation.area` soma o retorno, de modo que a Antimagia ganha Energia Negra.

### Task 5: Ajustes finais, documentação e PR
- **Pontos menores:**
  - `SpatialErase.seams` manda os lotes de `Batches.split(n, 512)`.
  - Barreira: `barrierFx` vai por `sendToPlayersTrackingEntityAndSelf`.
  - Portal: guarda a dimensão e cancela se ela muda.
  - O cliente limpa `ClientHeavenThird` e as barreiras ao trocar de dimensão.
  - O javadoc solto do `SpatialOrbs` volta ao lugar.
- **README:** a Magia Espacial sai de "(em construção)"; a seção "Relações".
- **CHANGELOG** 2.5.4, versão; o spec passa ao status "concluído".
- **Para terminar:** build, servidor, revisão final e PR.
