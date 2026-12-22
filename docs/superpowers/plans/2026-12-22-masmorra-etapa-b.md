# Masmorra Arcana, etapa B — Implementation Plan

**Goal:** selos, guardiões, Chave Arcana e cofre. **Spec:** `docs/superpowers/specs/2026-12-22-masmorra-etapa-b-design.md`.

**Architecture:** tudo em `dungeon/`. Regras puras em `DungeonRules` (JUnit). `DungeonContent` registra blocos, itens e o
block entity. `DungeonGuard` protege as salas. O gerador `tools/structures/make_dungeon.py` já tem a planta nova.

## Review Focus
1. Nunca dois guardiões da mesma runa, nem runa travada (guardião sumido, chunk descarregado, Pacífico, morte em outra dimensão).
2. A pedra sempre cai uma vez só, e em lugar alcançável, mesmo com o Espectro dentro da parede.
3. Ninguém entra no cofre nem na arena fechados (passos e teleportes das magias, pérola, chorus), e ninguém fica preso dentro.
4. A chave só abre a porta da sua masmorra. Estruturas postas com `/place` (sem registro no mundo) continuam funcionando.
5. As seis salas garantidas aparecem em toda masmorra gerada.

### Task 1: `DungeonRules` com testes (estante da chave, três selos, sumiço do guardião)
### Task 2: blocos, itens, config, textos, modelos, tabela do cofre
### Task 3: Runa do Guardião (block entity, barra de vida, queda da pedra)
### Task 4: `DungeonGuard` (quebrar, colocar, explodir, entrar)
### Task 5: peças `.nbt` novas e geração conferida no servidor com várias seeds
### Task 6: README, CHANGELOG 2.5.5, revisão final e PR
