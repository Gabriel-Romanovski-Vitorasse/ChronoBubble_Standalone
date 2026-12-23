# Magia Espacial, revisão — design

Data: 2026-12-22 · Status: aprovado pelo autor (Gabriel) e implementado na 2.6.1. Revê a magia feita em `2026-12-19-magia-espacial-design.md`.

## Por quê

Alguns golpes não valem o que custam (Terço do Céu contra monstros, poliedro, Foco) e um conversa pouco com o outro. A
revisão liga os golpes entre si, sem golpe nem tecla nova. São dois PRs: **2.6.1, a luta** (este documento) e
**2.6.2, o visual** (com prévia em imagem antes). Na 2.6.1 os efeitos novos usam os desenhos que já existem.

## 1. Prender e esmagar

- Se o poliedro ou o cubo grande estala em alguém preso na **sua** prisão de vidro, a cela estilhaça e o golpe tira
  **50% a mais** (poliedro 24, cubo grande 27).
- O preso de outro mago leva o dano normal, e a cela dele continua.
- O poliedro sobe de **12 para 16** de dano.

## 2. Rachadura

- Quem é ferido pelo Corte (toque, passo ou sequência) fica **rachado por 4 s** para aquele mago; outro corte renova.
- O **Foco** num alvo rachado morde com **50% a mais** (12 orbes: de 24 para 36). A rachadura acaba quando a revoada do
  Foco termina. A mana do Foco cai de 35 para 30.
- A revoada comum e a guarda não ganham o bônus: é o que faz o Foco ser a escolha contra um alvo só.

## 3. Terço do Céu que luta

- A cada **2 s**, uma placa corta **um** inimigo na área: **6 de dano** (com a parte que ignora armadura). O lugar é
  marcado **0,5 s antes**, e quem sair dele não é atingido.
- Escolhe o mais perto do centro, entre monstros, quem mira o mago e o jogador que o feriu por último. Não ataca animais,
  aldeões, aliados nem quem o mago não pode ferir.
- Inimigos dentro da área ficam com **Lentidão I**. Chefes levam o corte, mas não ficam lentos.
- Com o mago morto ou fora do jogo, ela continua de pé e expulsando magia, mas não corta.
- Esses cortes não dão Fragmentos e não deixam rachadura.

## 4. Barreira que reage

- Segura **um golpe corpo a corpo**: até **10 de dano** é anulado (o que passar disso, você leva), a barreira trinca,
  empurra o atacante e gasta 8 de mana. Refaz-se em **5 s**.
- Com 1 Fragmento, ela se refaz na hora: o próximo golpe também é segurado e gasta o Fragmento.
- Não segura os golpes do Cavaleiro do Vazio nem os de O Sem-Nome, explosões, queda ou fogo. Eles pedem esquiva.
- Não empurra chefes. Projéteis continuam como hoje.

## 5. Fragmentos

- Um golpe que acerta dá **1** Fragmento com um inimigo, **2** com dois ou três e **3** com quatro ou mais (Corte,
  passo, poliedro e cubo grande). Os orbes continuam dando 1 por revoada.
- A **prisão** gasta até 2 Fragmentos, se houver, e dura 1 s a mais por cada um. Em jogadores ela não gasta nem aumenta.

## Correção achada nos testes

Desde a 26.3 do jogo, `setInvulnerableTime(0)` não zera mais a espera entre golpes (agora é `damageCooldownTime`). Por
isso os 12 orbes tiravam o dano de um só, e a Sequência perdia cortes. Agora todo golpe espacial conta. O mesmo valia
para o golpe da mão esquerda da Antimagia e para golpes seguidos de O Sem-Nome.

## Config

Tudo na `SpatialConfig`: bônus do esmagar, tempo e bônus da rachadura, dano, intervalo e aviso da placa, lentidão ligada ou
não, limite, mana e recarga da barreira, e Fragmentos da prisão. Quem já tem o arquivo de config mantém os valores antigos do
poliedro e do Foco; o CHANGELOG avisa.

## Limites

- Nada disso funciona contra quem o mago não pode ferir (PvP desligado, bichos próprios).
- A Antimagia desfaz a rachadura junto com o resto, e as placas param quando o Terço some.
- Sair, morrer, trocar de magia ou de dimensão limpa a rachadura. A recarga da barreira só é limpa ao sair, para que
  desligar e ligar não a refaça antes da hora.

## Como vou conferir

- **Contas puras com teste antes:** Fragmentos por inimigos, dano do esmagar, rachadura (dono, tempo, bônus), quanto a
  barreira segura, relógio da placa.
- **Servidor com jogador simulado:** prender e esmagar, Foco com e sem rachadura, placa avisando e errando quem sai,
  Terço com o mago morto, barreira com zumbi, com o Cavaleiro e com Fragmento.
- **No jogo, pelo autor:** sensação do combo, dificuldade e leitura dos avisos.

## Visual (2.6.2)

- **Gigante do Terço do Céu:** `GlassGiant` desenha o corpo (faces sólidas) e `ClientHeavenThird` decide a pose. É só
  visual: sem colisão e sem vida. O servidor avisa cada soco com `SpatialThird.STRIKE` (lugar e ticks de aviso; 0 =
  desfeito) e o punho chega ao chão no tick do dano. Ele não soca enquanto segura o orbe do Apagar o Mundo.
- **Aviso:** 20 ticks. A opção mudou de nome (`third_punch_warn`) para o valor novo valer também em configs antigas.
- **Rachadura, cubinhos, barreira e esmagar:** `ClientSpatialBreaks`. Os cubinhos somem perto da câmera, para o poliedro
  não tapar a visão de quem lança.
- **Tempos:** `ThirdTimeline` e `CubeTimeline`, puros e testados.
