# Masmorra Arcana, etapa C: o Cavaleiro do Vazio

Prévias: `tools/models/make_void_knight.py` (corpo e poses) e `tools/previews/void_knight_fight_preview.py` (golpes).
História e falas: `docs/dungeon_lore.md`.

## Para que serve

Dar um fim à masmorra: uma luta que se aprende (todo golpe avisa antes) e que cobra saber lutar **sem magia** na última
fase, porque é isso que prepara a história da Antimagia. Não pode virar uma esponja de vida, uma luta que uma magia só
resolve, nem uma arena que prende o jogador para sempre.

## A luta, do começo ao fim

1. Com a Parede Selada aberta, Sir Aldren está sentado no trono, dormindo e invulnerável.
2. Um jogador (fora do criativo) passa do círculo de fora. Ele fala, leva 4 s para se levantar (tempo de os amigos
   entrarem) e a passagem se fecha. Aparece a barra de vida.
3. Três fases, por vida. Na troca ele fica 2 s invulnerável, muda de corpo e fala. O dano não pula fase: a vida para no
   limite até a troca terminar.

| Fase | Vida | Corpo | Golpes |
|---|---|---|---|
| 1, a espada | 100% a 65% | armadura fechada | Corte largo, Estocada, Golpe no chão |
| 2, o vazio | 65% a 30% | fendas acesas, lâmina em chama | + Passo do Vazio, Lâminas, Fenda |
| 3, o desespero | 30% a 0 | elmo partido, olho do Vazio | + Corte da Magia, Chuva do Vazio; 25% mais rápido |

4. **Vitória:** última fala, ele se desfaz, a passagem abre e fica aberta. Aquele chefe não volta: um por masmorra.
5. **Derrota ou fuga:** sem nenhum participante vivo na arena por 10 s, ele volta ao trono com a vida cheia e a passagem abre.
6. **A passagem abre sozinha depois de 3 minutos**, mesmo com a luta em andamento (é o aviso do Arquivista).

## Golpes (dano no Normal, antes da armadura; a dificuldade do jogo ajusta)

| Golpe | Aviso | Efeito | Como escapar |
|---|---|---|---|
| Corte largo | 0,7 s | 10 num leque de 130°, 5 blocos | recuar ou escudo |
| Estocada | 0,9 s | 12 numa linha de 10 blocos | sair da linha |
| Golpe no chão | 1 s | onda de 8 até 9 blocos | pular; depois a espada fica presa 2 s e ele leva 25% a mais |
| Passo do Vazio | 0,6 s | some e corta 10 atrás do alvo | virar e recuar |
| Lâminas do Vazio | 0,8 s | três lâminas de 7 | desviar ou ficar atrás de um pilar |
| Fenda | 2,5 s | puxa num raio de 7 e estoura 12 num raio de 4 | correr para fora |
| Corte da Magia | 1,5 s | desfaz as magias ativas e impede novas por 6 s; a cada 25 s no mínimo | lutar com a arma |
| Chuva do Vazio | 1,2 s | seis círculos de 8 | sair dos círculos |

Quem fica fora de alcance por 5 s (voando ou em cima de um pilar) recebe as Lâminas, em qualquer fase. Os avisos são
desenhos no chão, não partículas. Ele nunca quebra blocos.

## Números

- 400 de vida (o Wither tem 300), 10 de armadura; +50% de vida por participante além do primeiro, contado quando a luta começa.
- Config `[boss]`: vida, vida por jogador, multiplicador de dano, segundos sem magia, minutos até a passagem abrir.

## Magias contra ele

- Mesmas regras do Wither onde o mod já trata chefes, mais imunidade a: virar sapo, cubo-prisão, Levar, Chrono Stasis,
  troca de tamanho e empurrões. Dano de magia funciona normalmente.
- **Antimagia:** o Corte da Magia não a afeta (não é magia), e ele entra em `demonic_boss` (as espadas dão 1,5x).

## Recompensas

- Uma **Espada do Cavaleiro** (dano de netherita; 30% do dano ignora encantamentos de proteção e escudos mágicos do mod).
- 4 a 6 Cristais do Vazio e experiência de um Wither.
- **Um Fragmento Ilegível para cada participante**, direto no inventário (cai no chão se não couber).

## Como fazer

- **Escolhido: entidade própria, com o estado da luta guardado por masmorra no mundo.** A arena é achada pela peça
  `boss_room` e girada junto com ela, então **vale também para as masmorras da 2.5.5**, já geradas.
- Descartado: um bloco no trono, como a Runa do Guardião. É mais simples, mas só existiria em masmorras novas.
- Descartado: usar o corpo do esqueleto Wither com textura. Perderia as três formas e as poses dos golpes.
- Modelo em caixas com juntas, exportado do script; poses tocadas no cliente a partir do golpe e do tick em que começou.
- O fechamento usa a Parede Selada na passagem da arena, sem mexer na da sala dos selos. Quem tenta entrar durante a
  luta volta para a sala dos selos; os participantes não são expulsos.
- Contas puras com testes: fases e limite de vida, escolha do golpe, leque/linha/anel/círculos, vida por jogador.
- Reinício do servidor no meio da luta: a luta é cancelada, a passagem abre e ele volta ao trono.
- Pacífico: ele não acorda. Criativo e espectador não contam.

## Fica para depois

O desabamento e a luta do contrato (E), o Arquivista e a leitura dos Fragmentos (D), música própria.
