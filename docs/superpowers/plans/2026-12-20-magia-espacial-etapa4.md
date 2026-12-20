# Magia Espacial, etapa 4 — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** O slot 5 da Magia Espacial jogável: **Terço do Céu**. O toque invoca a entidade gigante de vidro e luz,
o Shift é o **Apagar o Mundo** e o Alt é o **Chamar** (move a entidade).

**Architecture:**
- A entidade não é uma `Entity` do Minecraft: é um registro simulado no servidor (`HeavenThird.Third`), como os
  orbes da etapa 2.
- Ela vai aos clientes por um payload próprio, reenviado de tempos em tempos para quem chega perto.
- O cliente desenha tudo por geometria em `ClientHeavenThird`.
- As contas puras ficam em `ThirdRules`, `ThirdTimeline` e `SpatialShapes.sphere` (JUnit).
- Os blocos do Apagar o Mundo passam pelo `SpatialErase.erase` (que já volta os blocos e respeita a proteção).

**Tech Stack:** Java 25, NeoForge 26.3.0.118 (Minecraft 26.3), JUnit 5, Python 3 + Pillow (prévia).

**Spec:** `docs/superpowers/specs/2026-12-19-magia-espacial-design.md` (seção "5 — Terço do Céu", "Recurso:
Fragmentos de Espaço", "Blocos apagados").

## Global Constraints

- Tudo das etapas 1 a 3 continua valendo:
  - seção `[spatial]` da config;
  - nomes "parecidos, não iguais", textos em pt-BR e en-US;
  - efeitos por geometria, poucas partículas;
  - **prévia em imagem ao autor antes do visual entrar no jogo**.
- A entidade fica **parada numa área (~12 blocos)** e **continua existindo mesmo se o mago morrer** (tempo fixo,
  ~30 s). **Uma por mago.**
- Dentro dela, **expulsa a magia inimiga e apaga projéteis**. "Inimigo" segue a regra da etapa 3:
  `DominionRules.spares` e `SpatialDominion.spares`.
- O **Apagar o Mundo** só funciona com a entidade de pé e gasta os Fragmentos de Espaço (mais fragmentos, mais
  forte). A entidade some depois.
- Blocos apagados **voltam sozinhos**, nunca soltam item e nunca apagam o que o `SpatialErase.canErase` recusa.
- Recarga longa.
- Versão: PR #53 → `mod_version=2.5.3`. Payload `VERSION` 23 → 24.

## Números (config `[spatial]`, valores padrão)

| Chave | Padrão | O quê |
|---|---|---|
| `third_mana` | 80 | invocar |
| `third_range` | 16 | alcance da mira para invocar ou chamar |
| `third_radius` | 12 | raio da área |
| `third_ticks` | 600 | duração (30 s) |
| `third_cooldown` | 1200 | recarga do toque (60 s), conta a partir da invocação |
| `third_sweep_interval` | 10 | ticks entre as varreduras de magia inimiga |
| `call_mana` | 15 | Alt |
| `call_cooldown` | 60 | recarga do Alt |
| `delete_mana` | 50 | Apagar o Mundo |
| `delete_base_damage` | 20 | dano com 1 fragmento |
| `delete_damage_per_fragment` | 4 | dano a mais por fragmento além do primeiro |
| `delete_base_radius` | 3.0 | raio da esfera de blocos com 1 fragmento |
| `delete_radius_per_fragment` | 0.5 | raio a mais por fragmento além do primeiro |
| `delete_max_radius` | 7.5 | teto do raio |
| `delete_erase_limit` | 1200 | teto de blocos apagados |
| `delete_windup` | 24 | ticks do orbe voando até a entidade |
| `delete_cooldown` | 600 | recarga do Shift |

## Review Focus

1. **Mago morre ou sai com a entidade de pé:** ela continua até acabar o tempo, sem erro e sem varrer em nome de um
   jogador nulo. Com o dono fora do servidor, ela só apaga projéteis que não são de jogadores. Teste puro em
   `ThirdRules.alive(now, until)`.
2. **Invocar de novo com uma de pé:** a antiga some antes (uma por mago). Nada é cobrado em dobro se a recarga ainda
   corre.
3. **Apagar o Mundo sem fragmentos ou sem entidade:** mensagem e nada é gasto (nem mana, nem recarga). Teste puro em
   `ThirdRules.canDelete(hasThird, fragments)`.
4. **Esfera grande perto do chão do mago:** a coluna do próprio mago nunca é apagada (`SpatialShapes.outsideColumn`,
   como no poliedro), e o total respeita `delete_erase_limit`. Teste em `SpatialShapes.sphere`.
5. **Quem entra no mundo ou chega perto depois da invocação** vê a entidade (reenvio periódico), e ela some no cliente
   quando o tempo acaba, mesmo se o pacote de fim se perder.

---

### Task 1: Contas puras

**Files:**
- Create: `src/main/java/com/gabriel/chronobubble/ThirdRules.java`, `ThirdTimeline.java`
- Modify: `src/main/java/com/gabriel/chronobubble/SpatialShapes.java`
- Test: `src/test/java/com/gabriel/chronobubble/ThirdRulesTest.java`, `ThirdTimelineTest.java`, `SpatialShapesTest.java`

**Interfaces (produz):**
- `ThirdRules.alive(long now, long until) -> boolean` (`now < until`).
- `ThirdRules.canDelete(boolean hasThird, int fragments) -> boolean`.
- `ThirdRules.deleteDamage(double base, double perFragment, int fragments) -> double`:
  `base + perFragment * (fragments - 1)`; 0 com 0 fragmentos.
- `ThirdRules.deleteRadius(double base, double perFragment, double max, int fragments) -> double`:
  `min(max, base + perFragment * (fragments - 1))`.
- `SpatialShapes.sphere(int cx, int cy, int cz, double r) -> int[][]`: blocos com centro a até `r` do centro do bloco
  `(cx, cy, cz)`.
- `ThirdTimeline.assemble(float age) -> float`: 0 a 1 nos primeiros 20 ticks (cubos se montando).
- `ThirdTimeline.orb(float age, int windup) -> float`: posição 0 a 1 do orbe entre a varinha e a entidade.
- `ThirdTimeline.fade(float left) -> float`: 1, caindo a 0 nos últimos 20 ticks.

- [ ] **Step 1: Write the failing tests**
  - `ThirdRulesTest`:
    - `alive(99, 100)` true, `alive(100, 100)` false.
    - `canDelete(true, 1)` true; `canDelete(true, 0)` false; `canDelete(false, 9)` false.
    - `deleteDamage(20, 4, 1) == 20`, `deleteDamage(20, 4, 9) == 52`, `deleteDamage(20, 4, 0) == 0`.
    - `deleteRadius(3, 0.5, 7.5, 1) == 3`, `deleteRadius(3, 0.5, 7.5, 9) == 7.0`, `deleteRadius(3, 2, 7.5, 9) == 7.5`.
  - `SpatialShapesTest`:
    - `sphere(0,0,0,0.5).length == 1`;
    - `sphere(0,0,0,1)` has 7 cells (the center and 6 faces);
    - every cell of `sphere(0,0,0,3)` is within 3;
    - the shape is symmetric: (x,y,z) present ⇔ (−x,y,z) present.
  - `ThirdTimelineTest`:
    - `assemble(0) == 0`, `assemble(20) == 1`, monotonic;
    - `orb(0, 24) == 0`, `orb(24, 24) == 1`, `orb(30, 24) == 1`;
    - `fade(100) == 1`, `fade(0) == 0`, `fade(10) == 0.5`.

- [ ] **Step 2: Run them to see them fail**
  Run: `./gradlew test --console=plain`
  Expected: FAIL (compile errors: the classes and methods don't exist).

- [ ] **Step 3: Implement the five signatures above**

- [ ] **Step 4: Run the tests**
  Run: `./gradlew test --console=plain`
  Expected: BUILD SUCCESSFUL, all tests pass.

- [ ] **Step 5: Commit**
  `Magia Espacial: contas puras do Terço do Céu`

### Task 2: A entidade no servidor (toque) e o Chamar (Alt)

**Files:**
- Create: `src/main/java/com/gabriel/chronobubble/HeavenThird.java`
- Modify: `SpatialMagic.java` (`THIRD` → `HeavenThird.cast`, tick), `SpatialSchool.java`, `SpatialConfig.java`,
  `Payloads.java`, lang pt_br/en_us.

**Interfaces:**
- Consome: `SpatialAim.point(ServerPlayer, double)`, `SpatialMagic.pay(...)`, `SpatialDominion.spares(ServerPlayer, UUID)`,
  `ChronoZone/StarGarden/LightMagic/LightningArts.negate(level, c, r, Predicate<UUID>)`, `ThirdRules.alive`.
- Produz:
  - `HeavenThird.cast(ServerPlayer p, int mode)` (0 toque, 1 Shift, 2 Alt).
  - `HeavenThird.of(UUID owner) -> Third` (null se não tem).
  - `record Third(UUID owner, int ownerEntity, ResourceKey<Level> dim, Vec3 center, long born, long until)`, mutável
    só pelo `withCenter`.
  - `HeavenThird.remove(MinecraftServer, UUID owner, int endKind)`.
  - Payload `SpatialThird(int kind, int ownerEntity, Vec3 center, float radius, int ticksLeft)` com
    `SUMMON=0, MOVE=1, STATE=2, END=3, DELETE=4`. O `DELETE` usa `ticksLeft` como o windup.

**Comportamento:**
- **Toque:**
  - Paga `third_mana` e `third_cooldown`.
  - Centro em `SpatialAim.point(p, third_range)`.
  - A antiga do mesmo dono some antes (`END`).
- **Alt:**
  - Com a entidade de pé, na mesma dimensão, move o centro para a mira.
  - Paga `call_mana` e `call_cooldown`. Sem entidade: mensagem e nada gasto.
- **Tick:**
  - Remove o que acabou (`END`).
  - A cada `third_sweep_interval` ticks:
    - roda os quatro `negate` no raio, poupando o que o dono poupa (dono fora do servidor: poupa todo jogador);
    - desfaz projéteis dentro do raio, como na barreira (flecha cai, o resto some).
  - A cada 40 ticks, manda `STATE` aos jogadores a até 128 blocos.
- **Ciclo de vida:**
  - **Não** some no `forget` (morte ou saída do dono). Some no `clear()` (servidor fechando).
  - Some se a dimensão do centro não estiver carregada.

- [ ] **Step 1:** Build. Run `./gradlew build --console=plain` and expect BUILD SUCCESSFUL.
- [ ] **Step 2:** Boot the server (`boot.sh`) and expect `Done (` with no mod errors. Check that the new `third_*` and
  `call_*` keys appear in the toml.
- [ ] **Step 3:** Commit: `Magia Espacial: Terço do Céu (entidade e Chamar)`.

### Task 3: Apagar o Mundo (Shift)

**Files:** Modify `HeavenThird.java`, `SpatialConfig.java`, lang.

**Interfaces:**
- Consome: `ThirdRules.canDelete/deleteDamage/deleteRadius`, `SpatialShapes.sphere`, `SpatialShapes.outsideColumn`,
  `SpatialErase.erase(p, level, List<BlockPos>, int limit)`, `SpaceFragments.count/spend`, `SpatialCut.hurt(p, e, float)`.

**Comportamento:**
- **Ao lançar:**
  - Se `!canDelete(of(p) != null, SpaceFragments.count(p))`, mostra a mensagem (`spatial_no_third` ou
    `spatial_no_fragments`) e não gasta nada.
  - Senão, paga `delete_mana` e `delete_cooldown`, gasta **todos** os fragmentos e guarda o pedido.
  - Manda `DELETE` com `delete_windup`.
- **Depois do windup:**
  - Dano `deleteDamage` em todo vivo não aliado no `third_radius`. Chefes levam dano.
  - Esfera `deleteRadius` em volta do centro, menos a coluna do dono, até `delete_erase_limit`.
  - Depois disso a entidade some (`END`).
- **Se o dono morrer ou sair durante o windup:** cancela, e a entidade continua.

- [ ] **Step 1:** Build and boot as in Task 2.
- [ ] **Step 2:** Commit: `Magia Espacial: Apagar o Mundo`.

### Task 4: Visual (com prévia antes)

**Files:**
- Create: `tools/previews/spatial_third_preview.py` and `client/ClientHeavenThird.java`.
- Modify: `client/ClientPayloads.java`, `ClientSpatialFx.submit` (chamar `ClientHeavenThird.collect`),
  `ChronoBubbleClient` (clear).

**A entidade:**
- Uma coluna de luz no centro.
- Três **anéis** de placas de vidro girando em eixos diferentes, raios de 3 a 5.
- Por cima, uma "coroa" de cubos de vidro que **se montam** (`ThirdTimeline.assemble`) da área para o alto.
- Um núcleo roxo e negro.
- O contorno da área no chão: um anel fino no `third_radius`.
- Some com `ThirdTimeline.fade`.

**Apagar o Mundo:**
1. Um orbe da varinha do dono voa até o núcleo (`ThirdTimeline.orb`).
2. Clarão branco.
3. A esfera roxa cresce até o raio e implode.
4. Os anéis se partem em cacos.

- [ ] **Step 1:** Generate the preview (six frames: assembling, standing, from above, orb flying, flash and sphere,
  shatter). Send it to the author.
- [ ] **Step 2:** Implement it in the client.
- [ ] **Step 3:** Build. Commit: `Magia Espacial: visual do Terço do Céu com prévia`.

### Task 5: Menu, documentação e PR

**Files:** `client/SpellsScreen.spatialEntries` (o slot `THIRD`), lang (`heaven_third.normal_n/shift_n/alt_n`),
README, CHANGELOG `2.5.3`, `gradle.properties`.

- [ ] **Step 1:** Build, run the tests, and boot the server.
- [ ] **Step 2:** Commit, run the final review, and open the PR.
