# ChronoBubble (Minecraft 26.3 · NeoForge)

Magia de **Tempo independente**, sem o Block Clover. Versão para Minecraft **26.3** com **NeoForge 26.3.0.118**
(Java 25). O ChronoBubble original (addon do Block Clover para 1.16.5) continua no repositório `ChronoBubble_addon`.

Apesar do nome, o mod hoje tem **seis magias**, cada uma com o seu grimório; cada jogador fica com uma só.

> Pronto: **Tempo** (Chrono Stasis, Time Steal, Time Hop, zona do tempo, Grigora e Chrono Anastasis) ·
> **Relâmpago** · **Transmutação** · **Luz** · **Estrela** · **Torre dos Grimórios** com o altar que sorteia o grimório ·
> **menu das magias** e **combat bar** para todas · **Swallowtail** e **Ressurreição do Tempo** · **Conjunto do Rei Mago** ·
> **Masmorra Arcana** · **Antimagia**, com a luta do contrato.

## Grimório do Tempo

A magia do tempo vem **desligada**. Para ter ela, encontre a **Torre dos Grimórios**: uma torre octogonal de pedra,
alta, com telhado em cone e uma agulha luminosa na ponta (dá para ver de longe à noite), rara (mais ou menos uma a cada
1000 blocos, em planícies, florestas, savanas, prados, taigas e bosques de cerejeira). Ela tem quatro níveis ligados
por uma escada em espiral: salão de entrada, biblioteca (com um baú de livros), sala de estudo e o salão do altar, com
janelas altas, cristais e uma varanda. No salão do altar, clique com o botão direito no **Altar dos Grimórios**: o altar sorteia o
seu grimório ("o grimório escolhe o mago"). **Cada jogador recebe um só, para sempre** (continua depois de morrer).
Use o grimório (botão direito) para despertar a magia. Ele não some; usado de novo, abre o menu das magias.

- Para achar a torre: `/locate structure chrono_bubble:grimoire_tower` (operador).
- O altar sorteia da tag `chrono_bubble:grimoires`, com chances iguais: hoje o **Grimório do Tempo**, o
  **Grimório do Relâmpago**, o **Grimório da Transmutação**, o **Grimório da Luz**, o **Grimório da Estrela** e o **Grimório do Espaço**. O
  **Grimório Negro** (Antimagia) não sai do altar. Grimórios futuros só precisam entrar nessa tag, sem mudar a torre.
- Cada jogador tem **uma magia só**. Um grimório de outra magia não responde a quem já tem a sua.
- A torre é gerada por `tools/structures/make_grimoire_tower.py` (salva `data/chrono_bubble/structure/grimoire_tower.nbt`);
  `tools/structures/preview_structure.py` desenha qualquer estrutura em 3D sem abrir o jogo. A fundação entra 8 blocos no
  chão e o terreno em volta é preenchido, então o térreo fica no nível do chão.
- O grimório é o mesmo cilindro de páginas em espiral do ChronoBubble 1.16.5: flutua em 3D ao lado de quem o segura
  (e de você, com o modo de combate ligado) e se monta página por página quando a magia desperta.
- Antes de despertar, as magias, a combat bar, o menu e o HUD de mana e Time ficam escondidos/bloqueados.
- `require_grimoire = false` (config sincronizada) faz todo mundo já começar com a magia.
- Para testes (operador):
  - `/chronobubble awaken [jogador]` desperta o Tempo; `/chronobubble awaken <magia> [jogador]` desperta outra
    (`time`, `lightning`, `transmutation`, `light`, `star`, `antimagic`);
  - `/chronobubble forget [jogador]` tira a magia (e deixa o jogador pegar outro grimório no altar);
  - `/chronobubble contract <jogador> [true|false]` dá ou tira o contrato da Antimagia;
  - `/chronobubble frog <alvos>` e `/chronobubble golem <posição>` testam o sapo e os golens da Transmutação.

## Grimório do Relâmpago

A segunda magia. Em vez de Time, ela usa **Carga**: volta sozinha (5 por segundo), **3 vezes mais rápido na
chuva**, e ser **atingido por um raio** enche a Carga toda (e não machuca nem põe fogo). O grimório é um **livro de
capa dura azul-gelo** (o modelo de livro do jogo, o da mesa de encantamento, com textura nossa: moldura prateada, selo
de raio, lombada com faixas e páginas com runas) que flutua **aberto ao lado do mago, com as páginas viradas para
ele**, virando sozinhas, com brilho ciano e faíscas.

| Slot | Magia | Tecla | Shift | Alt |
|---|---|---|---|---|
| 1 | Descarga | raio em linha reta | **Tenjolia**: raio que persegue o alvo | **Astrauza Celeste**: círculo no céu, nuvens e raio gigante |
| 2 | Passo Relâmpago | dash de ~10 blocos | dash duplo | atravessa e fere; com o Manto vira **Keraunos** |
| 3 | Manto de Raios (liga/desliga) | garras e grevas de energia: velocidade e ataque rápido | **Esfera Derrubadora** (com o Manto): orbe que puxa | rajada de orbes (com o Manto) |
| 4 | Campo Estático (liga/desliga) | quem entra fica lento e leva choques | desvia flechas e tridentes | **Salim do Trovão**: segure para carregar a bola de raios |
| 5 | Tempestade | vários raios em volta | **Nadaras Relâmpago**: círculos mágicos atirando | sustentada enquanto houver Carga |

**Todas as 5 magias prontas**, além da Carga, do grimório no altar, da combat bar e do menu (M).

- **Descarga:** raio reto até 24 blocos (6 de dano). Shift: **Tenjolia** — raio rápido que sai da palma e persegue o
  alvo da mira, mudando de direção atrás dele (7 de dano). Alt: **Astrauza Celeste** — um círculo mágico se abre no
  céu sobre a mira, as nuvens se juntam e 1,5 s depois cai o raio gigante (10 de dano em volta, sem pôr fogo).
- **Feitiços da obra nos outros slots:** **Keraunos** (Alt 2 com o Manto ligado: cinco anéis de runa sob os pés, vira
  relâmpago e atravessa um caminho 1,6x mais longo com 12 de dano); **Esfera Derrubadora** (Shift 3 com o Manto: orbe
  que colapsa e puxa quem estiver a 5 blocos, 5 de dano; Alt 3: rajada de 5); **Salim do Trovão** (Alt 4: segure para
  a bola de raios crescer na mão e solte — voa devagar e explode, 6 a 18 de dano em até 6 blocos); **Nadaras
  Relâmpago** (Shift 5: 5 círculos mágicos em volta atiram raios três vezes cada nos inimigos mais perto, 3 de dano).
- **Passo Relâmpago:** dash de até 10 blocos na direção da mira (dá para subir), com rastro de raio. Shift: abre 2 s
  para um segundo dash grátis. Alt: atravessa os inimigos com 6 de dano.
- **Manto de Raios** (liga/desliga): **garras, grevas e chifres de energia** em 3D nos braços, nas pernas e no alto
  da cabeça (todo mundo vê),
  +30% de velocidade, +40% de velocidade de ataque e cada golpe dá 3 de dano elétrico a mais. Gasta 2 de Carga por
  segundo.
- **Campo Estático** (liga/desliga): esfera de 5 blocos com arcos elétricos; quem entra fica lento e leva choque.
  Shift: também desvia projéteis. Gasta 2 de Carga por segundo.
- **Tempestade:** 6 raios caem em volta (8 blocos), mirando os inimigos, 6 de dano cada (recarga 20 s). Alt:
  sustentada enquanto houver Carga (8 por raio); Alt de novo para parar.
- **Eletrizado:** Tenjolia, Esferas Derrubadoras e Campo Estático deixam o alvo eletrizado por 4 s (um arco passa pelo
  corpo dele), só para o seu mago. Alvo molhado conta sempre. Num eletrizado:
  - a **Descarga** salta para até 2 inimigos a 5 blocos, com metade do dano;
  - a **Astrauza** cai nele, se estiver a até 4 blocos da mira, com 50% a mais de dano (em jogadores, não persegue);
  - o **Passo com Alt** e o **Keraunos** recarregam 1 s mais rápido por eletrizado atravessado (até 3 s);
  - o **Salim** faz uma curva leve até ele; a **Tempestade** e a **Nadaras** o escolhem primeiro.
- O Relâmpago nunca fere seus bichos nem quem o PvP protege. O Campo, a Tempestade e a Nadaras só pegam monstros, quem mira
  você e o jogador que o feriu por último.
- Alvos molhados (na água ou na chuva) levam 1,5x o dano, e cada alvo atingido devolve 4 de Carga.
- Números em `lightning.discharge`, `flash_step`, `mantle`, `static_field` e `storm` na config sincronizada.

Config sincronizada: `lightning.max_charge`, `charge_regen_ticks`, `rain_multiplier` e `struck_refill`.
Teste (operador): `/chronobubble awaken lightning [jogador]` ou `/chronobubble awaken time [jogador]`.

## Grimório da Transmutação

A terceira magia (só usa mana), com cinco magias:

- **Feitiço do Sapo:** um feixe de bolhas e brilho de bruxa no alvo da mira (até 20 blocos, 30 de mana, recarga de
  10 s) que o transforma em **sapo**:
  - **mobs** viram um sapo de verdade por 30 s e depois voltam **iguais** (mesma vida, nome e equipamento). Se o sapo
    morrer, o mob morreu;
  - **jogadores** ficam 10 s em **Forma de Sapo**: encolhem, ficam lentos, pulam alto e todo mundo os vê como sapo;
    não atacam, não quebram blocos, não usam itens nem lançam magias. Leite desfaz. Respeita o PvP do servidor;
  - chefes (Wither, Dragão, Warden) são imunes.
- **Disfarce (slot 2):** copia o mob na mira (35 de mana, 30 s, recarga de 20 s). Todos te veem como ele, você fica do
  tamanho dele e ganha os poderes dele: aranha escala paredes, voadores sobem segurando o pulo e caem devagar, bichos
  da água respiram e nadam rápido, cavalos e lobos correm, coelhos e slimes pulam alto. Disfarçado de monstro, os
  monstros não te atacam. **Shift:** habilidade especial (enderman teleporta até 16 blocos; creeper explode sem quebrar
  blocos e o disfarce acaba). **Alt:** desfaz. Leite também desfaz.
- **Tamanho (slot 3):** **gigante** por 30 s (dobra de tamanho, mais alcance e dano, sobe blocos sem pular, aguenta
  quedas, um pouco mais lento; 25 de mana). **Shift:** **minúsculo** (passa por buracos de 1 bloco, mais rápido).
  **Alt:** **encolhe o alvo** na mira por 15 s (fica pequeno e bate 70% mais fraco; 30 de mana; chefes imunes,
  respeita o PvP).
- **Alquimia (slot 4):** tudo o que ela muda volta sozinho em 20 s (e também quando o servidor desliga). A tecla
  transmuta os blocos num raio de 2 em volta da mira: terra, pedra e outros blocos sólidos viram vidro, água vira gelo
  e lava vira obsidiana (30 de mana). **Shift:** ponte de folhas de 16 blocos, que sobe ou desce conforme o olhar
  (20 de mana). **Alt:** muralha de tijolos de pedra 5×3 à frente (25 de mana). Quebrar um bloco transmutado só devolve
  o original (sem farmar); baús e blocos muito duros não mudam.
- **Golem de Matéria (slot 5):** o bloco na mira vira um aliado por 60 s (50 de mana, recarga de 30 s). Ferro vira
  golem de ferro, neve vira golem de neve, abóbora vira **espantalho** (os monstros em volta largam os jogadores e vão
  até ele) e qualquer outro bloco sólido vira um **golem pequeno** daquele material, pintado com a textura do bloco (o
  desenho do golem de ferro com a cor de pedra, terra, obsidiana...), com vida e força conforme a dureza. Os aliados seguem o dono, atacam quem ele atacar e quem o atacar, e nunca atacam jogadores;
  no fim (ou se morrerem) voltam a ser o bloco, sem drops. **Shift:** chama os aliados. **Alt:** desfaz os aliados.
- O grimório é um livro verde-musgo com detalhes rosa e um selo de olhinhos de sapo, que flutua aberto com brilho verde.
- Config sincronizada: `transmutation.frog_*`, `disguise_*`, `size_*`, `shrink_*`, `alchemy_*`, `bridge_*`,
  `wall_mana` e `golem_*`. Teste (operador): `/chronobubble awaken transmutation`, `/chronobubble frog <alvos>` e
  `/chronobubble golem <posição>`.

## Grimório da Luz

A quarta magia (só usa mana), com cinco magias, a Forma de Luz e interações com a magia do tempo.

- **Radiância:** a mana volta conforme a luz do lugar — 0,5x no escuro total até 1,5x sob o sol ou luz forte. O HUD
  mostra o multiplicador atual numa barra dourada.
- **Flecha de Luz (slot 1):** **segure** a tecla: uma **lança de luz** (fina, com espinhos cruzados) aparece no ar ao
  lado do seu ombro, acompanha a sua mira e cresce enquanto carrega; **solte** para disparar, de 5 de dano (solta na
  hora) até 12 (carregada por 1,5 s) (12 de mana; depois de 10 s segurando ela dispara sozinha). **Shift:** rajada de 5 lanças que surgem atrás de você e disparam uma atrás da outra, 3 de dano cada
  (20 de mana). **Alt:** uma **Katana de Luz** (modelo 3D: lâmina curva dourada,
  tsuba de três discos de sol, cabo trançado) aparece na sua mão por 30 s; cada golpe dá 6 de dano (como a espada de
  ferro) e mais até 4 com a Radiância do lugar (6 no escuro, 10 na luz forte; o Fulgor da Forma de Luz soma por cima)
  e deixa um rastro de luz curvo no ar (35 de mana, recarga de 45 s). Enquanto ela existe, uma **bainha** escura com
  detalhes dourados fica na cintura esquerda; quando o tempo acaba, o braço leva a katana até a cintura, a lâmina
  entra deslizando na bainha com a mão acompanhando o cabo, clique, o braço volta e as duas somem num brilho. Se for jogada no chão, some na hora (e a bainha junto).
  Modelo gerado por `tools/models/make_light_katana.py`.
  Respeita o PvP e não acerta os seus pets.
- **Passo de Luz (slot 2):** teleporte até o ponto da mira, até 24 blocos (10 de mana). **Shift:** aparece nas costas
  do alvo na mira, já virado para ele (15 de mana). **Alt:** **Reflexo de Luz** — por 5 s, os próximos 3 golpes são
  desviados e você pisca para o lado (25 de mana, recarga de 10 s).
- **Espadas do Julgamento (slot 3):** 3 **espadas de luz 3D** descem do céu e giram em volta de você num carrossel,
  subindo e descendo, com rastro de luz e um anel no chão; quando um inimigo aparece (até 16 blocos), a espada mais
  perto vira para ele e dispara (6 de dano cada; 30 de mana). **Shift:** chuva de 8 espadas grandes do céu em volta da
  mira (45 de mana). **Alt:** as espadas giram rápido e bem perto de você por 6 s, como um escudo que destrói os
  projéteis que chegam perto (35 de mana).
- **Luz Curativa (slot 4):** cura 8 de vida em você e dá Regeneração (30 de mana, recarga de 10 s). **Shift:** cura
  os jogadores e os seus pets num raio de 8 (45 de mana). **Alt:** purifica — tira os efeitos ruins seus e dos
  aliados em volta; mortos-vivos perto levam 6 de dano e pegam fogo (35 de mana, recarga de 15 s).
- **Forma de Luz (slot 5):** a tecla liga e desliga a forma (10 de mana para ligar e 3 por segundo ligada). Aparecem
  **asas e uma auréola de luz** em 3D (todos veem) e os inimigos num raio de 16 passam a brilhar. Enquanto ligada:
  - **Voo de luz:** segure Pular no ar para subir; Shift no ar abre as asas e você plana como de elytra, sem
    precisar de uma (segure Pular planando para um impulso de luz para onde olha); sem dano de queda;
  - **Luz própria:** ilumina em volta, a Radiância não fica abaixo de 1,0x e Cegueira e Escuridão não pegam;
  - **Fulgor:** cada magia de luz lançada dá 1 de Fulgor (máximo 5): +6% de dano de luz e recargas 4% menores por
    Fulgor. Com 5, o **Ápice**: a lança segurada (tecla 1) já sai carregada no máximo;
  - ao desligar (ou quando a mana acaba), a **Explosão Solar**: 4 de dano + 2 por Fulgor nos inimigos num raio de 6
    (empurra e põe fogo em mortos-vivos) e 2 de cura + 1 por Fulgor em você e nos aliados. Recarga de 5 s depois.

  **Shift:** o **Sino de Luz** — um sino dourado translúcido, com faixas de runas, desce sobre você por 8 s:
  golpes e magias de fora batem nele (aguenta 40 de dano), projéteis de fora somem e monstros são empurrados para fora;
  protege também jogadores e os seus pets lá dentro. No fim (ou se quebrar) ele se parte num clarão: 4 de dano, e os
  inimigos num raio de 8 ficam cegos ou lentos e fracos (40 de mana, recarga de 20 s). **Alt:** o **Pilar de Luz** —
  um círculo de runas gira e cresce no chão enquanto um fio de luz desce, e 1 s depois uma **coluna de luz** enorme cai,
  com anéis de runas descendo e uma onda no chão: 16 de dano num raio de 3 (80 de mana, recarga de 30 s). Muda com a
  dimensão (Mundo Normal: de dia, Radiância 1,0x+ e céu aberto; Nether: sobe do chão; End: pilar estelar roxo).
  Fora da forma, as magias de luz só deixam um brilho rápido. Asas geradas por `tools/models/make_light_wings.py`.
- **Luz e tempo:**
  - a **Zona do Tempo** de outro jogador segura a luz: feixes param na borda (o pedaço que entrou fica parado no ar e
    some), as espadas ficam presas como flechas e o Passo de Luz não a atravessa. A **Descarga** do relâmpago também
    para nela;
  - **luz represada:** num alvo congelado pelo Chrono Stasis, o dano de luz fica guardado e cai todo de uma vez quando
    o congelamento acaba sozinho (até 30; chefes no máximo 20% da vida). Tirado antes (leite, purificação), se perde;
  - a **purificação** (Alt da Luz Curativa) tira o Congelado e solta os aliados dos sustentados, sem avançar o tempo.
- O grimório é um livro branco-marfim com moldura dourada e um selo de sol, com brilho dourado.
- Config sincronizada: seção `light`. Teste (operador): `/chronobubble awaken light`.

## Grimório da Estrela

A quinta magia (só usa mana). O mago espalha **estrelas** coloridas paradas no ar — aglomerados pontiagudos de luz
amarela, ciano, rosa e roxa — que atiram sozinhas nos inimigos; os feitiços de constelação gastam as estrelas.
Pronta (etapas 1 a 3); a versão de união da cúpula, que também para o Tempo, vem com o segundo grimório.

- **Brilho Estelar:** à noite a céu aberto (e no End) vale 1,5x, de dia a céu aberto 1,0x e sem céu (cavernas,
  Nether) 0,6x. Multiplica o dano das estrelas, quanto tempo elas duram e a volta da mana.
- **Estrela (slot 1):** uma estrela no ponto da mira (até 24 blocos), por 30 s (vezes o Brilho Estelar), até 8 ao mesmo
  tempo (a mais antiga se apaga). Cada uma atira um feixe por segundo em monstros (e em quem estiver te atacando) a até
  10 blocos: 3 de dano (vezes o Brilho Estelar). 8 de mana. **Shift:** **Constelação em órbita** — 4 estrelas ficam girando em
  volta de você, na altura dos braços e seguem você até serem quebradas: cada uma se joga na frente de um projétil e quebra, e volta
  sozinha em 10 s (também voltam depois de gastas num Quartil). Com as 4 inteiras você **voa como no criativo** (duplo
  pulo). 24 de mana, mais 0,5 por segundo girando e +1 por segundo voando; aperte de novo para desfazer. **Alt:** **Estrela Cadente** — cai do céu na mira e explode: 10 de dano num raio de 3 (30 de mana,
  recarga de 10 s).
- **Quartis (slots 2 a 4):** cada um gasta 4 das suas estrelas (a até 32 blocos): primeiro as colocadas no mundo, das
  mais perto para as mais longe, e só se faltar as da órbita; elas se apagam e a luz corre por fios até virar o feitiço.
  - **Quartil Hasta (slot 2):** a luz converge na sua frente e sai como um feixe-lança para a mira: 14 de dano em tudo
    no caminho, até 40 blocos (25 de mana, recarga de 4 s). **Shift:** cada estrela atira num inimigo diferente perto da
    mira (6 de dano cada). **Alt:** **Hasta Maior** — 8 estrelas, lança mais larga e dano em dobro (50 de mana, recarga
    de 15 s).
  - **Quartil Flagelo (slot 3):** um chicote de luz varre um arco de 130° na frente, até 7 blocos: 9 de dano e empurra
    (20 de mana, recarga de 3 s). **Shift:** puxa os atingidos para você. **Alt:** **laço** — prende o alvo da mira
    (até 16 blocos) por 3 s, sem andar nem pular.
  - **Quartil Escudo (slot 4):** barreira de luz em pé na frente (4×3) por 12 s: projéteis de fora somem, monstros não
    passam e golpes e magias que a atravessariam batem nela (aguenta 50 de dano); você atravessa (25 de mana, recarga
    de 15 s). **Shift:** uma caixa de barreiras em volta do aliado na mira (ou de você). **Alt:** escudo espelhado — os
    projéteis voltam para quem atirou.
  - Os danos e a barreira são multiplicados pelo Brilho Estelar.
- **Conjunção (slot 5):** teleporta para o chão embaixo da estrela para onde você olha (até 64 blocos; 10 de mana,
  recarga de 2 s); tira você do Chrono Stasis. **Shift:** para a estrela mais longe. **Alt:** **Jardim Estelar** — uma
  cúpula de estrelas gira em volta de você (raio 10, vezes o Brilho Estelar) por 15 s: você e os aliados ficam com Força
  e Velocidade, os inimigos com Fraqueza e Lentidão e as suas estrelas atiram o dobro (60 de mana, recarga de 60 s).
- **Estrela e tempo:** dentro da Zona do Tempo de outro jogador as estrelas ficam paradas (não atiram nem se apagam,
  ficam azuladas) e os feixes delas param na borda da zona; a Conjunção tira você do Chrono Stasis.

## Grimório do Espaço — Magia Espacial

A sétima magia: **recortar e quebrar o espaço**. Os cortes se abrem como vidro ciano e branco, com o vazio roxo-negro
dentro, e recortam também os blocos do caminho, que **voltam sozinhos** depois de 30 s. Usa mana e, além dela, os
**Fragmentos de Espaço**: cada golpe que acerta solta de 1 a 3 cubinhos de vidro, conforme os inimigos atingidos, que
giram em volta do mago (até 9, no HUD em quadradinhos); fora de luta eles somem devagar.

| Tecla | Magia |
|---|---|
| 1 | **Corte Espacial:** o espaço racha por 0,25 s e estala num corte à frente (11 de dano, metade ignora a armadura) · Shift: **corte e passo**, você reaparece até 10 blocos à frente (também através da água) ferindo quem estava no caminho · Alt: **sequência** de 3 cortes com passos (eles param na frente do inimigo), e mais um por Fragmento (até 3 a mais). Quem é ferido fica **rachado** por 4 s |
| 2 | **Orbes do Arcanjo:** revoada de 12 orbes roxos que buscam os inimigos à frente e mordem 2 de dano cada · Shift: **guarda**, os orbes giram em volta de você por 5 s e se lançam em quem chegar perto · Alt: **foco**, todos no alvo da mira, com 50% a mais de dano se ele estiver rachado |
| 3 | **Sacrifício do Cubo:** um **poliedro 3×3×15** que sai da sua frente na direção do olhar e, depois de 0,4 s de tensão, estala: 16 de dano em quem estiver dentro e **todos os blocos de dentro somem** (e voltam) · Shift: **prisão de vidro** de 4 s (o preso não sai e projéteis não passam; chefes não) · Alt: **cubo grande** 5×5×5 onde você mira, gastando 3 Fragmentos. A prisão dura 1 s a mais por Fragmento (até 2), e o poliedro ou o cubo grande em quem está preso nela **estilhaça a cela** e tira 50% a mais |
| 4 | **Domínio do Espaço:** liga e desliga uma **barreira** (casca de placas de vidro, 3 de mana por segundo) que desfaz o que vem na sua direção: flechas e tridentes batem e caem, bolas e magias projéteis somem. Também segura até 10 de dano de um golpe corpo a corpo, empurra o atacante e se refaz em 5 s (na hora com 1 Fragmento) · Shift: **Dissipar**, um cubo de 8 blocos onde você mira desfaz a magia dos inimigos (invocações, projéteis, zonas) e tira dos aliados só as magias ruins (Chrono Stasis, sapo, encolhido, prisão de vidro); 1 Fragmento se desfez algo de inimigo · Alt: **Levar**, um portal (60 de mana, 3 s abrindo) até o **ponto marcado** escolhido, levando junto o alvo da mira a até 8 blocos |
| 5 | **Terço do Céu:** invoca onde você mira uma **entidade gigante de vidro e luz** (uns 14 blocos: cabeça em losango, olho no peito, braços de mangueira e punhos de blocos; dá para atravessar) que domina 12 blocos por 30 s, **expulsa a magia inimiga e apaga projéteis**, deixa os inimigos lentos e a cada 2 s soca o chão embaixo de um deles (6 de dano, com aviso de 1 s no chão: saia do círculo); continua de pé mesmo se você morrer · Shift: **Apagar o Mundo**, o orbe da varinha voa até ela e tudo no alcance é apagado: 20 de dano (até 52 com 9 Fragmentos) e uma esfera de blocos que voltam (raio 3 a 7); gasta todos os Fragmentos e a entidade some · Alt: **Chamar**, a entidade vai para onde você mira |

### Mana Method

**Segure V** para escrever um círculo de runas com a **mana natural** do lugar. Solte, e ele espera 6 s pela próxima magia,
que sai ampliada. Vale para as cinco magias espaciais e as cinco do Relâmpago, no toque, no Shift e no Alt.

| Estágio | Tempo | Poliedro | Cubo grande | Prisão | Dano | Mana que você paga | Recarga |
|---|---|---|---|---|---|---|---|
| 1 | 1 s | 4×4×16 (256) | 6×6×6 (216) | alvo + 1 | +2 | 2/3 | 8 s |
| 2 | 2 s | 4×4×24 (384) | 7×7×7 (343) | alvo + 2 | +4 | 1/3 | 14 s |
| 3 | 3,5 s | 4×4×32 (**512**) | 8×8×8 (**512**) | alvo + 3 | +7 | nada | 20 s |

As outras magias (a mana paga e a recarga são as mesmas da tabela de cima):

| Magia | Normal | Estágio 1 / 2 / 3 |
|---|---|---|
| Corte | alcance 6,25, dano 11 | alcance 8 / 10 / 12, dano 12 / 14 / 16 |
| Corte e passo (Shift 1) | até 10 blocos | até 13 / 16 / 20 |
| Sequência (Alt 1) | 3 cortes | 1 / 2 / 3 cortes a mais |
| Orbes (os três modos) | 12 | 15 / 18 / 22 |
| Barreira | raio 3, segura 10 | raio 3,5 / 4 / 5, segura 13 / 16 / 20, até desligar |
| Dissipar (Shift 4) | cubo de 8 | cubo de 10 / 12 / 16 |
| Levar (Alt 4) | abre em 3 s | abre em 2,5 / 2 / 1,5 s |
| Terço do Céu | raio 12, soco a cada 2 s | raio 14 / 16 / 18, soco a cada 1,8 / 1,6 / 1,4 s |
| Apagar o Mundo (Shift 5) | raio 3 a 7 | 1 / 2 / 3 de raio a mais, mesmo dano |

**No Relâmpago** a natureza paga também a **Carga** (você paga 2/3, 1/3 e nada), e chuva em você ou trovoada a céu aberto
conta como lugar rico, em qualquer bioma:

| Golpe | Normal | Estágio 1 / 2 / 3 |
|---|---|---|
| Descarga | alcance 24, dano 6, 2 saltos no eletrizado | alcance 28 / 32 / 36, dano 7 / 9 / 11, 1 / 2 / 3 saltos a mais (em qualquer alvo) |
| Tenjolia (Shift 1) | 1 raio | 2 / 3 / 4, cada um num inimigo perto do alvo (sem outro, no mesmo) |
| Astrauza (Alt 1) | dano 10, raio 2,5 | dano 12 / 14 / 17, raio 3 / 3,5 / 4,5 |
| Passo Relâmpago (2) | 1 passo (2 com Shift) | 1 / 2 / 3 a mais, sem custo, no mesmo modo e até 2 s depois do anterior |
| Keraunos (Alt 2 com o Manto) | uma investida | ricocheteia em 1 / 2 / 3 outros inimigos a até 10 blocos, onde houver chão |
| Manto (3) | choque de 3 | 4 / 5 / 6, até desligar |
| Esfera (Shift 3) e rajada (Alt 3) | puxa em raio 5; 5 orbes | raio 6 / 7 / 8; 6 / 7 / 9 orbes |
| Campo (4) | raio 5 | 6 / 7 / 8, até desligar |
| Salim carregado (Alt 4) | dano 18, raio 6 | dano 21 / 24 / 28, raio 7 / 8 / 9 |
| Tempestade (5) | 6 raios, área 8 | 8 / 10 / 12 raios, área 9 / 10 / 12 (sustentada: só a área) |
| Nadaras (Shift 5) | 5 círculos | 6 / 7 / 8 |

Manto, Campo e Tempestade sustentada continuam cobrando enquanto ligados. Nada disso quebra blocos.

Desligar a barreira, o Manto ou o Campo e **Chamar** (Alt 5) não gastam o círculo. O Apagar o Mundo continua apagando no máximo 1200 blocos
(`delete_erase_limit`), os mais perto do centro.

- **Lugar:** florestas, selva, taiga, pântanos, oceanos e cavernas exuberantes são ricos em mana (25% mais rápido); deserto,
  mesa, Nether, End e Escuridão Profunda são pobres (50% mais lento e só até o estágio 2). As listas são as tags de bioma
  `chrono_bubble:mana_rich` e `chrono_bubble:mana_poor`.
- **Risco:** escrevendo você anda 40% mais devagar, e levar dano quebra o círculo (recarga de 5 s). O que a barreira segura
  por inteiro não conta. Pronto, ele não quebra com dano, mas a Antimagia e o Corte da Magia o desfazem.
- Se a magia não sair (sem alvo, sem Fragmentos, em recarga), o círculo continua. A prisão só pega a mais monstros,
  jogadores que você pode ferir e quem está atacando você, até 5 blocos do alvo.
- O poliedro e o cubo ampliados nunca apagam mais de 512 blocos, e o chão embaixo de você fica.
- As três marcas embaixo da mira mostram o estágio (verde em lugar rico, dourado no comum, cinza no pobre) e a recarga.
- Config: seção `[mana_method]`. Plano: `docs/superpowers/specs/2026-12-23-mana-method-design.md`.

### Regras da Magia Espacial

- **Blocos apagados:** somem sem soltar item e sem mexer nos vizinhos (tochas e areia ficam no lugar, a água não
  entra), e voltam um por um com um brilho de vidro. Se alguém puser um bloco no buraco, o original não apaga o novo.
  Nunca apaga baús e blocos com conteúdo, bedrock, líquidos, blocos da Torre dos Grimórios e da Masmorra Arcana, nem
  onde o jogador não poderia quebrar. Se o servidor fechar antes, tudo volta na hora. `erase_blocks = false` desliga.
  Os blocos apagados ficam guardados de forma compacta (posições num vetor de números e os tipos de bloco numa
  paleta), e os que voltam no mesmo instante vão ao cliente num pacote só.
- **Pontos marcados:** no menu (M), o botão **Pontos marcados** guarda até 3 lugares (marcar onde você está, escolher,
  apagar). Eles ficam salvos e continuam depois de morrer. O Levar vai ao escolhido, só na mesma dimensão: mexer mais
  de 1,5 bloco, levar dano ou trocar de magia enquanto o portal abre cancela (a mana fica gasta). Se o ponto estiver
  bloqueado, procura lugar até 3 blocos acima; sem lugar, não vai e a mana volta. Chefes não são levados.
- **Colisão:** dois feitiços espaciais de magos que podem se ferir se anulam quando se encontram (orbe com orbe, um
  corte passando pelos orbes do outro, duas entidades do Terço do Céu perto demais), num estouro de vidro que não
  fere e não quebra blocos. Aliados não se anulam.
- **Antimagia:** as espadas e os golpes especiais desfazem cortes em tensão, cubos, a prisão, os orbes, a barreira,
  o portal abrindo e o Terço do Céu (e um Apagar o Mundo a caminho não sai).
- O plano completo está em `docs/superpowers/specs/2026-12-19-magia-espacial-design.md`.

## Grimório Negro — Antimagia (em construção)

Quem desperta o **Grimório Negro** de cinco folhas perde a mana e não usa outras magias. No lugar entra a **Energia
Negra** (máximo 500, começa cheia), que aparece no HUD: volta sozinha 3 por segundo fora da Forma Negra e enche mais 4
por golpe dado com uma espada da Antimagia e 2 por golpe recebido. O grimório vem das cinco páginas
diferentes da Masmorra Arcana, reunidas pelo Arquivista (no criativo, está na aba Ferramentas).

| Tecla | Magia |
|---|---|
| 1 | **Espada Matadora de Demônios** (o cutelo gigante, ~3,2 blocos): 14 de dano, a mais pesada e a mais lenta |
| 2 | **Espada Habitadora de Demônios** (guarda de bronze em 4 pontas): 9 de dano, leve e equilibrada |
| 3 | **Espada Destruidora de Demônios** (a larga com o trevo): 11 de dano, pesada e forte |
| 4 | **Katana Retalhadora de Demônios**: 8 de dano, a mais rápida |
| 5 | **Forma Negra** (liga/desliga): Força I, Velocidade II e Super Pulo; o braço da espada fica negro com rachaduras vermelhas, garras e um espinho no ombro; do mesmo lado, um chifre na cabeça, o olho negro com a íris vermelha, veias no rosto e uma asa nas costas; uma aura negra sobe em volta; precisa de 20 de energia e gasta 3 por segundo |

- **Forma União** (Shift + 5, precisa do **contrato** com o demônio do grimório, explicado abaixo; para testar sem lutar:
  `/chronobubble contract <jogador>`): o corpo inteiro fica negro com um X vermelho no peito, dois chifres, os dois olhos
  vermelhos, asas que batem (mais rápido voando) e capa rasgada. Força II, Velocidade II, Super Pulo II, Resistência e
  **voo**; as duas espadas que não estão nas mãos **giram em volta**, desfazem projéteis mágicos que chegam perto e atacam
  sozinhas os monstros em até 6 blocos (metade do dano delas, a cada segundo). Precisa de 150 de energia e gasta 8 por
  segundo.
- **Puxar do grimório:** ao apertar a tecla de uma espada, o Grimório Negro que flutua ao seu lado vem para a frente,
  a espada nasce das páginas com o cabo para cima e vai para a mão, e o grimório volta para o lado (menos de 1 s).
- **Forma Negra com duas espadas:** a nova espada vai para a mão direita e a que estava nela passa para a esquerda.
  O **clique direito ataca com a espada da esquerda** (com a recarga dela), e alternar as mãos em até 1,5 s dá +25% de
  dano (combo). Os golpes especiais funcionam com as duas. Apertar a tecla da espada da esquerda troca as duas de mão.
- Cada tecla de espada tira aquela espada do grimório para a mão (apertar de novo guarda; o que estava na mão vai para a
  mochila). Só uma espada fica fora por vez; trocar de item na barra, guardar na mochila ou jogar no chão devolve a
  espada ao grimório.
- **Matadoras de demônios:** contra seres do Nether e do End (tag `chrono_bubble:demonic`) as espadas dão o dobro de
  dano, em qualquer dimensão; no Wither e no Ender Dragon (`chrono_bubble:demonic_boss`), 1,5x. Jogadores não contam.
- **Golpes especiais** (custam Energia Negra, metade no Modo Negro; apertar o golpe de outra espada tira ela do
  grimório primeiro):

  | Espada | Shift | Alt |
  |---|---|---|
  | Matadora | **Postura de bloqueio** (3 s, mais lento): feitiços e projéteis de frente se desfazem na lâmina | **Golpe no chão**: anula toda magia num raio de 6 blocos e fere (8) quem está perto |
  | Habitadora | **Absorver** (3 s): o próximo feitiço ou projétil some e fica guardado na espada (até 40) | **Devolver**: corte negro reto com 1,5x o dano guardado, atravessando todos (18 blocos) |
  | Destruidora | **Cortar a magia** do aliado na mira (ou a sua): Stasis, sustentados, sapo, tamanho, disfarce e efeitos ruins | **Corte em leque** (120°, 5 blocos, 9 de dano) que quebra escudos, sinos, zonas, estrelas e golens |
  | Katana | **Onda de corte** (7 de dano, até 3 alvos, 20 blocos) | **Saque**: avança 8 blocos (12 no Modo Negro) cortando todos no caminho (10) |

- **Anulação:** cada golpe com as espadas corta a magia do alvo (Chrono Stasis, sustentados, sapo, tamanho, disfarce,
  Forma de Luz, a Zona do Tempo de quem é acertado e golens de matéria). Os golpes especiais desfazem também estrelas,
  Quartis Escudo, Jardins Estelares, Sinos e Pilares de Luz, espadas de luz voando, raios teleguiados, esferas e raios do
  céu a caminho, esferas de Stasis e bolas de fogo. Cada magia desfeita dá 5 de Energia Negra.
- Modelos: `tools/textures/make_antimagic_swords.py` (desenhos), `tools/models/make_dweller_model.py` e
  `tools/models/make_antimagic_models.py` (modelos 3D), `tools/textures/make_antimagic_icons.py` (ícones).

## Masmorra Arcana (em construção)

Dungeon subterrânea gerada com o mundo (mais ou menos uma a cada 750 blocos, em planícies, florestas, taigas, savanas,
desertos, badlands, selvas, pântanos e áreas de neve). Na superfície, uma **ruína** de pilares quebrados em volta de um
poço; uma **escada em espiral** desce uns 30 blocos até o salão de entrada. As salas são sorteadas a cada dungeon:

- o caminho principal é sempre **entrada → cruzamento 1 → cruzamento 2 → sala dos selos → arena do chefe**;
- dos cruzamentos saem quatro salas que **sempre existem**: as câmaras da **Sentinela**, do **Espectro** e do **Mago** e a
  **Biblioteca da Ordem**, com o **cofre** atrás dela;
- depois das câmaras vêm salas sorteadas: **monstros** (jaula com spawner), **biblioteca perdida** (baú de livros),
  **armadilhas** (fosso de magma, passarela e flechas), **curva** com desabamento e outros cruzamentos; passagens que
  sobram são fechadas por uma parede.

**Selos, chave e cofre**

- **Guardiões:** a **Runa do Guardião**, no chão de cada câmara, o invoca quando alguém chega a 6 blocos. É o mob da sala
  com 3x a vida e barra de vida; derrotado, deixa a **Pedra de Selo** em cima da runa. A runa acende de novo em 20 minutos.
- **Sala dos selos:** clique direito com cada pedra no pedestal da mesma cor. Com as três, a **Parede Selada** se desfaz e
  a arena se abre (por enquanto vazia: o chefe vem na próxima etapa).
- **Chave Arcana:** está em uma das quatro **Estantes da Ordem** (um olho entre os livros); as outras mordem. Ela abre só
  a **Porta Arcana** da masmorra onde foi achada. No cofre há Cristais do Vazio, às vezes um **Fragmento Ilegível**,
  diamantes, livros encantados e outros tesouros.
- O cofre, a sala dos selos e a arena não quebram nem aceitam blocos, e quem se teleporta para dentro do cofre ou da arena
  ainda fechados volta para a sala da frente.
- Só valem para masmorras geradas a partir da 2.5.5; as antigas continuam como eram. Ajustes em `[dungeon]` na config.

**Mobs da masmorra** (cada um usa o corpo de um mob do jogo, com textura própria; ovos de spawn no criativo):

| Mob | Base | Como é |
|---|---|---|
| **Sentinela Rúnica** | zumbi | pedra viva: 40 de vida, armadura 10, lenta e difícil de empurrar; magia faz metade do dano |
| **Espectro de Mana** | vex | atravessa paredes; cada golpe bebe 25 de mana de quem tem magia |
| **Mago Renegado** | evocador | presas mágicas do chão e espíritos invocados |
| **Lâmina Errante** | esqueleto | rápida, luta de espada |
| **Cavaleiro Rúnico** | esqueleto wither | 50 de vida, armadura 12, espada de ferro e o wither do golpe |

A sala de monstros sorteia Lâminas, Cavaleiros e Sentinelas; a sala de armadilhas tem Espectros voando sobre o fosso.
O desabamento e o contrato com o demônio vêm na próxima etapa.

**O Arquivista.** Fica diante do atril da Biblioteca da Ordem, em toda masmorra gerada a partir da 2.5.5. Nada o fere nem o
tira do lugar. Clique nele com o botão direito:

- **Conversa:** a dica do que falta naquela masmorra e a lista do caminho (pedras, Cavaleiro e cofre).
- **Trocas**, sem limite:

| Dá | Recebe |
|---|---|
| 2 Cristais do Vazio | **Poção de Mana**: +100 de mana, recarga de 10 s (a Antimagia não tem mana) |
| 4 Cristais do Vazio | Livro encantado de nível 30, sorteado |
| 8 Cristais do Vazio | **Mapa da Ordem** para outra masmorra (se não achar, não cobra) |
| 1 página repetida | 3 Cristais do Vazio |

- **Fragmentos:** 1 Fragmento Ilegível e 1 cristal viram uma das cinco páginas do Grimório Negro. A leitura nunca repete
  enquanto faltar página; com as cinco lidas, ela devolve uma que você tenha perdido. As lidas ficam salvas em você.
- **Reunir as páginas:** com as cinco diferentes na mochila, este botão aparece na aba Fragmentos. Ele consome as cinco e
  entrega o **Grimório Negro**.

Preços e a mana da poção mudam em `[archivist]` na config.

**O chefe: Cavaleiro do Vazio.** Dorme no trono da arena e acorda quando alguém passa do círculo de runas. A passagem se
fecha e abre sozinha depois de 3 minutos; quem está do lado de fora não entra enquanto isso.

- **400 de vida**, armadura 10, e +50% de vida por jogador além do primeiro (sem teto). Em cada troca de fase (65% e 30%) fica 2 s
  invulnerável, e nenhum golpe pula uma fase.
- Todo golpe é **desenhado no chão** antes de acertar:

| Fase | Golpes novos |
|---|---|
| 1 | Corte largo (leque), Estocada (corredor de 10 blocos), Golpe no chão (pule a onda; a espada fica presa 2 s e ele toma +25%) |
| 2 | Passo do Vazio (some e reaparece atrás de você), Lâminas (os pilares bloqueiam), Fenda (puxa e explode) |
| 3 | Corte da Magia (desfaz a sua magia e deixa 6 s sem lançar; a Antimagia não sente), Chuva do Vazio |

- Quem fica longe dele por 5 s recebe as Lâminas em qualquer fase.
- Não vira sapo, não encolhe, não congela, não cabe no cubo espacial e não é empurrado. A espada antidemônio tem vantagem.
- Se todos morrerem ou saírem por 10 s, ele volta ao trono com a vida cheia. Derrotado, não volta naquela masmorra.
- **Prêmio:** a **Espada do Cavaleiro** (dano de netherite; 30% do golpe ignora encantamentos de proteção e as barreiras
  mágicas do mod), 4 a 6 Cristais do Vazio, a experiência de um Wither e um Fragmento Ilegível para cada participante.
- No Pacífico ele não acorda. Ajustes em `[boss]` na config.

**O desabamento.** 5 s depois que o Cavaleiro some, a arena começa a cair e dura 60 s (a barra roxa conta o tempo).

- O chão racha em roxo por 2 s e some, do trono para a porta. Um caminho de 3 blocos até a saída é o último a cair.
- Pedras caem do teto: a sombra vermelha aparece 1,5 s antes. Pedra, buraco ou ficar até o fim: 6 de dano.
- Quem cai volta à sala dos selos, e os itens que perderam o chão vão para lá também. Nada se perde.
- No fim, escombros fecham a passagem para sempre. O resto da masmorra, o cofre e o Arquivista ficam.
- Se todos saírem de perto ou o servidor parar no meio, ele termina na próxima visita. Ajustes em `[collapse]` na config.

**Depois da masmorra:** o Grimório Negro reunido leva à [luta do contrato](#o-contrato).

- Para achar: `/locate structure chrono_bubble:arcane_dungeon` (operador).
- Peças geradas por `tools/structures/make_dungeon.py` (também grava os arquivos de geração); com uma pasta como
  argumento, ele desenha as peças, uma dungeon de exemplo e o mapa visto de cima.

## O contrato

Quem tem a Antimagia e ainda não tem o contrato aperta **Shift + 5** com a Energia Negra cheia, com os pés no chão e sem ter lutado nos
últimos 10 s. O demônio chama; apertar de novo em até 5 s leva o jogador, sozinho, para **dentro do Grimório Negro**: uma ilha de
cinco pétalas onde não se põe nem se quebra bloco. Lá espera **O Sem-Nome** (300 de vida).

| Golpe | Aviso | O que faz | A resposta |
|---|---|---|---|
| Garras | 0,7 s | dois golpes de 5, até 3,5 blocos | recuar |
| Matadora | 1,4 s | salta e bate num círculo de 4 blocos: 12 | sair do círculo; ele fica aberto 1,4 s |
| Habitadora | anel azul, 2,7 s | guarda; se apanhar, devolve um corte reto de 10 blocos (6 a 14) | **não bater**: ele cansa e fica aberto 2 s |
| Destruidora | 1 s | leque de 120° e 5 blocos: 9 | sair do alcance |
| Katana | 1 s | avanço reto de 8 blocos: 9 | sair da linha; as costas dele ficam abertas |
| Chuva de espadas (2ª parte) | 0,7 s cada | quatro espadas caem onde o jogador está: 7 cada | não parar; ele desce cansado |
| Pétala (2ª parte) | 2 s | a pétala do jogador some por 8 s | trocar de pétala ou ir para o centro, que nunca some |

- Com metade da vida as quatro espadas passam a girar em volta dele, e dois golpes podem sair em sequência. Aberto, ele
  leva 25% a mais de dano.
- Escudo não segura os golpes dele: é preciso sair do aviso.
- Cair da ilha custa 6 de dano e devolve ao centro.
- **Vencer:** ele não morre, ajoelha e estende a mão. O clique direito **sela o contrato** e libera a Forma União.
  Ficar longe dele por 30 s recusa e volta sem o contrato.
- **Perder** (vida zerada ou sair do jogo): volta para onde estava com metade da vida, sem perder itens nem experiência, e
  só pode tentar de novo em 10 minutos.
- Com o contrato ele fica pequeno, e aparece por um instante para entrar no jogador quando a Forma União liga.
- Ajustes em `[contract]` na config: vida, dano e espera. Modelo e animações em `tools/models/make_grimoire_demon.py --export`.

## Swallowtail e Ressurreição do Tempo

A **Swallowtail** guarda Time (até 5000): clique direito guarda 100, Shift + clique direito devolve 100. A barra do item
mostra quanto tem; ela fica dourada e brilhando quando já dá para ressuscitar.

**Ressurreição do Tempo:** se você morrer carregando Swallowtails com **1500 de Time ou mais** guardado (somadas), o
tempo do seu corpo volta para antes do golpe: você fica no lugar com a vida cheia, sem efeitos ruins nem fogo, e com 5 s
de proteção. Isso gasta **todo** o Time guardado nas Swallowtails. O `/kill` e o vazio continuam matando, e o totem
da imortalidade age antes.

Receita da Swallowtail:

```
M V M      M = Pedregulho com musgo
D C D      V = Trepadeira
M V M      D = Diamante, C = Relógio
```

Config sincronizada: `swallowtail.capacity`, `swallowtail.transfer_per_use`, `resurrection.enabled`,
`resurrection.min_time` (1500) e `resurrection.protection_seconds`.

## Conjunto do Rei Mago

Quatro peças de armadura com o visual tirado da skin do Rei Mago feita pelo Gabriel (manto bordô com gola de pele
branca e barras douradas; a estrela na testa, desenhada em 3D e presa na cabeça). Cada peça vale para **qualquer magia**, mas o bônus muda conforme a sua:

| Peça | Receita | Tempo | Relâmpago | Luz | Transmutação | Estrela | Espaço |
|---|---|---|---|---|---|---|---|
| Estrela do Rei Mago (capacete) | diamante no meio, lápis-lazúli em cruz | Time regenera 2x | Carga regenera 2x | a Radiância nunca fica abaixo de 1,0x e a Forma de Luz já liga com 1 de Fulgor | Disfarce e Tamanho duram o dobro | o Brilho Estelar nunca fica abaixo de 1,0x | os Fragmentos de Espaço não somem fora de luta |
| Manto do Rei Mago (peitoral) | `WDW` / `RGR` / `RRR` (lã branca, diamante, lã vermelha, ouro) | +250 de mana máxima e +50% de regeneração (todas as magias) | + quem bate corpo a corpo leva 2 de choque | + a Explosão Solar é 50% mais forte | + imune a virar sapo e a ser encolhido | + as estrelas duram o dobro | + a barreira gasta metade da mana |
| Vestes do Rei Mago (calças) | `RDR` / `R R` / `G G` | magias gastam 25% menos Time | magias gastam 25% menos Carga | recargas 20% mais curtas (a da Forma de Luz também) | magias gastam 25% menos mana | +2 estrelas no limite | o Corte Espacial recarrega 25% mais rápido |
| Botas do Rei Mago | ` D ` / `L L` / `G G` (diamante, couro, ouro) | sem dano de queda (todas as magias) | + Passo Relâmpago 50% mais longo | + Passo de Luz 50% mais longe e voo de luz 50% mais rápido | + golens duram 50% mais | + Conjunção alcança 50% mais longe | + o Corte e Passo vai 50% mais longe |

**Conjunto completo** (as 4 peças): Tempo — o Grigora pega 2 blocos a mais de raio; Relâmpago — o Manto de Raios gasta
metade da mana; Luz — a Forma de Luz gasta metade da mana; Transmutação — um bloco igual ao lado do
escolhido também vira golem; Estrela — os Quartis gastam só 3 estrelas; Espaço — o Terço do Céu dura 50% mais. A descrição de cada peça lista o bônus de cada magia.

O conjunto é **3D** e justo no corpo, seguindo a skin: gola alta e pele nos ombros, os dois broches (vermelho e
verde) com a corrente e a cruz, faixa de pele creme na abertura do manto, punhos de pele, cordão dourado com borla no
ombro e uma capa rente às costas que levanta quando você anda (manto); manto até perto dos pés com barra de pele e
faixa azul na cintura (vestes); botas com bico; estrela em relevo na testa. O modelo fica em `assets/chrono_bubble/armor/wizard_king.json` e a textura em
`textures/entity/equipment/wizard_king_3d.png`, os dois gerados por `tools/models/make_wizard_king.py`;
`tools/models/preview_wizard_king.py` desenha uma prévia sem abrir o jogo.

Defesa de armadura de ferro (2/6/5/2). Os bônus ficam em `wizard_king` na config sincronizada. As texturas são
geradas por `tools/textures/make_robe.py` a partir da skin (que não fica no repositório).

## Menu das magias

Aperte **M** (ou use o grimório) para abrir o menu: à esquerda, as 5 magias; à direita, o que cada uma faz, como usar
(tecla, Shift, Alt), custo e recarga. Os números vêm da config do servidor, então sempre batem com o jogo. A roda do
mouse rola o texto se ele não couber.

## Combat bar

Aperte **R** para ligar o **modo de combate**. Com ele ligado, as teclas **1 a 5** lançam as magias da barra (que
aparece em **coluna na borda direita da tela**) em vez de trocar o item da mão; a roda do mouse continua trocando o item. **R** de novo
desliga.

A barra mostra as 5 magias de quem a está usando (as de cada magia estão nas seções dos grimórios acima). No Tempo:

| Tecla | Magia |
|---|---|
| 1 | Chrono Stasis: soco · Shift: arremessa a esfera · Alt: esfera sustentada |
| 2 | Time Steal: soco · Shift: esfera que drena vida · Alt: apodrece o alvo na mira |
| 3 | Time Hop · Shift: Aceleração · Alt: Decadência Temporal |
| 4 | Zona do tempo (liga/desliga) · Shift: Reversão do Tempo |
| 5 | Chrono Stasis Grigora · Shift: sustentado · Alt: Chrono Anastasis |

- O sustentado (Alt + 1 na esfera, Shift + 5 no Grigora) fica sozinho até você desligar a combat bar (R), lançar o
  mesmo sustentado de novo do mesmo jeito ou acabar a mana; o slot fica aceso enquanto ele durar.
- A recarga aparece escurecendo o ícone; a zona ligada e o sustentado acendem a borda do slot.
- A barra fica em `combat_bar_position` (`right` = borda direita, `left` = borda esquerda), na config do cliente.
- A ordem dos slots fica em `combat_slots`, na config do cliente (`stasis`, `steal`, `hop`, `zone`, `grigora`).
- Cada magia também tem um atalho direto em Controles → ChronoBubble, **sem tecla por padrão**, para quem preferir.

## Magia do Tempo em detalhe

- **Mana e Time:** cada jogador tem mana (máx. 500, recupera 10/s) e Time (máx. 1000, +1 por segundo). As barras
  aparecem no canto da tela. Ficam salvos e passam para o próximo corpo ao morrer.
- **Chrono Stasis** (slot **1**):
  - **1:** arma o soco por 5 s; o próximo golpe congela o alvo (15 de mana, 20 de Time).
  - **Shift + 1:** arremessa a esfera de Chrono Stasis, que congela quem acertar (15 de mana, 20 de Time, recarga de 3 s).
- **Time Steal** (slot **2**):
  - **2:** arma o soco por 5 s; o próximo golpe causa 4 de dano extra e rende 15 de Time (10 de mana).
  - **Shift + 2:** arremessa a esfera do Time Steal, que drena metade da vida do alvo (máx. 10) e cada ponto vale
    2 de Time (15 de mana, recarga de 3 s).
  - **Alt + 2:** o alvo na mira (até 6 blocos) apodrece por 3 s: cinzas, fumaça e lentidão; leva 8 de dano e você
    ganha 20 de Time aos poucos (20 de mana, recarga de 5 s).
- **Time Hop** (slot 3): salto de até 8 blocos para onde você olha, sem atravessar paredes; no lugar de onde você saiu,
  uma bolha-fantasma se parte (10 de mana, 15 de Time, recarga de 2 s).
  - **Shift + 3 — Aceleração:** o seu tempo corre mais rápido por 8 s: Velocidade II e Pressa II, com um rastro
    dourado (20 de mana, 30 de Time, recarga de 15 s).
  - **Alt + 3 — Decadência Temporal:** o tempo do alvo na mira (até 10 blocos) corre anos de uma vez. Monstros levam
    6 de dano e ficam com Fraqueza II e Lentidão II por 6 s, desfazendo-se em cinzas; filhotes viram adultos; mirando
    um bloco, as plantas em volta (3×3) crescem na hora (20 de mana, 25 de Time, recarga de 4 s).
- **Zona do tempo** (slot 4): esfera de 4 blocos em volta de você que para os projéteis de outros (flechas, bolas de fogo,
  tridentes...). Eles ficam presos numa bolhinha e se desfazem em 2 s. Gasta 3 de mana por segundo e desliga sozinha
  sem mana; desligar solta os projéteis presos.
  - **Shift + 4 — Reversão do Tempo:** o corpo do aliado na mira (até 12 blocos; sem ninguém na mira, o seu) volta a
    antes dos golpes: recupera a vida perdida nos últimos 10 s (até 10 corações), perde os efeitos ruins recebidos
    nesse tempo e o fogo apaga; um relógio dourado aparece no chão com os ponteiros voltando (25 de mana, 40 de Time, recarga de 10 s).
- **Grigora** (slot 5): congela todos num raio de 6 blocos (40 de mana, 60 de Time, recarga de 10 s).
  - **Alt + 5 — Chrono Anastasis:** uma cúpula dourada de 16 blocos de raio faz a área voltar ao passado. Os blocos que
    explosões (creeper, TNT...) destruíram no último minuto voltam ao lugar, do centro para fora, e o item que tinha
    caído some junto (não dá para duplicar; baús e blocos com conteúdo ficam de fora). Você e os aliados lá dentro
    recuperam a vida perdida e perdem os efeitos ruins dos últimos 10 s (80 de mana, 200 de Time, recarga de 60 s).
- **Sustentado** (Alt + 1 na esfera, Shift + 5 no Grigora): depois de lançado, os alvos ficam congelados sem precisar
  segurar nada, gastando 5 de mana por segundo por alvo (a mana não volta enquanto durar). Desligar a combat bar,
  lançar o mesmo sustentado de novo do mesmo jeito, ficar sem mana ou o alvo morrer/se afastar mais de 24 blocos solta. O sustentado e o Grigora não avançam o tempo no fim.
- **Tempo avançado:** quando o Chrono Stasis acaba sozinho, quem congelou paga 3 de Time por ponto de vida do alvo.
  Se o Time cobre a vida toda, o alvo vira pó; se não, leva o dano que o Time pagou. Chefes (Wither, Ender Dragon) só
  levam até 20% da vida máxima e nunca morrem por isso. Tirar o efeito antes (leite) não avança o tempo.
- **Congelado:** o alvo para no lugar (não anda, não pula, não cai) por 5 s; mobs ficam sem IA enquanto durar.
- **A bolha:** nasce com um clarão e os anéis entram girando; cada golpe no alvo congelado faz uma onda saindo do
  ponto atingido; no fim, ela se parte em cacos que voam e somem.

## Configuração

- `chrono_bubble-synced.toml` (regras, iguais para todos): mana, Time, custos, duração, recarga. Separado em seções:
  `[resources]`, as magias do Tempo (`[stasis]`, `[steal]`, `[aging]`, `[hop]`, `[zone]`, `[grigora]`, `[sustain]`,
  `[reversal]`, `[decay]`, `[acceleration]`, `[anastasis]`), `[grimoire]`, `[wizard_king]`, `[swallowtail]`,
  `[resurrection]`, `[lightning]`, `[transmutation]`, `[light]`, `[star]`, `[antimagic]` e `[spatial]`.
- `config/chrono_bubble-client.toml` (só visual): entrada, ondas, quebra, segundo anel, tamanho da bolha, HUD,
  posição das barras de mana e Time (`hud_position`: `top_right`, padrão, ou `top_left`), combat bar e o grimório 3D (`grimoire_3d`, `grimoire_side`, `grimoire_height`, `grimoire_front`, `grimoire_scale`).

## Compilar

Precisa do **Java 25**. Se ele não estiver instalado, o Gradle baixa sozinho na primeira compilação (plugin
`foojay-resolver-convention`).

```bash
./gradlew build
```

O `.jar` fica em `build/libs/`. O `build` também roda os testes (JUnit, em `src/test`); só os testes: `./gradlew test`.
Para um servidor de teste: `./gradlew runServer` (o cliente: `./gradlew runClient`).

**Versão automática:** a versão sai do número do pull request — PR 26 → `2.2.6`, PR 27 → `2.2.7`, PR 31 → `2.3.1`.
O build procura no git o último PR juntado; na `main` logo depois do merge usa o número dele, e num branch com trabalho
novo usa o do próximo PR. Ela aparece no nome do arquivo (`chrono_bubble-26.3-2.4.8.jar`), na lista de mods do jogo e
no começo do build (`ChronoBubble: versão 2.4.8`). Sem git (código baixado em .zip) vale o `mod_version` do
`gradle.properties` (atualize junto com o PR).

## Organização do código

Código em `src/main/java/com/gabriel/chronobubble` (o plano da organização está em `docs/refatoracao.md`):

- **Cada magia é uma `MagicSchool`** (`TimeSchool`, `LightningSchool`, `TransmutationSchool`, `LightSchool`,
  `StarSchool`, `AntimagicSchool`), registrada em `MagicSchools`: lançar, soltar a tecla, tick, limpeza e estado para
  os outros jogadores passam por ela. Uma magia nova é uma classe nova e uma linha no registro.
- **No cliente**, cada magia é uma `ClientMagicSchool` (registro `ClientMagicSchools`): ícones e slots da combat bar,
  entradas do menu e linha do HUD.
- **Uma classe por habilidade** (por exemplo `LightForm`, `JudgmentSwords`, `StarShield`, `LightningSky`,
  `AntimagicArts`, `Negation`); a classe da magia (`LightMagic`, `StarMagic`...) só junta as partes.
- **`common/`**: o que todas usam (`Cooldowns`, `Messages`, `Combat`, `Fx`).
- **Config por magia**: `CoreConfig`, `TimeConfig`, `LightningConfig`, `TransmutationConfig`, `LightConfig`,
  `StarConfig`, `AntimagicConfig`; `Config` só monta as seções.
- **Cliente**: `ChronoBubbleClient` liga tudo; `ClientRenderers`, `ClientPayloads`, `WorldEffects` e `Hud` fazem cada
  parte.
- **Contas sem Minecraft** (testadas em `src/test`): `AgingRule`, `StealRules`, `CombatSlots`, `BubbleFx`,
  `AntimagicRules`, `SaveMigration`.
- **`tools/`**: scripts Python que geram texturas, modelos 3D e estruturas (`tools/textures`, `tools/models`,
  `tools/structures`).

## Créditos

Inspirado na magia de Tempo de *Black Clover*. Sem personagens, áudio nem arte da obra. Licença MIT.
