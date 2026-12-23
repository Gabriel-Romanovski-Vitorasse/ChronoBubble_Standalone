# Mana Method, etapa 1 (2.6.4) — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Segurar V escreve um círculo de runas com a mana natural do lugar, e o próximo Sacrifício do Cubo sai ampliado,
até 512 blocos.

**Architecture:** As contas ficam em `ManaMethodRules` (pura, JUnit). `ManaCircles` guarda no servidor quem escreve ou tem o
círculo pronto e avisa os clientes só nas mudanças de estado; `NaturalMana` lê o bioma por tags. `SpaceCube` pergunta o
estágio e gasta o círculo só quando a magia saiu. O cliente desenha as runas por código.

**Tech Stack:** Java 25, NeoForge 26.3.0.118 (Minecraft 26.3), JUnit 5.

**Spec:** `docs/superpowers/specs/2026-12-23-mana-method-design.md`. Prévia aprovada: `tools/previews/mana_method_preview.py`.

## Global Constraints

- Só o slot 3 (toque, Shift, Alt) é ampliado nesta versão. Lançar outro slot não gasta o círculo.
- Estágios em 20, 40 e 70 ticks. Lugar rico: ×0,75. Pobre: ×1,5 e no máximo o estágio 2.
- Pronto por 120 ticks. Recarga por estágio usado: 160, 280, 400. Quebrado ou vencido: 100. Velocidade −40% escrevendo.
- O mago paga 2/3, 1/3 e 0 da mana da magia nos estágios 1, 2 e 3. Fragmentos e recarga da magia não mudam.
- Poliedro 4×4×16, 4×4×24, 4×4×32 e +2, +4, +7 de dano. Cubo 6, 7, 8 e +2, +4, +7. Prisão: +1, +2, +3 presos a até 5 blocos.
- **Nunca mais de 512 blocos apagados com círculo.** Tensão: +3 ticks por estágio. Medida da config maior que a do estágio: vale a da config.
- Sem a tecla, nada do que existe muda. Runas são desenhos nossos. Nada de partículas em massa.
- `mod_version=2.6.4`, `Payloads.VERSION` de 30 para 31. PR #64 para a `main`.

## Review Focus

1. **O mago dentro do cubo de 8×8×8 mirado perto:** a coluna embaixo dele não pode sumir (Tarefa 3, servidor).
2. **Tecla presa** ao abrir menu, trocar de janela ou morrer: o círculo solta em vez de escrever para sempre (Tarefas 2 e 4).
3. **Lançar no mesmo tick em que leva dano:** ou quebra ou sai ampliado, nunca os dois, e nunca gasta duas vezes (Tarefa 2).
4. **Config com medidas grandes** (poliedro 9×9×48) e círculo: o teto de 512 vale, e sem círculo continua como hoje (Tarefa 1).
5. **Quem começa a ver o mago no meio da escrita** vê o estágio certo, não um círculo do zero (Tarefas 2 e 4).

---

### Task 1: As contas

**Files:** Create `ManaMethodRules.java`; Modify `SpatialShapes.java`; Test `ManaMethodRulesTest.java`, `SpatialShapesTest.java`

**Interfaces — Produces:**
- `enum Place { RICH, COMMON, POOR }`
- `int[] times(int[] base, Place)`: os ticks de cada estágio; `POOR` devolve só dois.
- `int stage(int elapsed, int[] times)`: 0 a 3.
- `double manaCost(double base, int stage)`; `int recharge(int stage, int[] perStage, int broken)` (estágio 0 = `broken`).
- `double[] prism(int stage, double w, double h, double l)`; `int cube(int stage, int size)`; `float bonus(int stage)`.
- `int eraseLimit(int stage, int config)`: sem círculo, a config; com ele, 512. `int windup(int stage, int base)`; `int extraPrisoners(int stage)`.
- `SpatialShapes.block(int cx, int cy, int cz, int size)`: como `cube`, aceitando par: de `c − size/2` a `c − size/2 + size − 1`.

- [ ] **Step 1: testes que falham**

```java
assertArrayEquals(new int[] { 15, 30, 53 }, times(BASE, RICH));      // BASE = {20, 40, 70}
assertArrayEquals(new int[] { 30, 60 }, times(BASE, POOR));
assertEquals(0, stage(19, BASE)); assertEquals(1, stage(20, BASE)); assertEquals(3, stage(70, BASE)); assertEquals(3, stage(9999, BASE));
assertEquals(2, stage(9999, times(BASE, POOR)));
assertEquals(30, manaCost(30, 0)); assertEquals(20, manaCost(30, 1), 1e-9); assertEquals(10, manaCost(30, 2), 1e-9); assertEquals(0, manaCost(30, 3));
assertArrayEquals(new double[] { 4, 4, 32 }, prism(3, 3, 3, 15)); assertArrayEquals(new double[] { 9, 9, 48 }, prism(3, 9, 9, 48));
assertEquals(8, cube(3, 5)); assertEquals(11, cube(3, 11)); assertEquals(5, cube(0, 5));
assertEquals(512, eraseLimit(3, 1000)); assertEquals(200, eraseLimit(0, 200));
// volumes: block(…, 6/7/8) = 216/343/512 sem repetir; prism reto 4×4×16/24/32 = 256/384/512 partindo de um canto de bloco
```

- [ ] **Step 2:** `./gradlew test --tests '*ManaMethodRules*' --tests '*SpatialShapes*'` → FAIL (não compila: classe ausente)
- [ ] **Step 3:** implementar. Arredondar os tempos com `Math.round`.
- [ ] **Step 4:** o mesmo comando → PASS
- [ ] **Step 5:** commit "Mana Method: contas"

### Task 2: O círculo no servidor

**Files:** Create `ManaMethodConfig.java`, `NaturalMana.java`, `ManaCircles.java`, `data/chrono_bubble/tags/worldgen/biome/mana_rich.json`, `mana_poor.json`; Modify `Config.java`, `Payloads.java`, `ServerEvents.java`, `MagicSchool.java`, `SpatialSchool.java`, `SpatialNegate.java`

**Interfaces:**
- Consumes: `ManaMethodRules`.
- Produces: `MagicSchool.usesManaMethod()` (padrão `false`, Espacial `true`);
  `ManaCircles.key(ServerPlayer, boolean down)`, `int stage(ServerPlayer)` (escrevendo ou pronto), `void spend(ServerPlayer)`,
  `void breakCircle(ServerPlayer)`, `tick`, `sendState`, `forget`, `clear`, `int negate(ServerLevel, Vec3, double)`;
  `NaturalMana.at(ServerPlayer) → Place`.
- Pacotes: `ManaKey(boolean down)` para o servidor; `ManaCircle(int owner, int state, int place, int elapsed, int[] times, int stage)`
  para quem vê, com estados `WRITING, READY, CAST, BROKEN, OFF`.

Decisões:
- Tags: ricos = `#is_forest`, `#is_jungle`, `#is_taiga`, `#is_ocean`, pântanos, `lush_caves`, `mushroom_fields`; pobres =
  `desert`, `#is_badlands`, `#is_nether`, `#is_end`, `deep_dark`. O lugar é lido ao começar e vale até o fim.
- Quebra no `LivingDamageEvent.Post` com dano maior que 0, então o que a barreira segurou por inteiro não conta. Pronto, o
  círculo não quebra com dano.
- Escrever para sozinho e fica pronto 100 ticks depois do último estágio, para uma tecla presa não travar o mago.
- Depois de lançar é preciso soltar e apertar de novo. Lançar no estágio 0 sai normal e a escrita continua.
- Sai sem recarga: soltar antes do estágio 1. Perde: morte, troca de magia ou dimensão, saída, Antimagia, `MagicCut.blocks`.

- [ ] **Step 1:** config `[mana_method]` (`enabled`, `stage_ticks_1..3`, `slowness`, `ready_ticks`, `recharge_1..3`, `recharge_broken`), tags e pacotes
- [ ] **Step 2:** `NaturalMana` e `ManaCircles`, ligados aos eventos e à Antimagia
- [ ] **Step 3:** cenário temporário no servidor com jogador simulado. Esperado: estágios nos ticks 20, 40 e 70 na planície;
  15, 30 e 53 na floresta; 30 e 60 no deserto, sem o 3; velocidade −40% escrevendo e normal depois; dano quebra com recarga
  100; pronto vence em 120; tecla presa vira pronto; dano e lançamento no mesmo tick gastam uma vez só
- [ ] **Step 4:** `./gradlew build` → SUCCESSFUL; commit "Mana Method: círculo no servidor" sem o cenário

### Task 3: O Sacrifício do Cubo ampliado

**Files:** Modify `SpaceCube.java`

**Interfaces — Consumes:** `ManaCircles.stage/spend`, as contas da Tarefa 1.

Decisões:
- `spend` só depois que `pay` aceitou. Sem alvo, sem Fragmentos ou em recarga, o círculo fica.
- Cubo com círculo usa `block` e tira a coluna do mago com `outsideColumn`. Sem círculo, continua igual a hoje.
- Prisão: os extras são os inimigos vivos mais perto do alvo, a até 5 blocos, que `Combat.canHurt` aceita, sem chefes e sem
  quem já está preso. Os Fragmentos gastos alongam só a cela do alvo.

- [ ] **Step 1:** cenário no servidor, antes de mudar o código, pedindo 512 num chão cheio de pedra. Esperado: falha com 125 e 135
- [ ] **Step 2:** implementar nos três modos
- [ ] **Step 3:** o cenário de novo. Esperado: cubo 216, 343 e 512; poliedro reto 256, 384 e 512; inclinado nunca passa de 512;
  dano 23 e 25 no estágio 3 (sem armadura); mana gasta 0 no estágio 3; prisão com 4 presos; chão sob o mago intacto; todos os
  blocos voltam; sem círculo, 125 e 135 como hoje; Antimagia no meio da tensão desfaz
- [ ] **Step 4:** cenários antigos da luta espacial (`withcheckH`, `withcheckJ`) → iguais aos da 2.6.3
- [ ] **Step 5:** `./gradlew build` → SUCCESSFUL; commit "Sacrifício do Cubo até 512 blocos"

### Task 4: Tecla, runas e indicador

**Files:** Create `client/RuneShapes.java` (pura), `client/ClientManaCircles.java`; Modify `ChronoBubbleClient.java`, `ClientPayloads.java`, `WorldEffects.java`, `CombatBar.java`, `ClientSpatialBreaks.java`; Test `RuneShapesTest.java`

**Interfaces — Consumes:** `ManaKey`, `ManaCircle`, `ManaMethodRules.stage`.

Decisões:
- Tecla `key.chrono_bubble.mana_method`, V. Manda `ManaKey` só quando muda; abrir tela ou perder o foco conta como soltar.
- As 12 runas, tamanhos, raios e cores são os da prévia aprovada. O contorno é um traço largo âmbar e, por cima, um claro.
- Primeira pessoa: círculo das mãos 0,45 abaixo dos olhos e afastado; faixa some a menos de 2 blocos da câmera.
- `CAST`: as runas voam 6 ticks para onde o mago olha. `BROKEN`: espalham e apagam em 12.
- Indicador perto da mira: 3 marcas que enchem, cor do lugar (verde, dourado, cinza) e a recarga.
- Cubinhos: acima de 200 blocos de volume só a casca é desenhada (296 no cubo de 8, contra 372).

- [ ] **Step 1:** teste `RuneShapes`: 12 runas, todos os pontos entre −1 e 1, nenhuma vazia → FAIL, implementar, PASS
- [ ] **Step 2:** tecla, estado no cliente, desenho e indicador
- [ ] **Step 3:** fotos no Minecraft de verdade, em primeira e terceira pessoa: os 3 estágios, pronto, quebra, cubo de 8×8×8 e
  poliedro de 32 com a magia lançada de verdade. Esperado: mira livre, runas legíveis, cores da prévia. Comparar e corrigir
- [ ] **Step 4:** `./gradlew build` → SUCCESSFUL; commit "Mana Method: runas, tecla e indicador"

### Task 5: Textos e entrega

**Files:** Modify `SpellsScreen.java`, `lang/*.json`, `README.md`, `CHANGELOG.md`, `gradle.properties`

- [ ] **Step 1:** menu de magias com a técnica e os números vindos da config; README, CHANGELOG, versão 2.6.4, protocolo 31
- [ ] **Step 2:** conferir que nenhum teste temporário, mundo ou config local ficou; `./gradlew clean build` → SUCCESSFUL, 0 falhas
- [ ] **Step 3:** revisão do ramo inteiro, com os 5 pontos do Review Focus; corrigir o que for importante
- [ ] **Step 4:** push e PR #64 para a `main`
