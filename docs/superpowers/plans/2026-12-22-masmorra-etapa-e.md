# Masmorra Arcana, etapa E: projeto

**Spec:** `docs/superpowers/specs/2026-12-22-masmorra-etapa-e-design.md`. Prévias: `tools/models/make_grimoire_demon.py`
(`--keys` mostra as poses) e `tools/previews/grimoire_demon_fight_preview.py`. Dois PRs para a `main`.

## O modelo

- Umas 1.200 peças de 8 cantos livres em 21 juntas: quadril, tronco, cabeça, braço/antebraço/mão de cada lado, arma, coxa/canela,
  asa e ponta da asa, e a cauda em três partes. A forma pequena é uma malha só.
- `--export` escreve `boss/grimoire_demon.json` (peças por junta, cor, o que brilha e as animações por quadros-chave).
- As peças não são caixas, então `ModelPart` não serve: `client/FreeModel` lê o JSON e desenha as faces por junta, com a luz do
  lugar e o vermelho aceso. As espadas são os modelos que o jogador já usa.

## O comportamento

Estados: `INTRO` → luta 1 → `CHANGE` (150 de vida) → luta 2 → `KNEEL` → `SEAL` ou recusa. Ele zomba: ri quando chega e quando
o jogador cai. Entre golpes anda de lado encarando o jogador, a uns 4 blocos.

| Golpe | Parte | Quando escolhe | Aviso | Acerta | Dano | Abertura |
|---|---|---|---|---|---|---|
| Garras | 1 | até 3 blocos | 0,7 s | cone de 3,5 blocos, 2 vezes | 5 + 5 | 0,4 s |
| Matadora | 1 | 3 a 9 blocos | 1,4 s | salta no jogador, círculo de 4 | 12 | **1,4 s** |
| Habitadora | 1 | até 6 blocos, a cada 12 s | anel azul por 2,7 s | se baterem nele: corte reto de 10 | 60% do guardado (6 a 14) | **2 s** se ninguém bater |
| Destruidora | 1 | até 5 blocos | 1 s | leque de 120°, 5 blocos | 9 | 0,7 s |
| Katana | 1 | 5 a 10 blocos | 1 s | avanço reto de 8 blocos | 9 | 0,9 s, de costas |
| Chuva de espadas | 2 | a cada 15 s | 0,7 s cada | 4 círculos de 1,4 onde o jogador está | 7 cada | ao pousar, 0,8 s |
| Pétala | 2 | a cada 14 s | 2 s | a pétala do jogador some por 8 s | queda: 6 | — |

- Nunca o mesmo golpe duas vezes seguidas. Pausa entre golpes: 0,8 s na parte 1 e 0,5 s na parte 2.
- Parte 2: leque → katana e garras → matadora saem em sequência; o aviso nunca encurta.
- Nas aberturas ele leva 25% a mais. Nenhum golpe pula a troca de parte nem o ajoelhar.
- Uma pétala por vez, nunca o centro.
- Só a Antimagia funciona lá dentro. A cura natural e as poções valem. Ele é imune a prisão, transformação e empurrão.

## Peças do código

- `ContractRules` (puro): escolha do golpe, dano devolvido, limites de vida, pétala de cada ponto, recarga. `DemonAttack`: tempos.
- `GrimoireDemon`: entidade não salva, estados e golpes. `GrimoireDuel`: um duelo por jogador (ilha, volta, fim).
- `ReturnPoint`: dado salvo no jogador com lugar, vida e recarga; quem entra no mundo ainda dentro do grimório é devolvido.
- `data/chrono_bubble/dimension/inside_grimoire.json` + tipo de dimensão; ilhas a 1.024 blocos umas das outras.
- `KnightCollapse` + dados em `KnightData`; botão **Reunir as páginas** em `Archive` e `ArchivistScreen`.
- Cliente: `FreeModel`, `GrimoireDemonRenderer`, `ClientContractFx` (avisos, páginas gigantes, forma pequena na União).

## Tarefas

**PR 1 (2.5.8), desabamento e Grimório Negro**
1. Contas do desabamento (ordem do chão, sombras) com teste antes; `KnightCollapse`; itens e jogadores para a sala dos selos.
2. Reunir as páginas no Arquivista; aviso no item; textos, config, README, CHANGELOG.
3. Conferir no servidor, revisão final, PR.

**PR 2 (2.5.9), o contrato**
4. `ContractRules` e `DemonAttack` com teste antes.
5. Dimensão, ilha, entrada, volta e tudo que encerra um duelo.
6. `GrimoireDemon`: estados, golpes, partes 1 e 2, ajoelhar e selar.
7. Exportar o modelo; `FreeModel`, animações, avisos e forma pequena.
8. Conferir no servidor, revisão final, PR.

## Review Focus

1. Ninguém fica preso no grimório nem perde itens: morte, saída, reinício, `/kill`, troca de dimensão, servidor caindo.
2. O desabamento nunca apaga itens, não prende ninguém e termina se o servidor reiniciar no meio.
3. As páginas só somem se o grimório for entregue; nada de grimório duplicado.
4. O contrato só vem de ajoelhar e selar; dois jogadores nunca dividem uma ilha.
5. Nenhum golpe acerta sem aviso, e sempre há chão alcançável.
6. O modelo novo não pesa no cliente nem carrega classe de cliente no servidor dedicado.
