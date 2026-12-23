# Mana Method, etapa 2 (2.6.5)

**Goal:** o círculo amplia também Corte, Orbes, Domínio e Terço do Céu.
**Spec:** `docs/superpowers/specs/2026-12-23-mana-method-design.md` (tabela "O que cada magia ganha").
**Architecture:** as contas entram em `ManaMethodRules`, somadas ao valor da config. `SpatialMagic.payAmplified` cobra a
magia já com a parte da natureza e gasta o círculo só se ela saiu. O que dura (corte em tensão, barreira, entidade)
guarda o estágio com que nasceu.

## Global Constraints
- Sem círculo, nada muda. Protocolo 32 (o `DELETE` do Terço passa a levar o raio do apagão). Versão 2.6.5.
- Desligar a barreira e Chamar não gastam o círculo. O Apagar o Mundo mantém `delete_erase_limit`.
- Config em 0 que desliga algo (blocos do corte, golpe segurado) continua desligando.

## Review Focus
1. Corte lançado com o círculo e outro logo depois: só o primeiro sai ampliado, mesmo com o círculo já gasto no estalo.
2. Barreira ampliada: quem chega depois, a Antimagia e a troca de dimensão usam o raio dela, não o da config.
3. Entidade ampliada chamada para outro lugar continua com a área e o ritmo dela.
4. Magia que não saiu (sem alvo, sem ponto, sem espaço, sem mana, em recarga, sem Fragmentos) mantém o círculo.
5. Portal ampliado sem lugar na chegada devolve só a mana paga.

## Tarefas
- [x] 1. Contas em `ManaMethodRules`, com teste antes.
- [x] 2. `payAmplified`, Corte e Orbes.
- [x] 3. Domínio (barreira, Dissipar, Levar).
- [x] 4. Terço do Céu e o raio do apagão no cliente.
- [x] 5. Cenário no servidor, fotos no jogo, menu, README, CHANGELOG, revisão e PR.
