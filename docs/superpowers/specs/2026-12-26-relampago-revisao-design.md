# Magia do Relâmpago, revisão — design

Data: 2026-12-26 · Status: aprovado pelo autor (Gabriel); feito na 2.6.6 (luta), 2.6.7 (visual) e 2.6.8 (Mana Method).

## Por quê

Os golpes não conversam entre si, vários perdem dano por um defeito e o visual ainda é de partículas do jogo. A revisão
conserta, liga os golpes por uma marca só e depois traz o Mana Method. Nenhuma tecla nova.

## Caminhos pensados

1. **Só consertar e redesenhar:** rápido, mas os golpes continuam soltos.
2. **Marca Eletrizado (escolhido):** uma regra só, que alguns golpes deixam e outros aproveitam, como a Rachadura do Espaço.
3. **Carga que sobe de nível em combate:** mais profundo, mas mexe em todos os custos e repete o Fulgor da Luz.

## Três entregas

| Versão | O que entra |
|---|---|
| 2.6.6 | A luta: consertos e Eletrizado, com os desenhos que já existem |
| 2.6.7 | O visual, com prévia em imagem antes |
| 2.6.8 | O Mana Method do Relâmpago |

## 1. Consertos (2.6.6)

Achados lendo o código; cada um ganha um cenário que mostra o defeito antes do conserto.

- **Golpes seguidos se perdem.** Por 10 ticks depois de um golpe, o jogo ignora outro igual ou mais fraco. Isso atinge a
  rajada (um orbe a cada 4 ticks), a Tempestade (5 ticks) e a Nadaras (4 ticks). Todo golpe do Relâmpago passa a contar.
- **O soco do Manto não soma.** O choque de 3 sai antes do golpe e é descontado dele: uma espada de 7 continua tirando 7.
  Passa a tirar 10.
- **Acerta quem não devia.** Bichos seus são atingidos por quase tudo, e o Campo deixa lentos aldeões, animais e jogadores
  com PvP desligado. Golpes mirados acertam quem você pode ferir. Campo, Tempestade e Nadaras só escolhem monstros, quem
  mira você e o jogador que o feriu por último.
- **Passo e Keraunos cobram mesmo bloqueados** por uma parede. Passam a conferir o caminho antes de gastar.
- **Nadaras não para** quando a Antimagia a anula nem quando você troca de magia. Passa a parar.
- **Ajuste por causa do primeiro conserto:** a Nadaras dá 16 tiros. Com 5 de dano e todos contando, seriam 80 num alvo só;
  o dano por raio cai de 5 para **3** (48). A opção muda de nome, para valer também em configs antigas.

## 2. Eletrizado (2.6.6)

- **Quem deixa:** Tenjolia, Esfera Derrubadora, rajada e Campo Estático. Dura **4 s**, renova e vale só para o seu mago.
- **Alvo molhado conta como eletrizado** sempre. O dano de 1,5x em molhados continua.
- Ela não acaba ao ser aproveitada: o preparo é eletrizar um grupo e depois descarregar.

| Golpe | Num alvo eletrizado |
|---|---|
| **Descarga** | salta para até **2** inimigos a 5 blocos, com metade do dano (é o antigo raio em cadeia) |
| **Astrauza Celeste** | o raio cai no eletrizado mais perto do círculo (até 4 blocos) e tira **50% a mais** dele |
| **Passo com Alt e Keraunos** | cada eletrizado atravessado tira 1 s da recarga (até 3 s) |
| **Salim do Trovão** | a bola faz uma curva leve até o eletrizado mais perto |
| **Tempestade e Nadaras** | escolhem os eletrizados primeiro |

Em jogadores a Astrauza não persegue: cai onde foi mirada, e o aviso no chão continua servindo para sair.

## 3. Visual (2.6.7)

Tudo desenhado por código, sem as partículas do jogo:

- **Astrauza:** o círculo de runas no céu, nuvens escuras girando, o raio grosso com galhos e a marca queimada no chão.
- **Keraunos:** cinco anéis de runas sob os pés e o rastro que fica no ar.
- **Nadaras:** círculos de runas em pé em volta do mago, que brilham antes de atirar.
- **Esfera, rajada e Salim:** esferas com núcleo claro e arcos por fora; o Salim cresce na mão.
- **Campo e Eletrizado:** arcos pela casca do campo e pelo corpo do alvo.

Antes de programar, mando uma prévia em imagem para aprovação.

## 4. Mana Method (2.6.8)

O mesmo V, os mesmos três estágios e o mesmo risco. O que muda no Relâmpago:

- A natureza paga também a **Carga**: você paga 2/3, 1/3 e nada.
- **Chuva em você, ou trovoada a céu aberto, conta como lugar rico**, em qualquer bioma (no deserto não chove, mas troveja).

| Golpe | Estágio 1 | Estágio 2 | Estágio 3 |
|---|---|---|---|
| Descarga: alcance / dano / saltos | +4 / +1 / +1 | +8 / +3 / +2 | +12 / +5 / +3 |
| Tenjolia: raios | 2 | 3 | 4 |
| Astrauza: dano / raio | +2 / +0,5 | +4 / +1 | +7 / +2 |
| Passo Relâmpago: dashes a mais, sem custo | 1 | 2 | 3 |
| Keraunos: ricochetes em outros inimigos | 1 | 2 | 3 |
| Esfera: raio que puxa | +1 | +2 | +3 |
| Rajada: orbes | +1 | +2 | +4 |
| Salim: dano máximo / raio | +3 / +1 | +6 / +2 | +10 / +3 |
| Tempestade: raios / área | +2 / +1 | +4 / +2 | +6 / +4 |
| Nadaras: círculos | +1 | +2 | +3 |
| Manto: dano do soco, até desligar | +1 | +2 | +3 |
| Campo: raio, até desligar | +1 | +2 | +3 |

- Os dashes e os ricochetes vêm da obra: Luck usa círculos no ar como apoio para mudar de direção.
- Manto, Campo e Tempestade sustentada continuam cobrando por segundo ou por raio; o círculo só paga o custo de lançar.
- Nada disso quebra blocos.

## Limites

- Chefes podem ser eletrizados e levam o dano a mais, mas a Esfera e o Keraunos não os puxam nem empurram.
- A Antimagia tira o Eletrizado. Morrer, sair, trocar de magia ou de dimensão também.
- Tudo o que é número fica na `LightningConfig`.

## Como vou conferir

- **Contas puras, com teste antes:** marca (dono, tempo, renovar), saltos, desconto da recarga, tabela do Mana Method e custo.
- **Servidor com jogador simulado:** cada conserto antes e depois, bicho próprio e aldeão ilesos, cada linha das tabelas.
- **Cliente:** capturas de cada efeito novo.
- **No jogo, pelo autor:** ritmo da luta e equilíbrio.
