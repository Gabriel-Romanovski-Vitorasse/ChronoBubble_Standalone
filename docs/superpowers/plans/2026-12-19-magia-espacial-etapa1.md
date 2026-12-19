# Magia Espacial, etapa 1 — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A Magia Espacial jogável com o Grimório do Espaço, os Fragmentos de Espaço e o **Corte Espacial** completo
(toque, Shift, Alt), com blocos apagados que voltam sozinhos.

**Architecture:** Uma `MagicSchool` nova (`SpatialSchool`) no registro `MagicSchools`, com uma classe por parte
(`SpatialMagic`, `SpatialCut`, `SpaceFragments`, `SpatialErase`). A lógica de devolver blocos da Chrono Anastasis vira
`common/BlockRestore`, usada pelas duas magias. As contas puras ficam em `SpatialRules` e `SpatialShapes` (JUnit).
No cliente, um `ClientMagicSchool` do Espaço e um `ClientSpatialFx` que desenha os cortes por geometria.

**Tech Stack:** Java 25, NeoForge 26.3.0.118 (Minecraft 26.3), JUnit 5, Python 3 + Pillow (texturas).

**Spec:** `docs/superpowers/specs/2026-12-19-magia-espacial-design.md`

## Global Constraints

- Id da magia: `Magic.SPATIAL = "spatial"`; item `chrono_bubble:spatial_grimoire`; seção de config `[spatial]`.
- Nomes de itens, entidades, payloads, chaves de config e de tradução já existentes não mudam.
- Textos em pt-BR e en-US; nomes parecidos com as inspirações, não iguais.
- Efeitos desenhados por geometria; partículas só como detalhe (no máximo poucas por golpe).
- Blocos apagados nunca duplicam itens e sempre voltam (também quando o servidor fecha).
- Nunca apagar: blocos com block entity, `destroySpeed < 0`, líquidos, blocos dentro de estruturas da tag
  `chrono_bubble:erase_protected`, e onde o evento de quebra for cancelado (proteção de spawn e mods de proteção).
- Cada magia nova entra pelo registro (`MagicSchools`, `ClientMagicSchools`), sem `if` por magia em `Payloads`/`ServerEvents`.
- Commits terminam com as linhas de atribuição da sessão; nenhum identificador de modelo nos commits.

## Review Focus

1. **Buraco tapado antes de voltar:** o jogador põe um bloco no buraco; a volta não pode apagar o bloco novo
   (só volta onde está ar ou bloco substituível). Teste em `BlockRestore`, via a regra pura `RestorePacing.canRestore`.
2. **Servidor fechando com blocos apagados:** tudo volta na hora em `SpatialSchool.clear()`. Conferir no teste de servidor.
3. **Shift (corte e passo) contra parede, borda do mundo ou lava:** o destino é o último ponto seguro (2 blocos de
   ar, chão abaixo não é lava, dentro dos limites de altura); se não houver, não teleporta e não cobra. Teste em
   `SpatialShapesTest` para a parte pura (`stepDistance`).
4. **Apagar o apoio de tochas, areia e cascalho:** apagar com `Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE`
   (sem atualizar vizinhos), então nada cai nem solta item; a água em volta não entra no buraco.
5. **Proteção:** dentro da Torre dos Grimórios e da Masmorra Arcana nada é apagado, e com
   `spatial_erase_blocks = false` também não. Conferir no teste de servidor (RCON).

---

### Task 1: Contas puras da Magia Espacial

**Files:**
- Create: `src/main/java/com/gabriel/chronobubble/SpatialRules.java`
- Create: `src/main/java/com/gabriel/chronobubble/SpatialShapes.java`
- Create: `src/main/java/com/gabriel/chronobubble/common/RestorePacing.java`
- Test: `src/test/java/com/gabriel/chronobubble/SpatialRulesTest.java`, `SpatialShapesTest.java`, `common/RestorePacingTest.java`

**Interfaces (Produces; nenhuma classe importa Minecraft):**
- `SpatialRules.blendArmor(float raw, float afterArmor, float pierce) -> float` = `pierce*raw + (1-pierce)*afterArmor`, `pierce` preso em [0,1].
- `SpatialRules.sequenceCuts(int fragments, int base, int maxExtra) -> int` = `base + min(fragments, maxExtra)` (fragments < 0 conta 0).
- `SpatialRules.fragmentsAfterHit(int count, int max) -> int` = `min(max, count + 1)`.
- `SpatialRules.decays(long now, long lastHit, int graceTicks, int intervalTicks) -> boolean`: true quando `now - lastHit > graceTicks` e `(now - lastHit - graceTicks) % intervalTicks == 0`.
- `SpatialShapes.line(double ox, double oy, double oz, double dx, double dy, double dz, double length) -> int[][]`: blocos (x,y,z) que o segmento atravessa, em ordem, sem repetir (DDA de voxels).
- `SpatialShapes.stepDistance(boolean[] passable, int max) -> int`: `passable[i]` diz se o bloco i+1 à frente é seguro para ficar; devolve o maior i+1 ≤ max com passable[i] e todos antes atravessáveis; 0 se nenhum.
- `RestorePacing.perTick(int total, int spreadTicks) -> int` = `max(1, ceil(total / spreadTicks))`.
- `RestorePacing.canRestore(boolean air, boolean replaceable) -> boolean` = `air || replaceable`.

- [ ] **Step 1: Write the failing tests**

```java
// SpatialRulesTest
assertEquals(10F, SpatialRules.blendArmor(10F, 4F, 1F), 1e-6F);
assertEquals(4F, SpatialRules.blendArmor(10F, 4F, 0F), 1e-6F);
assertEquals(7F, SpatialRules.blendArmor(10F, 4F, 0.5F), 1e-6F);
assertEquals(10F, SpatialRules.blendArmor(10F, 4F, 3F), 1e-6F);      // pierce preso em 1
assertEquals(3, SpatialRules.sequenceCuts(0, 3, 3));
assertEquals(5, SpatialRules.sequenceCuts(2, 3, 3));
assertEquals(6, SpatialRules.sequenceCuts(9, 3, 3));
assertEquals(3, SpatialRules.sequenceCuts(-1, 3, 3));
assertEquals(9, SpatialRules.fragmentsAfterHit(9, 9));
assertEquals(1, SpatialRules.fragmentsAfterHit(0, 9));
assertFalse(SpatialRules.decays(100, 50, 160, 200));                 // ainda em luta
assertTrue(SpatialRules.decays(50 + 160 + 200, 50, 160, 200));
assertFalse(SpatialRules.decays(50 + 160 + 199, 50, 160, 200));
// SpatialShapesTest
assertArrayEquals(new int[][] {{0,0,0},{1,0,0},{2,0,0},{3,0,0}}, SpatialShapes.line(0.5,0.5,0.5, 1,0,0, 3));
assertEquals(1, SpatialShapes.line(0.5,0.5,0.5, 0,0,1, 0.2).length);
int[][] diag = SpatialShapes.line(0.5,0.5,0.5, 1,1,0, 3);            // sem repetição e contíguo
for (int i = 1; i < diag.length; i++) assertEquals(1, Math.abs(diag[i][0]-diag[i-1][0]) + Math.abs(diag[i][1]-diag[i-1][1]) + Math.abs(diag[i][2]-diag[i-1][2]));
assertEquals(3, SpatialShapes.stepDistance(new boolean[] {true, true, true, false}, 10));
assertEquals(0, SpatialShapes.stepDistance(new boolean[] {false, true}, 10));
assertEquals(2, SpatialShapes.stepDistance(new boolean[] {true, true, true}, 2));
// RestorePacingTest
assertEquals(1, RestorePacing.perTick(0, 40));
assertEquals(1, RestorePacing.perTick(40, 40));
assertEquals(3, RestorePacing.perTick(81, 40));
assertTrue(RestorePacing.canRestore(true, false));
assertTrue(RestorePacing.canRestore(false, true));
assertFalse(RestorePacing.canRestore(false, false));
```

- [ ] **Step 2: Run** `./gradlew test` — Expected: FAIL (classes não existem).
- [ ] **Step 3: Implement** as três classes com as assinaturas acima (classes `final`, construtor privado).
- [ ] **Step 4: Run** `./gradlew test` — Expected: PASS (todos os testes, os antigos também).
- [ ] **Step 5: Commit** `Magia Espacial: contas puras (armadura, sequência, fragmentos, linha de blocos, volta)`.

---

### Task 2: `BlockRestore` comum e a Chrono Anastasis usando ela

**Files:**
- Create: `src/main/java/com/gabriel/chronobubble/common/BlockRestore.java`
- Modify: `src/main/java/com/gabriel/chronobubble/TimeArts.java` (tira `Restore` e o laço de `tick`; `Lost` continua lá para a memória de explosões)

**Interfaces:**
- Consumes: `RestorePacing.perTick`, `RestorePacing.canRestore`.
- Produces:
  - `record BlockRestore.Saved(BlockPos pos, BlockState state)`.
  - `interface BlockRestore.OnRestore { void restored(ServerLevel level, Saved block); }`.
  - `BlockRestore.schedule(ResourceKey<Level> dim, List<Saved> blocks, long startTick, int spreadTicks, OnRestore fx)`:
    a partir de `startTick` (tempo do mundo), devolve os blocos na ordem da lista, `perTick` por tick.
  - `BlockRestore.tick(MinecraftServer server)`, `restoreAll(MinecraftServer server)` (devolve tudo na hora, sem efeito),
    `clear()`, `pending() -> int`.
  - Uma instância por magia: `TimeArts.RESTORE` e `SpatialErase.RESTORE`.

- [ ] **Step 1:** Implementar `BlockRestore` com a regra do laço atual de `TimeArts.tick`: só volta se `RestorePacing.canRestore(state.isAir(), state.canBeReplaced())` e `level.isLoaded(pos)`; setBlock com `Block.UPDATE_ALL`; chama `fx.restored`.
- [ ] **Step 2:** Em `TimeArts`, `anastasis` passa a chamar `RESTORE.schedule(dim, saved, now, ANASTASIS_TICKS, (lvl, b) -> { takeDrop(...); partícula dourada 1 em 3 })`, `tick` chama `RESTORE.tick(server)`, `clear` chama `RESTORE.clear()`.
- [ ] **Step 3: Run** `./gradlew build` — Expected: BUILD SUCCESSFUL, testes passando.
- [ ] **Step 4: Servidor:** `./gradlew runServer` chega em `Done (` sem erro do mod. (Lançar a Anastasis precisa de um jogador; fica na lista de teste do autor no jogo.)
- [ ] **Step 5: Commit** `BlockRestore comum (a Chrono Anastasis passa a usar)`.

---

### Task 3: A magia no mod (grimório, config, escola, menu, HUD, ícones)

**Files:**
- Modify: `Magic.java` (`SPATIAL`), `ChronoBubble.java` (item `SPATIAL_GRIMOIRE` como os outros, aba criativa),
  `MagicSchools.java` (registra `SpatialSchool`), `GrimoireEvents.java` (`magicLiteral(Magic.SPATIAL)`),
  `TimeGrimoire.java` (cor ciano `ChatFormatting.AQUA` com vidro: som `GLASS_BREAK` ao despertar),
  `Config.java` (chama `SpatialConfig.define(s)` depois de `AntimagicConfig.define(s)`),
  `client/ClientMagicSchools.java` (`SpatialView`), `client/SpellsScreen.java` (`spatialEntries(int)`),
  `client/GrimoireRenderer.java` (`Book.of("spatial", 0x7FE8FF)`), `lang/pt_br.json`, `lang/en_us.json`,
  `data/chrono_bubble/tags/item/grimoires.json`, `tools/textures/make_book_grimoires.py` (paleta `spatial`:
  capa branco-gelo, moldura ciano, selo de cubo com miolo roxo).
- Create: `SpatialSchool.java`, `SpatialMagic.java`, `SpatialConfig.java`, `tools/textures/make_spatial_icons.py`,
  `assets/chrono_bubble/items/spatial_grimoire.json`, `models/item/spatial_grimoire.json`,
  texturas `textures/item/spatial_grimoire.png`, `textures/entity/spatial_grimoire_book.png`,
  `textures/gui/spell_<nome>.png` (5 ícones).

**Interfaces:**
- Produces:
  - `SpatialMagic.CUT = 0, ORBS = 1, CUBE = 2, DOMINION = 3, THIRD = 4`;
    `SpatialMagic.NAMES = { "spatial_cut", "archangel_orbs", "space_cube", "space_dominion", "heaven_third" }`.
  - `SpatialMagic.onCast(ServerPlayer p, int spell, int mode)`: slot 0 → `SpatialCut.cast(p, mode)`; outros →
    `Messages.bar(p, GRAY, "spatial_soon")`.
  - `SpatialMagic.pay(ServerPlayer p, int key, int slot, double mana, int cooldown) -> boolean` (igual ao da Estrela, com `COOLDOWNS` próprio).
  - `SpatialMagic.tick(MinecraftServer)` chama `SpaceFragments.tick`, `SpatialCut.tick`, `SpatialErase.tick`.
  - `SpatialSchool`: `onCast`, `tick`, `forget(UUID)` (fragmentos e sequência), `clear()` (→ `SpatialErase.RESTORE.restoreAll(server)` e limpa tudo; o `clear` recebe o servidor por `ServerLifecycleHooks.getCurrentServer()`), `sendState` (fragmentos do alvo).
  - `SpatialConfig` (seção `[spatial]`), valores iniciais:
    `cut_mana 12`, `cut_damage 7.0`, `cut_range 5.0`, `cut_pierce 0.5`, `cut_cooldown 16` (ticks),
    `step_mana 20`, `step_range 10`, `step_cooldown 40`,
    `sequence_mana 30`, `sequence_base 3`, `sequence_max_extra 3`, `sequence_step 3.0`, `sequence_interval 6`, `sequence_cooldown 120`,
    `fragments_max 9`, `fragments_grace 160`, `fragments_decay_interval 200`,
    `erase_blocks true`, `erase_return_seconds 30`, `erase_return_spread 40`, `cut_erase_limit 6`.
- Ícones (`make_spatial_icons.py`, 16x16, mesmo jeito de `make_antimagic_icons.py`): corte (fenda diagonal ciano com
  vazio roxo), orbes (5 bolinhas roxas), cubo (cubo de vidro trincado), domínio (escudo de placas de vidro),
  terço (anel com um olho/cubo no centro).
- Menu: entradas do Corte com `normal_n`, `shift_n`, `alt_n` usando os números da config; os outros 4 só com `desc`
  e a linha "em breve" (`menu.chrono_bubble.soon`).
- HUD (`SpatialView.hud`): `Hud.mana(...)` e, embaixo, 9 quadradinhos (cheios ciano para os fragmentos que tem,
  vazios cinza para os outros), lidos de `ClientSpatialFx.fragmentsOf(p.getId())`.

- [ ] **Step 1:** Rodar `python3 tools/textures/make_book_grimoires.py` e `python3 tools/textures/make_spatial_icons.py`; abrir as imagens geradas e **mandar a prévia para o autor** (grimório e 5 ícones numa imagem só, ampliada).
- [ ] **Step 2:** Fazer as mudanças de código e textos acima.
- [ ] **Step 3: Run** `./gradlew build` — Expected: BUILD SUCCESSFUL.
- [ ] **Step 4: Servidor (RCON):** `chronobubble awaken spatial <jogador>` não tem jogador; conferir `give @a chrono_bubble:spatial_grimoire` não dá erro, o servidor chega em `Done (` e a config gerada tem a seção `[spatial]` com as chaves acima.
- [ ] **Step 5: Commit** `Magia Espacial: grimório, escola, config, menu, HUD e ícones`.

---

### Task 4: Fragmentos de Espaço

**Files:**
- Create: `SpaceFragments.java`; `Payloads.java` (record `SpatialFragments(int entity, int count, int max)`, registrado como os outros e enviado ao próprio jogador e a quem o vê).
- Create: `client/ClientSpatialFx.java` (guarda fragmentos por entidade; `fragmentsOf(int)`, `maxOf(int)`).
- Modify: `client/ClientPayloads.java`, `client/WorldEffects.java` (desenha os fragmentos orbitando: cubinhos de vidro ciano de 0,12 bloco, girando em volta do peito, raio 0,9).

**Interfaces:**
- Consumes: `SpatialRules.fragmentsAfterHit`, `SpatialRules.decays`.
- Produces: `SpaceFragments.add(ServerPlayer p)`, `count(ServerPlayer p) -> int`, `spend(ServerPlayer p, int n) -> int` (quantos gastou), `tick(MinecraftServer)`, `forget(UUID)`, `clear()`, `sync(ServerPlayer owner)`.

- [ ] **Step 1:** Implementar; `add` marca `lastHit = gameTime`; `tick` aplica `decays` (perde 1).
- [ ] **Step 2: Run** `./gradlew build` — Expected: BUILD SUCCESSFUL.
- [ ] **Step 3: Commit** `Magia Espacial: Fragmentos de Espaço (HUD e órbita)`.

---

### Task 5: Blocos apagados (`SpatialErase`)

**Files:**
- Create: `SpatialErase.java`; tag `data/chrono_bubble/tags/worldgen/structure/erase_protected.json`
  (`chrono_bubble:grimoire_tower`, `chrono_bubble:arcane_dungeon`).
- Modify: `Payloads.java` (record `SpatialFx(int kind, int owner, Vec3 a, Vec3 b, int ticks)`; `FX_CUT = 0, FX_STEP = 1, FX_SEAM = 2`).

**Interfaces:**
- Consumes: `BlockRestore`, `SpatialShapes.line`.
- Produces:
  - `SpatialErase.RESTORE` (instância de `BlockRestore`).
  - `SpatialErase.canErase(ServerPlayer p, ServerLevel level, BlockPos pos) -> boolean`: regras da Global Constraints; o
    evento de quebra é `NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, pos, state, p))` e conta o cancelamento;
    estrutura protegida por `level.structureManager().getStructureWithPieceAt(pos, TAG).isValid()`; `erase_blocks=false` → sempre false.
  - `SpatialErase.erase(ServerPlayer p, ServerLevel level, List<BlockPos> positions, int limit) -> int`: apaga até
    `limit` blocos permitidos com `setBlock(pos, AIR, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE)`, sem drop; agenda a
    volta com `schedule(dim, saved, now + erase_return_seconds*20, erase_return_spread, fx)` onde `fx` manda `FX_SEAM` no bloco.
  - `SpatialErase.tick(MinecraftServer)` → `RESTORE.tick`.

- [ ] **Step 1:** Implementar.
- [ ] **Step 2: Run** `./gradlew build` — Expected: BUILD SUCCESSFUL.
- [ ] **Step 3: Commit** `Magia Espacial: blocos apagados que voltam`.

---

### Task 6: Corte Espacial (toque, Shift e Alt)

**Files:**
- Create: `SpatialCut.java`; damage type `data/chrono_bubble/damage_type/spatial_cut.json` (`message_id "spatial_cut"`, `exhaustion 0.1`, `scaling "when_caused_by_living_non_player"`) e na tag `data/minecraft/tags/damage_type/bypasses_armor.json` (`replace: false`).
- Modify: `ChronoBubble.java` (ResourceKey `SPATIAL_CUT_DAMAGE`), lang (`death.attack.spatial_cut`, `.player`), `SpatialMagic`.

**Interfaces:**
- Consumes: `SpatialMagic.pay`, `SpaceFragments.add/spend`, `SpatialErase.erase`, `SpatialRules.*`, `SpatialShapes.*`, `Payloads.SpatialFx`, `Combat.canHurt`.
- Produces: `SpatialCut.cast(ServerPlayer p, int mode)`, `tick(MinecraftServer)`, `forget(UUID)`, `clear()`.
- Regras:
  - **Toque:** acerta quem está num cone estreito (até `cut_range`, ±25°) e `Combat.canHurt`; dano =
    `blendArmor(cut_damage, CombatRules.getDamageAfterAbsorb(alvo, cut_damage, source, armadura, dureza), cut_pierce)`
    com a fonte `SPATIAL_CUT_DAMAGE` (que já ignora armadura). Cada alvo atingido → `SpaceFragments.add` (no máximo 1 por corte).
    Apaga blocos da `SpatialShapes.line` saindo do olho, `cut_range`, limite `cut_erase_limit`. Manda `FX_CUT` (olho → fim).
  - **Shift:** monta `passable[]` dos `step_range` blocos à frente (ar ou apagável, os dois blocos de altura; chão
    não é lava; dentro dos limites do mundo); `d = stepDistance(passable, step_range)`; se `d == 0` → mensagem
    `spatial_no_room`, **sem cobrar**. Senão cobra, apaga os blocos do caminho, fere quem está no caminho (mesmo dano
    do toque), teleporta para `d` blocos à frente e manda `FX_STEP` (origem → destino).
  - **Alt:** cobra, `n = sequenceCuts(SpaceFragments.spend(p, maxExtra), base, maxExtra)`; agenda `n` cortes a cada
    `sequence_interval` ticks, cada um um toque mais um passo de `sequence_step` blocos (se houver espaço). Sequência
    some com `forget` e se o jogador morrer ou trocar de dimensão.
  - Recargas por variação (chaves 0, 10, 20 no `COOLDOWNS`), todas mostradas no slot 0.

- [ ] **Step 1:** Implementar.
- [ ] **Step 2: Run** `./gradlew build` — Expected: BUILD SUCCESSFUL.
- [ ] **Step 3: Commit** `Magia Espacial: Corte Espacial (corte, corte e passo, sequência)`.

---

### Task 7: Visual do corte (geometria) — com prévia antes

**Files:**
- Create: `tools/previews/spatial_cut_preview.py` (desenha em PNG o corte visto de lado e de frente: fenda com borda de
  vidro ciano e branco, miolo roxo-negro e cacos de vidro saindo; e os fragmentos orbitando).
- Modify: `client/ClientSpatialFx.java` (efeitos ativos de `SpatialFx`), `client/ClientPayloads.java`, `client/WorldEffects.java`.

**Interfaces:**
- Consumes: `Payloads.SpatialFx` (`FX_CUT`, `FX_STEP`, `FX_SEAM`).
- Visual:
  - `FX_CUT` (8 ticks): uma placa fina ao longo de a→b que abre (largura 0 → 0,5 → 0) com borda ciano/branca
    emissiva e miolo roxo-negro; 6 a 10 cacos (cubinhos de vidro) se soltam e somem.
  - `FX_STEP` (10 ticks): uma fenda vertical na origem e outra no destino, ligadas por uma linha fina.
  - `FX_SEAM` (6 ticks): um quadrado de vidro ciano piscando na face do bloco que voltou.

- [ ] **Step 1:** Rodar o script de prévia e **mandar a imagem para o autor**; ajustar até ele aprovar.
- [ ] **Step 2:** Implementar o desenho no cliente igual à prévia aprovada.
- [ ] **Step 3: Run** `./gradlew build` — Expected: BUILD SUCCESSFUL.
- [ ] **Step 4: Commit** `Magia Espacial: visual do corte, do passo e dos blocos voltando`.

---

### Task 8: Conferência final, documentação e PR

**Files:**
- Modify: `README.md` (seção **Grimório do Espaço (em construção)**, altar com o Espaço, config `[spatial]`),
  `CHANGELOG.md` (nova versão do PR), `gradle.properties` (`mod_version` do próximo PR).

- [ ] **Step 1: Run** `./gradlew build` — Expected: BUILD SUCCESSFUL, todos os testes passando.
- [ ] **Step 2: Servidor (RCON)**, com `enable-rcon=true` e `rcon.password=teste123` em `run/server.properties` (voltar depois):
  - chega em `Done (` sem erro do mod;
  - `/locate structure chrono_bubble:grimoire_tower` funciona e a tag `erase_protected` carrega (sem erro de tag no log);
  - parar o servidor (`stop`) sem exceção do `restoreAll`.
- [ ] **Step 3:** Atualizar README e CHANGELOG; commit; push na branch `claude/spatial-stage1`.
- [ ] **Step 4:** Abrir o PR (`gh api repos/.../pulls`, base `main`) com a lista do que testar no jogo:
  os 3 modos do corte, blocos voltando em 30 s, buraco tapado antes da volta, proteção nas estruturas, HUD dos
  fragmentos, menu, ícones e o grimório no altar.
