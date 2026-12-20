# Magia Espacial, etapa 2 — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Os slots 2 e 3 da Magia Espacial jogáveis: **Orbes do Arcanjo** (revoada, guarda e foco) e **Sacrifício do
Cubo** (toque: **poliedro 3×3×15** na direção do olhar, inspirado no Spaces Sacrifice do Wahlberg; Alt: cubo grande;
Shift: prisão), com o mesmo cuidado visual do Corte (tensão → estalo → fases), e o armazenamento dos blocos apagados
compacto (o poliedro apaga até 135 blocos de uma vez).

**Decisões do autor nesta etapa:** o toque do slot 3 é um poliedro 3×3×15 que sai da frente do mago na direção do
olhar (também inclinado) e **apaga todos os 135 blocos**; guardar e devolver blocos deve ser eficiente, sem
redundância.

**Architecture:** Duas classes de servidor novas, `ArchangelOrbs` e `SpaceCube`, chamadas por `SpatialMagic.onCast`
e `SpatialMagic.tick`, no padrão do `SpatialCut` (estado em mapas na memória, `forget`/`clear` pela `SpatialSchool`).
Os orbes são simulados no servidor (não são entidades) e mandados ao cliente por um payload de posições a cada tick;
cubo e prisão usam o `SpatialFx` com tipos novos. As contas puras ficam em `OrbRules`, `CubeTimeline`, `PrisonRules`
e `SpatialShapes.cube`/`prism` (JUnit). Os blocos apagados passam a ser guardados em `common/PackedBlocks` (posições
num `long[]` e estados numa paleta), e a volta manda um pacote por lote em vez de um por bloco. No cliente, `ClientSpatialOrbs` (orbes) e funções novas no `ClientSpatialFx`.

**Tech Stack:** Java 25, NeoForge 26.3.0.118 (Minecraft 26.3), JUnit 5, Python 3 + Pillow (prévias).

**Spec:** `docs/superpowers/specs/2026-12-19-magia-espacial-design.md` (seções "2 — Orbes do Arcanjo" e
"3 — Sacrifício do Cubo"). Partida: `main` com os PRs #49 e #50 (Corte com tensão, `CutTimeline`).

## Global Constraints

- Tudo da etapa 1 continua valendo: seção `[spatial]`, nomes existentes não mudam, pt-BR e en-US, geometria em vez
  de partículas, blocos apagados sempre voltam sem duplicar, proteções do `SpatialErase.canErase`.
- Os orbes **não** apagam blocos; o cubo apaga (via `SpatialErase.erase`, que já respeita as proteções).
- Dano dos dois usa `SpatialCut.hurt`-style: tipo `chrono_bubble:spatial_cut` e `SpatialRules.blendArmor` com `cut_pierce`.
- Dano só em quem `Combat.canHurt(caster, alvo)` aceita; o próprio mago nunca.
- Um fragmento por lançamento que acerte alguém (não um por orbe).
- Antes de cada visual entrar no jogo, uma prévia em imagem vai ao autor (`tools/previews/`).
- Versão: este é o PR #51 → `mod_version=2.5.1`. Payload `VERSION` 21 → 22 (payload novo).
- Commits terminam com as linhas de atribuição da sessão; nenhum identificador de modelo.

## Review Focus

1. **12 orbes no mesmo tick no mesmo alvo:** cada mordida tem que contar (zerar `invulnerableTime` antes de cada
   mordida), mas o foco (Alt) não pode passar de `orbs_count × orbs_damage` por lançamento. Conferir no código.
2. **Prisão contra fuga:** pérola do Ender, chorus, Enderman teleportando, `/tp` de outro mod: o preso volta para
   dentro no tick seguinte (`PrisonRules.clamp`); se o preso morre ou some, a cela acaba; chefes (tag `c:bosses`)
   não podem ser presos. Teste puro de `clamp` na Task 5.
3. **Orbes e paredes:** um orbe não atravessa bloco sólido (some com o estalo ao bater) e não persegue alvo sem
   linha de visão; mago que sai, morre ou muda de dimensão leva a revoada junto. Teste de `steer` na Task 1.
4. **Cubo em cima do próprio mago ou de aliados:** o mago dentro do cubo não leva dano; animais domados e
   aliados passam pelo `Combat.canHurt`. Conferir no código.
5. **Poliedro de 135 blocos:** inclinado ou na diagonal, nenhum bloco repetido, nenhum buraco no meio da faixa;
   o mago nunca fica dentro (começa 1 bloco à frente do olho); tudo volta, também com o servidor fechando.
   Testes de `prism` na Task 1 e de `PackedBlocks` na Task 1.
6. **Cubo grande sem fragmentos:** não cobra mana nem recarga; mostra a mensagem. Teste puro em `OrbRules`/regra
   de custo na Task 1 (`SpatialRules.canAffordFragments`).

---

### Task 1: Contas puras da etapa 2

**Files:**
- Create: `src/main/java/com/gabriel/chronobubble/OrbRules.java`, `CubeTimeline.java`, `PrisonRules.java`, `common/PackedBlocks.java`
- Modify: `src/main/java/com/gabriel/chronobubble/SpatialShapes.java`, `SpatialRules.java`
- Test: `src/test/java/com/gabriel/chronobubble/OrbRulesTest.java`, `CubeTimelineTest.java`, `common/PackedBlocksTest.java`, `PrisonRulesTest.java`, `SpatialShapesTest.java`, `SpatialRulesTest.java`

**Interfaces (Produces; nenhuma classe importa Minecraft):**
- `SpatialShapes.cube(int cx, int cy, int cz, int size) -> int[][]`: os blocos de um cubo de lado `size` (ímpar; par
  vira o ímpar de baixo, mínimo 1) centrado em (cx,cy,cz), em ordem y, z, x.
- `SpatialShapes.prism(double ox, double oy, double oz, double dx, double dy, double dz, double width, double height,
  double length) -> int[][]`: os blocos cujo centro fica dentro da caixa orientada que começa em `o`, vai `length` na
  direção `d` (intervalo [0, length)) e tem seção `width × height` centrada na linha (lado = `d × (0,1,0)`; com `d`
  vertical, lado = (1,0,0); "cima" = lado × d); sem repetir, ordenados do mais perto de `o` ao mais longe.
- `common/PackedBlocks<S>`: `add(int x, int y, int z, S state)`, `size() -> int`, `x(int i)`, `y(int i)`, `z(int i)`,
  `pos(int i) -> long`, `state(int i) -> S`. Posição num `long` (mesmo layout do `BlockPos.asLong`: x 26 bits, z 26,
  y 12, com sinal); estados numa paleta (`List<S>` de distintos, comparados por `==`) e índice em `byte[]` enquanto
  a paleta tem até 256, `short[]` depois. Arrays crescem dobrando.
- `common/PackedBlocks.pack(int x, int y, int z) -> long`, `unpackX/Y/Z(long) -> int`.
- `OrbRules.assign(int orbs, int targets) -> int[]`: alvo de cada orbe, rodízio (0,1,2,0,1,...); `targets == 0` → todos -1.
- `OrbRules.steer(double[] vel, double[] toTarget, double maxTurnRadians) -> double[]`: gira `vel` em direção a
  `toTarget` no máximo `maxTurnRadians`, mantendo o tamanho de `vel`. Vetores de 3.
- `CubeTimeline` (como `CutTimeline`, em ticks desde o estalo): `SNAP=2, HOLD_END=10, COLLAPSE_END=18, TOTAL=26`;
  `edges(float k)` = quanto das arestas já foi traçado na tensão (0..1, chega a 1 em k=0.8);
  `flash(t)` (1→0 em 2×SNAP); `collapse(t)` (0 até HOLD_END, 1 em COLLAPSE_END: o cubo encolhe para o centro);
  `shards(t)` (1→0 de SNAP a TOTAL).
- `PrisonRules.clamp(double[] pos, double[] min, double[] max, double halfWidth, double height) -> double[]`: a posição
  (pés) mais perto de `pos` em que a caixa do corpo fica toda dentro de [min,max]; se a cela for menor que o corpo,
  o centro da cela no chão dela.
- `SpatialRules.canAffordFragments(int have, int cost) -> boolean` = `cost <= 0 || have >= cost`.

- [ ] **Step 1: Testes que falham**

```java
// SpatialShapesTest
@Test void cubeHasSizeCubedBlocksAroundTheCenter() {
    assertEquals(27, SpatialShapes.cube(0, 64, 0, 3).length);
    assertEquals(125, SpatialShapes.cube(0, 64, 0, 5).length);
    assertEquals(27, SpatialShapes.cube(0, 64, 0, 4).length);   // par vira 3
    assertArrayEquals(new int[] { -1, 63, -1 }, SpatialShapes.cube(0, 64, 0, 3)[0]);
    assertArrayEquals(new int[] { 1, 65, 1 }, SpatialShapes.cube(0, 64, 0, 3)[26]);
    assertEquals(1, SpatialShapes.cube(5, 5, 5, 0).length);
}
@Test void prismAlongXHas135BlocksInFrontOfTheOrigin() {
    int[][] b = SpatialShapes.prism(0.5, 64.5, 0.5, 1, 0, 0, 3, 3, 15);
    assertEquals(135, b.length);
    assertEquals(0, b[0][0]);                                         // o mais perto vem primeiro
    for (int[] c : b) { assertTrue(c[0] >= 0 && c[0] <= 14); assertTrue(c[1] >= 63 && c[1] <= 65); assertTrue(c[2] >= -1 && c[2] <= 1); }
}
@Test void diagonalPrismHasNoDuplicatesAndIsSortedByDistance() {
    int[][] b = SpatialShapes.prism(0.5, 64.5, 0.5, 1, 0.4, 1, 3, 3, 15);
    assertEquals(b.length, java.util.Arrays.stream(b).map(java.util.Arrays::toString).distinct().count());
    assertTrue(b.length > 110 && b.length < 160);
    double len = Math.sqrt(1 + 0.16 + 1), prev = -1;
    for (int[] c : b) {
        double along = ((c[0] + 0.5 - 0.5) * 1 + (c[1] + 0.5 - 64.5) * 0.4 + (c[2] + 0.5 - 0.5) * 1) / len;
        assertTrue(along >= prev - 1e-9); prev = along;
    }
}
// common/PackedBlocksTest
@Test void packRoundTripsNegativeAndHighCoordinates() {
    long p = PackedBlocks.pack(-30_000_000, -64, 29_999_999);
    assertEquals(-30_000_000, PackedBlocks.unpackX(p)); assertEquals(-64, PackedBlocks.unpackY(p)); assertEquals(29_999_999, PackedBlocks.unpackZ(p));
    assertEquals(PackedBlocks.pack(1, 2, 3), PackedBlocks.pack(1, 2, 3));
}
@Test void statesShareOnePaletteEntry() {
    PackedBlocks<String> b = new PackedBlocks<>();
    String stone = "stone", dirt = "dirt";
    for (int i = 0; i < 135; i++) b.add(i, 64, 0, i % 3 == 0 ? dirt : stone);
    assertEquals(135, b.size());
    assertEquals(2, b.paletteSize());
    assertSame(dirt, b.state(0)); assertSame(stone, b.state(1)); assertEquals(134, b.x(134));
}
@Test void paletteGrowsPast256States() {
    PackedBlocks<Integer> b = new PackedBlocks<>();
    Integer[] states = new Integer[300];
    for (int i = 0; i < 300; i++) { states[i] = Integer.valueOf(i + 1000); b.add(i, 0, 0, states[i]); }
    assertSame(states[299], b.state(299)); assertEquals(300, b.paletteSize());
}
// OrbRulesTest
@Test void orbsAreSharedRoundRobin() {
    assertArrayEquals(new int[] { 0, 1, 2, 0, 1 }, OrbRules.assign(5, 3));
    assertArrayEquals(new int[] { -1, -1 }, OrbRules.assign(2, 0));
}
@Test void steeringTurnsAtMostTheLimitAndKeepsSpeed() {
    double[] v = OrbRules.steer(new double[] { 1, 0, 0 }, new double[] { 0, 0, 5 }, Math.toRadians(30));
    assertEquals(1.0, Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]), 1e-9);
    assertEquals(Math.cos(Math.toRadians(30)), v[0], 1e-9);
    assertArrayEquals(new double[] { 0, 0, 2 }, OrbRules.steer(new double[] { 2, 0, 0 }, new double[] { 0, 0, 1 }, Math.PI), 1e-9);
    assertArrayEquals(new double[] { 1, 0, 0 }, OrbRules.steer(new double[] { 1, 0, 0 }, new double[] { 0, 0, 0 }, 1.0), 1e-9);
}
// CubeTimelineTest: edges(0)=0, edges(0.8)=1; flash(0)=1, flash(4)=0; collapse(HOLD_END)=0, collapse(COLLAPSE_END)=1,
// collapse((HOLD_END+COLLAPSE_END)/2)=0.5; shards(SNAP)=1, shards(TOTAL)=0.
// PrisonRulesTest
@Test void prisonerIsPulledBackInside() {
    double[] min = { 0, 64, 0 }, max = { 3, 67, 3 };
    assertArrayEquals(new double[] { 2.7, 64, 1.5 }, PrisonRules.clamp(new double[] { 9, 64, 1.5 }, min, max, 0.3, 1.8), 1e-9);
    assertArrayEquals(new double[] { 1.5, 65.2, 1.5 }, PrisonRules.clamp(new double[] { 1.5, 70, 1.5 }, min, max, 0.3, 1.8), 1e-9);
    assertArrayEquals(new double[] { 1.5, 64, 1.5 }, PrisonRules.clamp(new double[] { 1.5, 64, 1.5 }, min, max, 0.3, 1.8), 1e-9);
    assertArrayEquals(new double[] { 1.5, 64, 1.5 }, PrisonRules.clamp(new double[] { 9, 64, 9 }, min, max, 2.0, 1.8), 1e-9);
}
// SpatialRulesTest
@Test void bigCubeNeedsFragments() {
    assertTrue(SpatialRules.canAffordFragments(3, 3));
    assertFalse(SpatialRules.canAffordFragments(2, 3));
    assertTrue(SpatialRules.canAffordFragments(0, 0));
}
```

- [ ] **Step 2: Rodar e ver falhar** — Run: `./gradlew test` · Expected: erro de compilação (classes/métodos não existem).
- [ ] **Step 3: Implementar** as assinaturas acima.
- [ ] **Step 4: Rodar** — Run: `./gradlew test` · Expected: `BUILD SUCCESSFUL`.
- [ ] **Step 5: Commit** — `Magia Espacial etapa 2: contas puras (poliedro, cubo, orbes, prisão, blocos compactos)`.

---

### Task 1b: `BlockRestore` compacto e volta em lote

**Files:**
- Modify: `src/main/java/com/gabriel/chronobubble/common/BlockRestore.java`, `SpatialErase.java`, `TimeArts.java`,
  `Payloads.java` (payload `SpatialSeams(List<Long> positions)`; `SpatialFx.SEAM` deixa de ser mandado),
  `client/ClientPayloads.java`, `client/ClientSpatialFx.java` (`seams(List<Long>, long now)` cria um fx SEAM por posição, só no cliente)

**Interfaces:**
- Consumes: `PackedBlocks<BlockState>` (Task 1).
- Produces: `BlockRestore.schedule(ResourceKey<Level> dim, PackedBlocks<BlockState> blocks, long startTick, int spreadTicks,
  OnRestore fx)`; `OnRestore` vira `void restored(ServerLevel level, List<BlockPos> restored)` (chamado **uma vez por
  tick e lote** com os que voltaram naquele tick); `Waiting` guarda `long pos` + `BlockState` (sem `BlockPos`). O tipo
  `Saved` sai (a Chrono Anastasis passa a montar um `PackedBlocks`, e o `takeDrop` recebe pos + estado).

Redundâncias cortadas: um objeto por bloco → dois arrays por lote; a dimensão e o callback ficam uma vez por lote;
um pacote por bloco que volta → um `SpatialSeams` por lote e tick (fecha o "minor #10" da etapa 1).

- [ ] **Step 1:** Trocar o `BlockRestore` para `PackedBlocks` (comportamento igual: espera em chunk descarregado ou com
  criatura dentro, `restoreAll` força tudo), adaptar `SpatialErase` e `TimeArts`.
- [ ] **Step 2: Verificar** — Run: `./gradlew build` · Expected: `BUILD SUCCESSFUL` (os testes de `RestorePacing` seguem verdes);
  `./gradlew runServer` + RCON `stop` sem exceção.
- [ ] **Step 3: Commit** — `BlockRestore compacto (PackedBlocks) e volta dos blocos em lote`.

---

### Task 2: Orbes do Arcanjo (servidor)

**Files:**
- Create: `src/main/java/com/gabriel/chronobubble/ArchangelOrbs.java`
- Modify: `SpatialConfig.java`, `SpatialMagic.java` (rota do slot `ORBS` e tick), `SpatialSchool.java` (`forget`/`clear`),
  `Payloads.java` (payload `SpatialOrbs`, `VERSION` 22, `SpatialFx.BITE = 5`), `client/ClientPayloads.java` (só registrar; o
  desenho é a Task 3), `client/SpellsScreen.java` (`spatialEntries` para `ORBS`), `lang/pt_br.json`, `lang/en_us.json`

**Interfaces:**
- Consumes: `OrbRules.assign`, `OrbRules.steer` (Task 1); `SpatialMagic.pay`; `SpaceFragments.add`; `SpatialCut.hurt`.
- Produces: `ArchangelOrbs.cast(ServerPlayer p, int mode)`, `tick(MinecraftServer)`, `forget(UUID)`, `clear()`;
  `Payloads.SpatialOrbs(int swarm, int owner, List<Float> xyz)` (lista vazia = a revoada acabou);
  `SpatialFx.BITE` (a = ponto da mordida, b = direção, ticks 8).

Config nova (`[spatial]`): `orbs_mana 25`, `orbs_count 12`, `orbs_damage 2.0`, `orbs_range 16`, `orbs_speed 0.7`,
`orbs_turn_degrees 18`, `orbs_life 60`, `orbs_cooldown 60`, `guard_mana 30`, `guard_ticks 100`, `guard_radius 4.0`,
`guard_cooldown 200`, `focus_mana 35`, `focus_range 24`, `focus_cooldown 100`.

Comportamento:
- **Toque (revoada):** `orbs_count` orbes saem em leque de trás dos ombros; alvos = criaturas no cone de 60° até
  `orbs_range`, com linha de visão, mais perto primeiro; `assign` divide. Sem alvo, voam reto e somem no fim da vida.
- **Shift (guarda):** os orbes giram em anel (raio 1.6) em volta do mago por `guard_ticks`; a cada 4 ticks, se houver
  inimigo a até `guard_radius` (monstro `Enemy`, mob com alvo no mago, ou jogador que feriu o mago por último),
  um orbe sai do anel em direção a ele.
- **Alt (foco):** alvo na mira até `focus_range` (raio de entidade); sem alvo, mensagem `spatial_no_target` e não cobra.
  Todos os orbes nele.
- Cada tick: orbe anda `vel`; com alvo vivo e visível, `steer` com `orbs_turn_degrees`; bloco sólido no caminho
  (`level.clip`) → some com fx BITE sem dano; encostou no alvo (caixa inflada 0.3) → zera `invulnerableTime`, aplica o
  dano (como `SpatialCut.hurt`, com `orbs_damage`), fx BITE, som de vidro, some.
- Sincronia: a cada tick, um `SpatialOrbs` por revoada para quem está a até 64 blocos; ao acabar, um com lista vazia.
- Mago que sai, morre, muda de dimensão ou troca de magia: a revoada some.

- [ ] **Step 1:** Config, payload, `VERSION` 22, lang (nomes "Revoada", "Guarda dos Orbes", "Foco"; textos do menu com
  os números) e a rota em `SpatialMagic.onCast` (`spell == ORBS → ArchangelOrbs.cast`).
- [ ] **Step 2:** `ArchangelOrbs` com os 3 modos e o tick acima.
- [ ] **Step 3: Verificar** — Run: `./gradlew build` · Expected: `BUILD SUCCESSFUL`; `./gradlew runServer` chega em
  `Done (` sem exceção do mod e a config tem as 15 chaves novas.
- [ ] **Step 4: Commit** — `Magia Espacial: Orbes do Arcanjo (revoada, guarda e foco)`.

---

### Task 3: Visual dos orbes (geometria) — com prévia antes

**Files:**
- Create: `tools/previews/spatial_orbs_preview.py`, `src/main/java/com/gabriel/chronobubble/client/ClientSpatialOrbs.java`
- Modify: `client/ClientPayloads.java`, `client/WorldEffects.java`, `client/ChronoBubbleClient.java` (limpar no logout),
  `client/ClientSpatialFx.java` (`biteFx`)

**Interfaces:**
- Consumes: `Payloads.SpatialOrbs`, `SpatialFx.BITE` (Task 2); `ClientSpatialFx.add/ribbon/cube/flush/argb`.
- Produces: `ClientSpatialOrbs.update(int swarm, int owner, List<Float> xyz, long now)`, `submit(PoseStack,
  SubmitNodeCollector, Vec3 cam, long now, float partial)`, `clear()`.

Visual:
- **Orbe:** esfera falsa de discos virados para a câmera, em camadas: aro branco, roxo (`PURPLE`), miolo `VOID`; um
  anel fino ciano girando em volta; rastro curto (ribbon da posição anterior, ciano esmaecendo). Posição interpolada
  entre os dois últimos pacotes.
- **Saída:** nos 4 primeiros ticks o orbe cresce de 0 ao tamanho (0,22 bloco de raio).
- **Mordida (BITE):** a esfera abre num disco de vazio maior (0,5) e fecha de estalo, com 4 cacos de vidro saindo.

- [ ] **Step 1:** Prévia `python3 tools/previews/spatial_orbs_preview.py SAIDA.png` (orbe, revoada, guarda, mordida) e mandar ao autor.
- [ ] **Step 2:** `ClientSpatialOrbs` e `biteFx`.
- [ ] **Step 3: Verificar** — Run: `./gradlew build` · Expected: `BUILD SUCCESSFUL`.
- [ ] **Step 4: Commit** — `Magia Espacial: visual dos Orbes do Arcanjo`.

---

### Task 4: Sacrifício do Cubo — poliedro (toque) e cubo grande (Alt) (servidor)

**Files:**
- Create: `src/main/java/com/gabriel/chronobubble/SpaceCube.java`
- Modify: `SpatialConfig.java`, `SpatialMagic.java`, `SpatialSchool.java`, `Payloads.java` (`SpatialFx.BOX_TENSION = 6`,
  `BOX = 7`; e `SpatialBox(int kind, int owner, Vec3 origin, Vec3 dir, float width, float height, float length, int ticks)`
  porque a caixa orientada não cabe no `SpatialFx`), `client/SpellsScreen.java`, `lang/pt_br.json`, `lang/en_us.json`

**Interfaces:**
- Consumes: `SpatialShapes.prism`, `SpatialShapes.cube`, `CubeTimeline`, `SpatialRules.canAffordFragments` (Task 1);
  `SpatialErase.erase`; `SpaceFragments.count/spend/add`; `SpatialMagic.pay`.
- Produces: `SpaceCube.cast(ServerPlayer p, int mode)`, `tick(MinecraftServer)`, `forget(UUID)`, `clear()`;
  `Payloads.SpatialBox` com `kind` `BOX_TENSION` (ticks = tensão) ou `BOX` (ticks = `CubeTimeline.TOTAL`). O cliente
  só recebe a caixa (origem, direção, medidas), nunca a lista de blocos.

Config nova: `prism_mana 30`, `prism_damage 12.0`, `prism_width 3`, `prism_height 3`, `prism_length 15`,
`prism_windup 8`, `prism_erase_limit 135`, `prism_cooldown 100`; `big_cube_size 5`, `big_cube_range 12`,
`big_cube_fragments 3`, `big_cube_windup 16`, `big_cube_damage 18.0`, `big_cube_erase_limit 125`, `big_cube_cooldown 240`.

Comportamento:
- **Toque (poliedro):** paga; origem = olho + direção × 1,0; direção = olhar (com inclinação), presa no lançamento.
  Tensão de `prism_windup` ticks (`SpatialBox BOX_TENSION`, som de ametista). No estalo: apaga os blocos de
  `SpatialShapes.prism(...)` (limite `prism_erase_limit`, do mais perto ao mais longe), dano `prism_damage`
  (blendArmor) em quem tem o centro da caixa dentro da caixa orientada inflada pela meia largura do corpo,
  fragmento se acertou, `SpatialBox BOX`, sons de vidro.
- **Alt (cubo grande):** precisa de `big_cube_fragments` (`canAffordFragments`); sem isso mensagem `spatial_no_fragments`
  e nada é cobrado. Centro = bloco/entidade na mira até `big_cube_range` (ou o fim do alcance); `SpatialShapes.cube`
  com `big_cube_size`; gasta os fragmentos no lançamento; manda a caixa como `SpatialBox` alinhada (dir = (1,0,0)).
- Um golpe pendente por mago; quem sai, morre, muda de dimensão ou de magia perde o golpe pendente (os fragmentos
  gastos não voltam).

- [ ] **Step 1:** Config, payload, fx, lang, menu e rota (`spell == CUBE → SpaceCube.cast`).
- [ ] **Step 2:** `SpaceCube` (toque e Alt) com a tensão e o estalo.
- [ ] **Step 3: Verificar** — Run: `./gradlew build` · Expected: `BUILD SUCCESSFUL`.
- [ ] **Step 4: Commit** — `Magia Espacial: Sacrifício do Cubo (poliedro e cubo grande)`.

---

### Task 5: Prisão de vidro (Shift do Cubo)

**Files:**
- Modify: `SpaceCube.java`, `SpatialConfig.java`, `Payloads.java` (`SpatialFx.PRISON = 8`, `PRISON_BREAK = 9`), lang, menu
- Test: `PrisonRulesTest` (da Task 1) é o teste da regra; aqui, só o uso.

**Interfaces:**
- Consumes: `PrisonRules.clamp` (Task 1).
- Produces: fx `PRISON` (owner = id do preso, a = mínimo da cela, b = máximo, ticks = duração) e `PRISON_BREAK`
  (a, b iguais, ticks 12).

Config nova: `prison_mana 35`, `prison_ticks 80`, `prison_range 12`, `prison_cooldown 300`.

Comportamento:
- Alvo na mira (até `prison_range`); sem alvo ou alvo chefe (`c:bosses`), mensagem e não cobra.
- Cela = caixa do alvo inflada 0,6 na horizontal e 0,4 em cima, alinhada ao chão do alvo.
- A cada tick: se o preso saiu da cela, `teleportTo(clamp(...))` e zera o movimento; projéteis (`Projectile`) cuja
  caixa encosta nas paredes da cela (dentro da cela inflada 0,5 e fora da cela encolhida 0,5) são descartados com fx
  BITE pequeno. Preso morto/sumido ou tempo acabado → `PRISON_BREAK` e fim.
- A cela não apaga nem coloca blocos.
- O mago morrer não solta o preso (o tempo segue).

- [ ] **Step 1:** Implementar a prisão em `SpaceCube`.
- [ ] **Step 2: Verificar** — Run: `./gradlew build` · Expected: `BUILD SUCCESSFUL`.
- [ ] **Step 3: Commit** — `Magia Espacial: prisão de vidro (Shift do Cubo)`.

---

### Task 6: Visual do cubo e da prisão (geometria) — com prévia antes

**Files:**
- Create: `tools/previews/spatial_cube_preview.py`
- Modify: `client/ClientSpatialFx.java` (`boxTensionFx`, `boxFx`, `prisonFx`, `prisonBreakFx`), `client/ClientPayloads.java` (`SpatialBox`)

Visual:
- **Tensão:** as 12 arestas da caixa (poliedro ou cubo) se traçam (`CubeTimeline.edges`) — no poliedro, da mão do
  mago até a ponta —, com quadradinhos girando nos cantos; ondulação na mão.
- **Estalo:** clarão nas arestas; as 6 faces viram vidro com rachaduras e uma grade de quadrados (Wahlberg); o miolo
  vira vazio roxo-negro; segura até `HOLD_END`, depois a caixa se fecha (`collapse`: o poliedro da ponta para a mão,
  o cubo para o centro) e estoura em cacos (`shards`).
- **Prisão:** cela de vidro com grade quadriculada nas faces e arestas brancas pulsando; nos últimos 20 ticks a
  grade treme; **quebra:** as faces se partem em placas que caem e somem.

- [ ] **Step 1:** Prévia `python3 tools/previews/spatial_cube_preview.py SAIDA.png` (poliedro: tensão, estalo, colapso; cubo grande; prisão e quebra) e mandar ao autor.
- [ ] **Step 2:** As quatro funções no `ClientSpatialFx`.
- [ ] **Step 3: Verificar** — Run: `./gradlew build` · Expected: `BUILD SUCCESSFUL`.
- [ ] **Step 4: Commit** — `Magia Espacial: visual do cubo e da prisão`.

---

### Task 7: Conferência final, documentação e PR

**Files:** `README.md` (slots 2 e 3 na seção da Magia Espacial e as chaves novas), `CHANGELOG.md` (`## 2.5.1 (não lançado)`),
`gradle.properties` (`mod_version=2.5.1`).

- [ ] **Step 1:** Documentação e versão.
- [ ] **Step 2: Verificar** — Run: `./gradlew build` e `./gradlew runServer` (RCON `stop`) · Expected: `BUILD SUCCESSFUL`;
  `Done (` sem exceção do mod; parada limpa.
- [ ] **Step 3:** Push de `claude/spatial-stage2` e PR para `main` com a lista do que testar no jogo.
