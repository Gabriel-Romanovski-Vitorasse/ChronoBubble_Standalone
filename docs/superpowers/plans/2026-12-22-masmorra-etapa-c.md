# Masmorra Arcana, etapa C: plano do Cavaleiro do Vazio

**Spec:** `docs/superpowers/specs/2026-12-22-masmorra-etapa-c-design.md`. Branch `claude/dungeon-stage-c`, PR para a `main`, versão 2.5.6.

## Peças

- `dungeon/BossRules` (contas puras) e `dungeon/KnightAttack` (tempos dos golpes), com `BossRulesTest`.
- `dungeon/VoidKnight`: entidade (`noSave`), estados dormindo/acordando/lutando/trocando de fase, golpes, imunidades.
- `dungeon/KnightArena`: uma por masmorra em memória; acha a peça `boss_room`, põe o Cavaleiro no trono, fecha e abre a
  passagem, conta participantes, prêmio e volta ao trono. `KnightData` (SavedData) guarda as masmorras já vencidas.
- `MagicCut`: o Corte da Magia (efeito `magic_cut` + `Negation.area`), conferido em `Payloads.onCast`.
- `client/VoidKnightRenderer` + `VoidKnightModel` (JSON e texturas de `make_void_knight.py --export`), `client/ClientKnightFx` (avisos).
- `dungeon/VoidKnightSword`, tabela de loot, tags `c:bosses`, `demonic`, `demonic_boss`, textos, config `[boss]`.

## Tarefas

1. `BossRules` e `KnightAttack`: teste vermelho, código, teste verde.
2. Entidade, golpes, imunidades e Corte da Magia.
3. Arena, passagem, prêmio e dados salvos; ligação no `DungeonGuard`.
4. Exportar modelo e texturas; desenho, animação e avisos no cliente.
5. Item, loot, tags, textos, config, README, CHANGELOG, versão.
6. Conferir no servidor com jogador simulado; revisão final; correções; PR.

## Review Focus

1. A arena nunca prende alguém para sempre (reinício, chunk descarregado, Pacífico, morte, saída, `/kill` do chefe).
2. Nunca dois Cavaleiros na mesma arena, nem prêmio dobrado, nem volta depois de vencido.
3. Nenhum dano pula fase; ele é invulnerável fora da luta, mas `/kill` funciona.
4. Magias do mod que transformam, prendem, teleportam ou matam direto não furam as regras.
5. O Corte da Magia sempre acaba e não afeta a Antimagia.
6. Cliente: pacotes e modelo seguros no servidor dedicado; nada de estado velho ao trocar de mundo.
