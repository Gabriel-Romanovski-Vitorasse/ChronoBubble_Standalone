# Masmorra Arcana, etapa E: o desabamento e o contrato

Última etapa da masmorra. Estado: aprovado; projeto em `docs/superpowers/plans/2026-12-22-masmorra-etapa-e.md`.

## 1. O desabamento

- Começa 5 s depois que o Cavaleiro some, com a passagem já aberta, e dura 60 s (contagem na tela de quem está na arena).
- O chão racha em roxo por 2 s e some, do trono para a saída. Um caminho de 3 blocos até a porta é o último a cair.
- Pedras caem do teto: sombra vermelha 1,5 s antes, 2 blocos de largura, 6 de dano. Não quebram blocos.
- Cair no buraco não mata: a pessoa volta à sala dos selos com 6 de dano. O mesmo vale para quem ficar até o fim.
- Itens no chão da arena vão para a sala dos selos quando o chão deles some; nada se perde.
- No fim, escombros fecham a passagem para sempre. Só a arena cai: o resto da masmorra, o cofre e o Arquivista ficam.
- Masmorras cujo Cavaleiro já caiu antes desta versão não desabam. Se o servidor reiniciar no meio, o desabamento termina
  na hora em que a área carregar.

## 2. O Grimório Negro

- Com as cinco páginas diferentes na mochila, a aba Fragmentos do Arquivista ganha o botão **Reunir as páginas**: ele
  consome as cinco e entrega o Grimório Negro, o mesmo item que hoje só existe no criativo.
- Usar o grimório desperta a Antimagia como já acontece hoje. O item avisa antes: quem o abre perde a mana.

## 3. O contrato

- Quem tem a Antimagia, mas não o contrato, aperta **Shift + 5** com a Energia Negra cheia. O demônio chama; apertar de
  novo em até 5 s aceita. Não funciona em combate (dano nos últimos 10 s).
- A luta é sozinho, **dentro do Grimório Negro**: uma dimensão própria e vazia, com uma ilha de pedra negra em forma de
  cinco pétalas e páginas gigantes em volta. Cada jogador tem a sua ilha. Lá não se põe nem se quebra bloco.
- **O Sem-Nome** (300 de vida, 2,6 blocos até o alto da cabeça), seguindo de perto a última foto que Gabriel mandou:
  corpo negro e esguio que esfumaça no contorno, cabelo branco em pontas, chifres de carneiro nas têmporas, lágrimas
  negras, sorriso fino de dentes pontudos, gola rasgada com a linha negra até o queixo, braço direito rachado de vermelho,
  asas em V com a barra roída e cauda com ponta de âncora. É um desenho só para a luta inteira, sem trevo no peito.
- **1ª parte, "Mostre as espadas":** luta com uma das quatro espadas do jogador por vez, sempre com aviso no chão.
  - Matadora: salto e golpe no chão, em círculo de 4 blocos.
  - Habitadora: fica em guarda por 3 s; bater nele aí devolve um corte reto com o dano guardado. A resposta é esperar.
  - Destruidora: leque de 120° e 5 blocos.
  - Katana: avanço reto de 8 blocos.
- **2ª parte, com metade da vida:** o mesmo demônio, agora com as quatro espadas girando em volta. Os golpes saem em
  sequência de dois ou três, e uma pétala da ilha por vez se apaga (aviso de 2 s) e volta depois de 8 s.
- **Fim:** com a vida no fim ele não morre. Ajoelha e estende a mão. Clicar nele com o botão direito **sela o contrato** e
  libera a Forma União. Afastar-se por 30 s recusa e volta sem o contrato.
- **Forma pequena:** com o contrato selado ele encolhe (menos de 1 bloco). Ao ligar a Forma União, ele aparece ao lado do
  jogador por 1,5 s e entra nele. É só visual.
- **Cair da ilha** custa 6 de dano e devolve ao centro dela.
- **Perder** (vida zerada ou sair do jogo): volta para onde estava com metade da vida, sem perder itens nem
  XP, e só pode tentar de novo em 10 minutos.
- Quem já recebeu o contrato por comando continua com ele.

## Falas (rascunho)

- Chamado: *"Cinco páginas e nenhuma mana. Venha cá. Quero ver quem está segurando o meu livro."*
- 1ª parte: *"São minhas, essas espadas. Mostre que sabe usá-las."*
- 2ª parte: *"Aldren parou aqui. E você?"*
- Derrota do jogador: *"Ainda não. Volte quando doer menos."*
- Fim: *"Ele queria o meu poder. Você só não quis cair. Está bem: me dê um nome depois. Agora, a mão."*
- Arquivista, depois do contrato: *"Ele está quieto. Em todos estes anos, nunca o ouvi quieto."*

## Config

`[collapse]`: ligar/desligar, duração e dano. `[contract]`: vida e dano do demônio, recarga para tentar de novo.

## Prévias

`tools/models/make_grimoire_demon.py` e `tools/previews/dungeon_stage_e_preview.py`.

## Entrega

Dois PRs: primeiro o desabamento e o Grimório Negro (2.5.8), depois a luta do contrato (2.5.9).
