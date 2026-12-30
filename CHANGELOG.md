# Changelog

## 2.6.8 (não lançado)

- **Mana Method no Relâmpago.** O círculo de runas (segurar V) agora amplia as cinco magias do Relâmpago:
  - **Descarga:** alcance até 36, dano até 11 e até 3 saltos a mais; Tenjolia com até 4 raios; Astrauza com dano até 17;
  - **Passo Relâmpago:** até 3 passos a mais sem custo; o Keraunos ricocheteia em até 3 inimigos;
  - **Manto, Esfera e rajada:** choque até 6, raio que puxa até 8, até 9 orbes;
  - **Campo e Salim:** campo até raio 8; Salim com dano até 28 e raio até 9;
  - **Tempestade e Nadaras:** até 12 raios em área 12; até 8 círculos.
- A natureza paga também a Carga, e chuva em você ou trovoada a céu aberto conta como lugar rico em mana, em qualquer bioma.
- Protocolo 34.

## 2.6.7 (não lançado)

- **Magia do Relâmpago, o visual.** Tudo desenhado pelo mod, sem partículas do jogo:
  - **Astrauza Celeste:** nuvens em blocos e círculo de runas no céu, marca no chão, raio grosso com galhos e uma queimadura
    que some em 10 s (só visual, não estraga blocos);
  - **Keraunos:** cinco anéis de runas sob os pés, outros cinco atravessados no caminho e um rastro de luz que fica no ar;
  - **Nadaras:** círculos de runas em pé, que acendem antes de atirar e viram para o alvo; cada um solta um feixe;
  - **Salim, Esfera Derrubadora e rajada:** esferas com miolo de luz e arcos por fora; o Salim cresce na mão;
  - **Campo Estático, Manto e Eletrizado:** arcos na casca e no corpo; um raio amarelo sobre a cabeça mostra, só para você,
    quem você deixou eletrizado;
  - Descarga, Tenjolia, Passo e Tempestade usam os raios novos.
- Em primeira pessoa os efeitos perto da câmera ficam menores e transparentes. Dano, custo e recarga não mudaram.
- Protocolo 33.

## 2.6.6 (não lançado)

- **Magia do Relâmpago, a luta.** Novo efeito **Eletrizado** (4 s): deixado pela Tenjolia, pelas Esferas Derrubadoras e pelo
  Campo Estático; alvo molhado conta sempre. A Descarga salta para mais 2 inimigos, a Astrauza cai no eletrizado com 50% a
  mais, o Passo com Alt e o Keraunos recarregam mais rápido, o Salim faz curva, e a Tempestade e a Nadaras o escolhem primeiro.
- **Correções:**
  - golpes seguidos (rajada, Tempestade e Nadaras) não perdem mais dano;
  - o choque do Manto de Raios agora soma ao golpe, em vez de ser descontado dele;
  - o Relâmpago não fere mais seus bichos, e o Campo, a Tempestade e a Nadaras deixam animais e aldeões em paz;
  - Passo Relâmpago e Keraunos bloqueados por uma parede não gastam mais nada;
  - a Nadaras para com a Antimagia e ao trocar de magia; chefes não são mais puxados nem empurrados.
- Como todos os raios agora contam, cada um da Nadaras tira **3** em vez de 5 (opção nova: `nadaras_bolt_damage`).

## 2.6.5 (não lançado)

- **Mana Method em todas as magias espaciais.** O círculo de runas (segurar V) agora amplia também:
  - **Corte:** alcance até 12 e dano até 16; corte e passo até 20 blocos; até 3 cortes a mais na sequência;
  - **Orbes:** até 22 nos três modos;
  - **Domínio:** barreira até raio 5 segurando 20 de dano; Dissipar até um cubo de 16; portal em até 1,5 s;
  - **Terço do Céu:** área até raio 18, soco a cada 1,4 s; Apagar o Mundo com até 3 blocos de raio a mais.
- Desligar a barreira e chamar a entidade não gastam o círculo.
- **Correção:** o orbe do Apagar o Mundo não some mais no meio do voo.
- Protocolo 32.

## 2.6.4 (não lançado)

- **Mana Method** (Magia Espacial): **segure V** para escrever um círculo de runas com a mana natural do lugar; solte, e a
  próxima magia sai ampliada. São 3 estágios (1 s, 2 s e 3,5 s), mais rápidos em lugares ricos em mana e só até o 2 nos
  pobres. Levar dano escrevendo quebra o círculo. A natureza paga 1/3 da mana da magia por estágio.
- Nesta versão ele amplia o **Sacrifício do Cubo**: poliedro e cubo grande até **512 blocos** (4×4×32 e 8×8×8), prisão
  pegando até 4 inimigos. As outras magias espaciais não gastam o círculo e entram na próxima versão.
- Seção nova `[mana_method]` na config; os biomas ricos e pobres são as tags `mana_rich` e `mana_poor`.
- **Correção visual:** anéis e placas da Magia Espacial não ficam mais com pedaços escuros vistos de certos ângulos.
- Protocolo 31.

## 2.6.3 (não lançado)

- **Magia Espacial:** os passos da Sequência param na frente do inimigo, em vez de passar dele, para os cortes seguintes
  também acertarem. Se ele morrer no meio, ela segue em frente.

## 2.6.2 (não lançado)

- **Magia Espacial, revisão do visual** (tudo desenhado por código, sem partículas):
  - **Terço do Céu:** agora é um **gigante de vidro** de uns 14 blocos, que se monta peça por peça, segue o inimigo com o
    olho do peito e **soca o lugar marcado**; no Apagar o Mundo ele segura o orbe entre as mãos. O dano é o mesmo;
  - o aviso no chão passou de 0,5 s para **1 s** (`third_punch_warn`, no lugar de `third_blade_warn`);
  - **Rachadura:** uma fenda no corpo do alvo, que estoura quando o Foco morde;
  - **Cubo grande e poliedro:** a caixa é fatiada em cubinhos, sugados para um buraco que fecha num ponto de luz;
  - **Barreira:** as placas do lado golpeado se partem e voltam acesas quando ela se refaz;
  - **Esmagar:** as paredes da cela voam em cacos grandes.
- Protocolo 30.

## 2.6.1 (não lançado)

- **Correção de dano:** golpes seguidos no mesmo alvo voltam a contar. Os orbes tiravam o dano de um só (2 em vez de 24) e a
  Sequência perdia cortes. O mesmo valia para o golpe da mão esquerda da Antimagia e para golpes seguidos de O Sem-Nome.
- **Magia Espacial, revisão da luta:**
  - **Prender e esmagar:** poliedro ou cubo grande em quem está na sua prisão estilhaça a cela e tira 50% a mais;
  - **Rachadura:** o Corte racha o alvo por 4 s, e o Foco nele morde com 50% a mais;
  - **Terço do Céu:** uma placa corta um inimigo a cada 2 s (6 de dano, com aviso no chão), e os inimigos na área ficam lentos;
  - **Barreira:** segura até 10 de dano de um golpe corpo a corpo, empurra e se refaz em 5 s (na hora com 1 Fragmento);
  - **Fragmentos:** até 3 por golpe, conforme os inimigos acertados; a prisão gasta até 2 para durar mais;
  - poliedro de 12 para 16 de dano, Foco de 35 para 30 de mana. **Quem já tem o arquivo de config continua com os valores
    antigos:** mude `prism_damage` e `focus_mana` em `chrono_bubble-synced.toml`.

## 2.6.0 (não lançado)

- **Correções das pendências:**
  - **Contrato:** se o servidor cair no meio da luta, a ilha continua sendo do jogador e os itens soltos nela voltam com ele;
    num servidor lento o demônio não some mais logo depois da entrada; o `/kill` nele encerra a luta sem punição;
  - **Cavaleiro do Vazio:** com 5 ou mais jogadores a vida continua crescendo além do limite de 1024 do jogo (o excesso vira
    resistência); quem chega no meio de um golpe vê a animação no ponto certo; o laço da Magia de Estrela não o prende mais;
  - **Masmorra Arcana:** balde cheio não derrama nas salas protegidas; os blocos temporários da Alquimia podem ser quebrados lá;
    a biblioteca nunca fica com dois Arquivistas, e ele não sai da dimensão dela;
  - **Magia Espacial:** o Corte e Passo atravessa água; os orbes não mordem através de vidro, cerca ou parede fina e não se
    cruzam mais sem colidir; quem sai da prisão de vidro não leva a queda acumulada; a parede da prisão funciona com bichos
    muito baixos; a Antimagia desfaz um corte em tensão em qualquer ponto da linha; coração amarelo vencendo não cancela o
    portal; o Terço do Céu aparece na hora para quem renasce; o Dissipar trata o bicho de um aliado como aliado.

## 2.5.9 (não lançado)

- **Masmorra Arcana, etapa E — o contrato:** Shift + 5 com a Energia Negra cheia chama o demônio do Grimório Negro, e
  apertar de novo leva para dentro dele.
  - **O Sem-Nome:** 300 de vida, duas partes, sete golpes avisados no chão, com modelo e animações próprios; no fim ele
    ajoelha, e o clique direito sela o contrato (Forma União);
  - dimensão `chrono_bubble:inside_grimoire`, com uma ilha por jogador; entra sozinha em mundos já criados;
  - perder devolve ao lugar de origem com metade da vida, sem perder nada, e com 10 min de espera; sair do jogo no meio também;
  - forma pequena do demônio ao ligar a Forma União; fala nova do Arquivista; config `[contract]`. Protocolo 29.

## 2.5.8 (não lançado)

- **Masmorra Arcana, etapa E — o desabamento:** 5 s depois que o Cavaleiro do Vazio some, a arena cai em 60 s. O chão racha
  em roxo e some do trono para a porta, com um caminho de 3 blocos por último, e pedras caem onde a sombra vermelha avisa. Quem cai ou
  fica até o fim volta à sala dos selos com 6 de dano; os itens do chão vão junto. No fim, escombros fecham a passagem.
  Arenas vencidas antes desta versão não caem. Config `[collapse]`.
- **Grimório Negro no sobrevivência:** com as cinco páginas diferentes, o Arquivista ganha o botão **Reunir as páginas**.
  O item avisa que quem o abre perde a mana. Protocolo 28.

## 2.5.7 (não lançado)

- **Masmorra Arcana, etapa D — o Arquivista:**
  - vive na Biblioteca da Ordem (vale para masmorras da 2.5.5 em diante, já geradas), com modelo próprio e tela de
    conversa, trocas e fragmentos;
  - itens novos: **Poção de Mana**, **Mapa da Ordem** e as cinco páginas do **Fragmento do Grimório Negro**;
  - páginas lidas salvas no jogador, mesmo depois de morrer; config `[archivist]`; ovo de spawn no criativo.
- Os modelos exportados dos scripts passam por `BoxModels`, usado pelo Cavaleiro e pelo Arquivista. Protocolo 27.

## 2.5.6 (não lançado)

- **Masmorra Arcana, etapa C — o Cavaleiro do Vazio:**
  - o chefe dorme no trono da arena; três fases, oito golpes, todos avisados com desenhos no chão, falas no chat e barra
    de vida; o corpo racha e ganha brilho a cada fase;
  - a passagem da arena fecha na luta e abre sozinha depois de 3 minutos; vale também para masmorras geradas na 2.5.5;
  - **Corte da Magia:** desfaz a magia ativa e deixa sem lançar por 6 s (a Antimagia é imune);
  - prêmios: **Espada do Cavaleiro**, Cristais do Vazio, experiência e um Fragmento Ilegível por participante;
  - config `[boss]`; ovo de spawn no criativo. Modelo e animações em `tools/models/make_void_knight.py --export`.
- **Correção — saque dos mobs da masmorra e do cofre:** as mesas usavam nomes que a 26.3 ignora em silêncio, então toda
  pilha vinha com 1 item e o Fragmento Ilegível do cofre vinha sempre. Agora valem as quantidades e as chances certas.
- Protocolo 26.
- Chefes de outros mods (tag `c:bosses`) também não viram sapo nem servem de disfarce.

## 2.5.5 (não lançado)

- **Masmorra Arcana, etapa B:**
  - planta nova: as câmaras da Sentinela, do Espectro e do Mago, a Biblioteca da Ordem e o cofre existem em toda masmorra;
  - **Runa do Guardião** e os três guardiões, que largam as **Pedras de Selo**; pedestais e **Parede Selada**;
  - **Chave Arcana** escondida nas **Estantes da Ordem** e **Porta Arcana** do cofre, com tabela de tesouro própria;
  - itens **Cristal do Vazio** e **Fragmento Ilegível** (o uso vem com o Arquivista);
  - o cofre, os selos e a arena são protegidos contra quebrar, construir, explodir e entrar por teleporte;
  - config `[dungeon]`. Só vale para masmorras geradas a partir desta versão; uma que tenha sido gerada pela metade antes da
    atualização pode ficar com salas que não se ligam.

## 2.5.4 (não lançado)

- **Magia Espacial, etapa 5 (concluída):**
  - **Rei Mago:** Estrela — os Fragmentos de Espaço não somem fora de luta; Manto — a barreira gasta metade da mana;
    Vestes — o Corte Espacial recarrega 25% mais rápido; Botas — o Corte e Passo vai 50% mais longe; conjunto — o
    Terço do Céu dura 50% mais.
  - **Colisão** entre feitiços espaciais de magos que podem se ferir: orbe × orbe, corte × orbes e Terço × Terço se
    anulam num estouro de vidro (sem dano e sem quebrar blocos).
  - **Antimagia:** desfaz cortes em tensão, cubos, celas, orbes, barreiras, portais abrindo e o Terço do Céu
    (`SpatialNegate`, somado na `Negation.area`, então dá Energia Negra).
- **Ajustes:** o pacote dos blocos voltando é dividido em lotes de até 512 (`common/Batches`); o aviso de barreira
  ligada/desligada vai a todos que veem o mago; o portal cancela se o mago muda de dimensão; o cliente limpa a
  entidade e as barreiras ao trocar de dimensão. Protocolo 25.

## 2.5.3 (não lançado)

- **Magia Espacial, etapa 4 — Terço do Céu** (slot 5):
  - **Toque:** a entidade gigante de vidro e luz no ponto da mira (até 16 blocos): coluna de luz, três anéis de
    placas girando, coroa de cubos que se monta e núcleo roxo. Domina 12 blocos por 30 s; a cada meio segundo
    desfaz a magia inimiga e os projéteis lá dentro. Continua de pé se o mago morrer ou sair; uma por mago.
  - **Shift — Apagar o Mundo:** o orbe sai da varinha e voa até a entidade; clarão, esfera roxa, dano (20 + 4 por
    Fragmento além do primeiro) e uma esfera de blocos apagados que voltam (raio 3 + 0,5 por Fragmento, até 7,5).
    Gasta todos os Fragmentos; a entidade se parte depois. Sem entidade ou sem Fragmento, nada é gasto.
  - **Alt — Chamar:** a entidade vai para onde o mago mira.
- Contas puras novas: `ThirdRules`, `ThirdTimeline` e `SpatialShapes.sphere` (JUnit).
- Prévia em `tools/previews/spatial_third_preview.py`. Config nova em `[spatial]`: `third_*`, `call_*`, `delete_*`.
  Protocolo 24.

## 2.5.2 (não lançado)

- **Magia Espacial, etapa 3 — Domínio do Espaço** (slot 4):
  - **Barreira** (toque liga/desliga): casca de placas de vidro girando em volta do mago, gasta mana enquanto ligada
    e desfaz projéteis que vêm na direção dele (flechas e tridentes batem e caem, ninguém perde item). Desliga
    sozinha sem mana, ao morrer, ao trocar de magia ou ao sair.
  - **Dissipar** (Shift): cubo de 8 blocos na mira; desfaz a magia de inimigos (os `negate` de cada escola, agora
    com filtro de dono para poupar o mago e os aliados) e tira dos aliados só Chrono Stasis, sapo, encolhido e a
    prisão de vidro de outro mago. Desfazer algo de inimigo dá 1 Fragmento.
  - **Levar** (Alt): portal até o ponto marcado escolhido (mesma dimensão), 3 s abrindo; leva junto o alvo da mira
    (não chefe). Cancela ao mexer, levar dano ou trocar de magia; destino bloqueado devolve a mana.
- **Pontos marcados:** até 3, salvos no jogador e copiados na morte (attachment `chrono_bubble:spatial_marks`,
  sincronizado só com o dono); menu próprio aberto pelo menu M; o servidor confere cada pedido.
- Visual por geometria (prévia em `tools/previews/spatial_dominion_preview.py`).
- Config nova em `[spatial]`: `barrier_*`, `dissipate_*`, `portal_*`. Versão do protocolo: 23.
- **Corte Espacial:** alcance do toque 25% maior (`cut_range` 5 → 6,25 blocos) e mais dano (`cut_damage` 7 → 11:
  um zumbi cai em 2 cortes, não 3; vale também para o corte e passo e a sequência). Mundos já criados guardam os
  valores antigos no `chrono_bubble-synced.toml`; troque lá.

## 2.5.1 (não lançado)

- **Magia Espacial, etapa 2:**
  - **Orbes do Arcanjo** (slot 2): revoada de orbes roxos que buscam os inimigos e mordem (cada orbe conta), guarda
    em volta do mago (Shift) e foco no alvo da mira (Alt). Os orbes não apagam blocos e se desfazem nas paredes.
  - **Sacrifício do Cubo** (slot 3): o **poliedro 3×3×15** na direção do olhar, com tensão e estalo, que apaga os 135
    blocos de dentro (eles voltam); a **prisão de vidro** (Shift), de onde não se foge nem passa projétil; e o
    **cubo grande** (Alt) gastando Fragmentos de Espaço.
  - Visual por geometria (prévias em `tools/previews/spatial_orbs_preview.py` e `spatial_cube_preview.py`).
  - Config nova em `[spatial]`: `orbs_*`, `guard_*`, `focus_*`, `prism_*`, `big_cube_*`, `prison_*`.
- **Blocos apagados mais leves:** `common/PackedBlocks` guarda posições num `long[]` e os estados numa paleta (um
  golpe de 135 blocos usa dois vetores, não 135 objetos); a volta manda um pacote por lote e tick, não um por bloco.
  A Chrono Anastasis usa o mesmo sistema.

## 2.5.0 (não lançado)

- **Corte Espacial mais detalhado:** agora tem uma construção.
  - **Tensão** (0,25 s): um fio-guia se traça até o fim do corte, rachaduras brotam dele, o ar ondula em volta da mão
    e um quadro de vidro se fecha nela. A mira fica presa onde você lançou.
  - **Estalo:** o dano sai aqui (quem saiu da frente durante a tensão escapa). Clarão, o espaço desliza (dois
    painéis de vidro desalinhados), cacos voam.
  - **Fenda aberta** com a borda serrilhada tremendo e cubinhos se soltando; depois **fecha em zíper** das pontas
    para o centro e deixa uma **cicatriz** que some.
  - Quem é atingido fica com uma marca de rachadura por meio segundo.
  - Config nova `cut_windup` (ticks de tensão, padrão 5; 0 = corte na hora). A sequência (Alt) continua sem tensão.
- Prévia: `tools/previews/spatial_cut_phases_preview.py`.

## 2.4.9 (não lançado)

- **Magia Espacial, etapa 1:** o **Grimório do Espaço** (no altar da Torre e no criativo) e o **Corte Espacial**:
  corte à frente que ignora parte da armadura, **corte e passo** (Shift) e **sequência** de cortes (Alt).
  - Os cortes apagam blocos, que voltam sozinhos depois de 30 s (sem duplicar itens; protegidos: baús, bedrock,
    líquidos, as estruturas do mod e áreas protegidas). Config `[spatial]`.
  - **Fragmentos de Espaço:** cubinhos de vidro girando em volta do mago, no HUD como quadradinhos.
  - Visual desenhado por geometria (fendas de vidro com o vazio roxo dentro), sem partículas.
  - Os outros 4 slots aparecem no menu como "em breve".
- A parte da Chrono Anastasis que devolve blocos virou uma peça comum (`common/BlockRestore`).

## 2.4.8 (não lançado)

- **Refatoração (SOLID/Clean Code), passos 6 a 8** — nada muda no jogo:
  - config dividida por magia (`CoreConfig`, `TimeConfig`, `LightningConfig`, `TransmutationConfig`, `LightConfig`,
    `StarConfig`, `AntimagicConfig`), com as mesmas chaves no arquivo;
  - `ChronoBubbleClient` dividido em `ClientRenderers`, `ClientPayloads`, `WorldEffects` e `Hud`;
  - testes novos para o combo e o dano contra demônios da Antimagia, as recargas e a conversão dos saves antigos.
- `mod_version` do `gradle.properties` (usado sem git) atualizado para a versão atual.
- README atualizado: as seis magias na introdução, Estrela no altar, todos os comandos de teste, seções da config,
  testes e um resumo da organização do código.

## 2.4.7 (não lançado)

- **Refatoração (SOLID/Clean Code), passos 1 a 5** — nada muda no jogo: utilitários comuns (`common/`), interface
  `MagicSchool` no servidor e no cliente, `LightMagic`, `StarMagic` e `LightningArts` divididas em uma classe por
  habilidade e a Energia Negra num campo próprio do save (com migração automática).
- **Masmorra Arcana, etapa A — os mobs:** Sentinela Rúnica, Espectro de Mana, Mago Renegado, Lâmina Errante e Cavaleiro
  Rúnico, cada um com atributos, uma habilidade, loot próprio e ovo de spawn. A sala de monstros sorteia entre três
  deles e a sala de armadilhas ganhou um spawner de Espectros.

## 2.4.6 (não lançado)

- **Forma União** (Antimagia, Shift + 5): corpo negro com X vermelho no peito, dois chifres, olhos vermelhos, asas que
  batem e capa rasgada; Força II, Velocidade II, Super Pulo II, Resistência e voo; as duas espadas que não estão nas mãos
  giram em volta, desfazem projéteis mágicos e atacam sozinhas os monstros perto. Precisa do **contrato** com o demônio
  (por enquanto pelo comando `/chronobubble contract`; depois, pela luta do contrato). Config `union_*`.
- Comando `/chronobubble awaken star|antimagic` agora mostra a mensagem certa.
- **Raios negros** saem do Grimório Negro enquanto a espada é puxada (desenhados como os raios do relâmpago, em zigue-zague
  negro com brilho vermelho-escuro, sem partículas).
- **Forma Negra mais detalhada:** o chifre passou para o lado do braço negro (o direito); ganhou **uma asa** nas costas,
  do mesmo lado; o olho desse lado ficou negro com a íris vermelha brilhando e veias negras no rosto; o braço ganhou mais
  rachaduras, garras e um espinho no ombro.

## 2.4.5 (não lançado)

- **Forma Negra com visual:** por cima da skin, o braço da espada fica negro com rachaduras vermelhas brilhando, um chifre
  curvo sai do lado esquerdo da cabeça e o olho desse lado fica vermelho; a aura negra continua em volta. Os outros
  jogadores também veem (inclusive quem chega perto depois que a forma ligou).
- **Corrigido:** a espada da mão esquerda (Forma Negra) aparecia virada e longe do punho; o jogo espelha sozinho a mão
  esquerda e o modelo já vinha espelhado.
- **Menos partículas:** os efeitos da Antimagia ficaram menores e em menor quantidade; os que acontecem colados no
  jogador (tirar a espada, aura da Forma Negra) quase não aparecem para ele mesmo, só para os outros.
- **Golpes mais fluidos:** o balanço do braço acompanha o peso de cada espada (a Matadora balança devagar, a katana
  rápido), em vez do balanço rápido padrão com uma recarga longa.

## 2.4.3 (não lançado)

- **Antimagia, etapa 2:** golpes especiais com Shift e Alt nas quatro espadas e a **anulação** das outras magias.
  - Matadora: postura de bloqueio (Shift) e golpe no chão que anula tudo em volta (Alt).
  - Habitadora: absorver (Shift) e devolver como corte negro (Alt).
  - Destruidora: cortar a magia de um aliado (Shift) e corte em leque que quebra escudos e zonas (Alt).
  - Katana Retalhadora: onda de corte (Shift) e saque em linha reta (Alt).
  - Todo golpe com as espadas corta a magia do alvo; cada magia desfeita enche a Energia Negra.
  - Cada magia do mod ganhou o seu "como ser anulada" (Zona do Tempo, Estrela, Luz, Relâmpago e golens).
  - Config: `antimagic.arts.*` e `antimagic.negate_gain`.
- **Energia Negra máxima: 500** (era 100).
- **Puxar a espada do grimório:** o Grimório Negro que flutua ao lado vem para a frente do mago, a espada sai das
  páginas e vai para a mão, e o grimório volta para o lado.
- **Energia Negra volta sozinha** (3 por segundo fora da Forma Negra) e começa cheia ao despertar. HUD: o número fica
  embaixo da barra. Corrigido: a energia ficava presa em 100 (o máximo da Carga do relâmpago).
- **Forma Negra com duas espadas:** a segunda vai para a mão esquerda; clique direito ataca com ela e alternar as mãos
  dá combo (+25%). Config: `combo_bonus`, `combo_window`.

## 2.4.2 (não lançado)

- **Antimagia, etapa 1:** o **Grimório Negro** (no criativo) desperta a Antimagia. Quem tem perde a mana e as outras
  magias; o recurso é a **Energia Negra**, com barra no HUD, que enche lutando e cai devagar parado.
  - Teclas 1 a 4 tiram a espada do slot do grimório para a mão: **Matadora**, **Habitadora**, **Destruidora** e
    **Katana Retalhadora** (14, 9, 11 e 8 de dano, mais que uma espada de netherite). Só uma fica fora por vez; guardar
    ou jogar devolve.
  - Contra seres do Nether e do End as espadas dão o **dobro de dano** (Wither e Ender Dragon: 1,5x); tag
    `chrono_bubble:demonic`, para os demônios do mod entrarem depois.
  - Tecla 5: **Modo Negro** (Força, Velocidade e Super Pulo com aura negra; gasta Energia Negra por segundo).
  - Ícones na combat bar, menu das magias, livro negro flutuando e config `antimagic.*`.
- **Destruidora:** a cabeça ficou com um domo arredondado e lados retos descendo até a lâmina.

## 2.3.8 (não lançado)

- **Tempo com os feitiços da obra:**
  - **Chrono Anastasis** (Alt 5): cúpula dourada que faz a área voltar ao passado. Blocos destruídos por explosões no
    último minuto voltam (sem duplicar o item que caiu), e os aliados lá dentro recuperam a vida perdida nos últimos 10 s.
  - **Grigora sustentado** passou para o **Shift 5** (lançar de novo com Shift solta).
  - **Reversão do Tempo** (Shift 4): cura o aliado na mira (ou você) pela vida perdida nos últimos 10 s.
  - **Aceleração** (Shift 3): Velocidade II e Pressa II por 8 s.
  - **Decadência Temporal** (Alt 3): monstros envelhecem (dano, Fraqueza e Lentidão), filhotes crescem e plantas
    crescem na hora.
  - Config: `reversal.*`, `decay.*`, `acceleration.*`, `anastasis.*`.
- **Círculo mágico de relógio:** as magias de Tempo abrem no chão um mostrador dourado com numerais romanos, anel de
  engrenagem com runas (gira ao contrário) e dois ponteiros: parados no Grigora, para a frente na Aceleração e na
  Decadência, para trás na Reversão e na Anastasis. Gerado por `tools/textures/make_clock_circle.py`.
- **Reversão e Anastasis desfazem efeitos ruins:** além da vida, tiram os efeitos ruins recebidos nos últimos 10 s
  (veneno, wither, lentidão, fraqueza...). O Chrono Stasis fica de fora.
- **Bolha depois da água:** a bolha do Chrono Stasis, a da Zona do Tempo, a esfera arremessada e os cacos da quebra
  agora são desenhados depois da água, do vidro e das nuvens (não são mais cortados).

## 2.3.7

- **Relâmpago com os feitiços da obra** (nomes parecidos, não iguais): **Tenjolia** (Shift 1, raio que persegue o alvo;
  substitui o raio em cadeia), **Astrauza Celeste** (Alt 1 agora abre um círculo mágico no céu e junta nuvens antes do
  raio gigante), **Keraunos** (Alt 2 com o Manto ligado), **Esfera Derrubadora** e rajada (Shift/Alt 3 com o Manto),
  **Salim do Trovão** (Alt 4, segurar para carregar) e **Nadaras Relâmpago** (Shift 5). Config: `lightning.arts.*`,
  `discharge.tenjolia_*` e `sky_warn_ticks` (saíram os `chain_*`).

## 2.3.6

- **Corrigido: água e nuvens cortando o brilho.** As estrelas, os efeitos da Luz (sino, pilar, rastro da katana) e os
  raios do Relâmpago agora são desenhados na fase das partículas, depois da água, do vidro e das nuvens — sem precisar do
  modo de gráficos Fabulosa (que pesa muito no FPS). Com a Fabulosa ligada continua funcionando.
- **Corrigido: estrelas "fantasma".** Estrelas que apareciam na tela mas não existiam mais no servidor (não atiravam e
  os Quartis não usavam) e o contador do HUD errado. Agora o servidor manda a cada 2 s a lista das estrelas de verdade:
  o cliente apaga as que sobrarem, e o limite do HUD vem do servidor.
- **HUD da Estrela:** o número de estrelas (`★` mundo, `✦` órbita) foi para uma linha embaixo da barra do Brilho
  Estelar (não corta mais na borda da tela).
- **Órbita na altura dos braços:** as estrelas da Constelação em órbita giram em volta do peito, não mais da cabeça.

## 2.3.5

- **Quartis gastam primeiro as estrelas do mundo:** das mais perto para as mais longe; só se faltar usam as da órbita
  (antes podiam gastar a órbita e derrubar o voo).
- **HUD da Estrela:** `★` conta só as estrelas colocadas no mundo, com o limite certo (10 com as Vestes do Rei Mago), e
  `✦x/4` mostra a órbita.
- **Corrigido:** as estrelas da Constelação em órbita não apareciam (o cliente as apagava no primeiro quadro: a conta
  do "fim da estrela" estourava para as que duram até quebrar).

## 2.3.4

- **Constelação em órbita (Shift 1):** 4 estrelas giram em volta da cabeça do mago e o seguem até serem quebradas
  (cada uma segura um projétil; volta sozinha em 10 s, também depois de gasta num Quartil). Com as 4 inteiras, **voo
  livre como no criativo**. Gasta mana por segundo (mais voando); apertar de novo desfaz. Config: `constellation_*`,
  `orbit_*`, `flight_mana_per_second`.

## 2.3.3

- **Magia da Estrela (etapa 3):** **Jardim Estelar** (Alt 5) — cúpula de estrelas girando em três anéis, com fios de
  constelação e um círculo no chão; dentro dela os aliados ganham Força e Velocidade, os inimigos Fraqueza e Lentidão e
  as estrelas do mago atiram o dobro. **Tempo:** estrelas dentro da Zona do Tempo de outro jogador ficam paradas
  (azuladas, sem atirar nem se apagar) e os feixes param na borda da zona. **Rei Mago (Estrela):** Estrela — Brilho
  Estelar mínimo 1,0x; Manto — estrelas duram o dobro; Vestes — +2 estrelas; Botas — Conjunção 50% mais longe;
  conjunto completo — Quartis gastam 3 estrelas. Config: `garden_*`.
- **Magia da Estrela (etapa 2): os Quartis.** Cada um gasta 4 estrelas (as mais perto), que correm por fios de luz
  até virar o feitiço. **Quartil Hasta** (feixe-lança; Shift: uma estrela por alvo; Alt: Hasta Maior com 8 estrelas),
  **Quartil Flagelo** (chicote em arco; Shift: puxa; Alt: laço que prende o alvo) e **Quartil Escudo** (barreira que
  some com projéteis, segura monstros e aguenta dano; Shift: caixa em volta de um aliado; Alt: espelhada, devolve os
  projéteis). Config: `quartile_range`, `hasta_*`, `whip_*`, `lasso_*`, `scutum`/`shield_*` da seção `star`.
- **Estrelas mais bonitas:** brilho em degradê suave (sem a borda do polígono), espinhos mais brilhantes que afinam até
  a ponta com um brilho colorido em volta (não ficam mais acinzentados atrás do halo) e um reflexo em cruz que pisca.

## 2.3.1

- **Magia da Estrela (etapa 1):** Grimório da Estrela (também sai no altar), Brilho Estelar (mais forte à noite a céu
  aberto e no End, mais fraca sem céu), estrelas coloridas paradas no ar que atiram nos inimigos (até 8, 30 s), Estrela
  Cadente (Alt 1) e Conjunção (slot 5: teleporta para baixo de uma estrela, escapa do Chrono Stasis). HUD com o Brilho
  Estelar e as estrelas no ar, ícones, menu e textos. Config: seção `star`.

## 2.3.0

- **Corrigido de vez:** o Golem de Matéria continuava com a textura de ferro porque o desenho do golem que o jogo usava
  não era o do mod (outro desenho estava no lugar). Agora a pintura é uma camada por cima do desenho do golem que
  estiver em uso, como as rachaduras do jogo, então funciona junto com outros mods. Mensagens `[golem]` no log ajudam
  a achar problemas; se a imagem do bloco faltar, o golem sai com a cor do bloco no mapa.

## 2.2.9 (não lançado)

- **Corrigido:** o Golem de Matéria aparecia com a textura normal de ferro. O cliente não recebia de que bloco ele era
  (a sincronização automática da NeoForge não chegava); agora o servidor avisa com uma mensagem própria quando o golem
  nasce e quando alguém passa a vê-lo.

## 2.2.8

- **Katana de Luz com o fio para baixo:** o modelo estava espelhado (fio e curva para cima na mão); agora o fio fica
  para baixo e a ponta sobe, como uma katana de verdade. Na bainha continua com o fio para cima.

## 2.2.7

- **Planar como de elytra:** na Forma de Luz, Shift no ar abre as asas e você plana com a física e a pose da elytra
  (sem precisar de uma); segurar Pular planando dá um impulso de luz para onde você olha.
- **Katana de Luz sem o brilho rosa** do encantamento.
- **Guardar a katana com gesto:** no fim do tempo o braço direito leva a katana até a cintura esquerda, a lâmina
  entra deslizando na bainha com a mão acompanhando o cabo, clique, e o braço volta (pose de braço nova da NeoForge,
  sem precisar de outro mod). Em primeira pessoa a mão sai da tela quando chega na bainha.
- **Katana de Luz segurada pelo cabo:** o ponto da mão estava perto da tsuba, então ela era segurada pela lâmina.

## 2.2.6

- **Versão automática pelo pull request:** PR 26 → 2.2.6, PR 27 → 2.2.7 (o build lê o número no git).
- **Katana de Luz (Alt 1):** a espada de luz virou uma katana 3D (lâmina curva dourada com fio branco, tsuba de três
  discos de sol, cabo trançado; tudo brilha no escuro) e cada golpe deixa um rastro de luz curvo no ar. Dano novo:
  6 de base (como a espada de ferro, e a descrição do item mostra isso), mais até 4 com a Radiância e o Fulgor por
  cima. Config: `blade_bonus_damage` (substitui `blade_damage`). **Bainha:** enquanto a katana existe, uma bainha de
  laca escura com boca, braçadeiras e ponteira douradas e um fio de luz fica na cintura esquerda (todos veem); no fim
  do tempo a katana é guardada nela, com um clique, e as duas somem num brilho.
- **Forma de Luz nova (tecla do slot 5):** agora liga e desliga gastando mana por segundo, com asas e auréola. Dá
  **voo de luz** (segurar Pular sobe, Shift plana), **luz própria** (ilumina em volta, Radiância mínima 1,0x, imune a
  Cegueira e Escuridão), revela os inimigos perto e junta **Fulgor** a cada magia de luz (+6% de dano e −4% de recarga
  por acúmulo; com 5, o **Ápice** faz a lança segurada sair carregada). Ao desligar, a **Explosão Solar** fere os
  inimigos e cura os aliados, mais forte com o Fulgor. O Sino foi para o Shift 5 e o orbe de luz saiu (a revelação
  dos inimigos ficou na forma). As magias de luz não acendem mais a forma sozinhas. Rei Mago (Luz): Estrela — a forma liga com 1 de Fulgor; Vestes — recarga da forma −20%; Botas — voo 50% mais rápido; Manto — Explosão
  Solar 50% mais forte; conjunto completo — a forma gasta metade da mana. Config: `light_form_*`, `fulgor_*`,
  `solar_*` (saíram `orb_*` e `light_form_seconds`).
- **Corrigido:** jogador disfarçado de mob (ovelha, porco...) mexia as patas rápido e travado; agora o passo do mob
  acompanha o jogador suavemente, como num mob de verdade.
- **Sino de Luz polido:** volta ao desenho original, mas liso e vivo, como uma barreira de luz: transparente de
  frente e brilhante nas bordas, ondas de luz subindo, um halo por fora, nervuras finas e runas em linhas e losangos que
  pulsam (sem os quadradinhos).
- **Pilar de Luz por dimensão:** no Mundo Normal precisa de dia, Radiância de 1,0x ou mais e céu aberto; no Nether a
  luz sobe do chão a qualquer hora (laranja, 80% do dano, joga para cima); no End um pilar estelar roxo desce do céu
  (90% do dano, deixa flutuando).
- **Conjunto do Rei Mago para todas as magias:** cada peça tem um bônus para cada magia (Tempo como antes; Relâmpago,
  Luz e Transmutação com bônus próprios), a mana extra do Manto e as Botas sem queda valem para todas, e o conjunto
  completo dá um bônus extra por magia. A descrição das peças lista tudo. Config: `wizard_king.robe_shock_damage`.

- **Golem de Matéria com a textura do bloco:** o golem pequeno não leva mais o bloco na cabeça; ele sai pintado com a
  textura do bloco de que foi feito (montada no cliente a partir do golem de ferro, mantendo luz e sombra, olhos e
  trepadeiras).

- **Masmorra Arcana (etapa 1):** dungeon subterrânea com ruína na superfície e escada em espiral; salas sorteadas
  (cruzamento, curva, armadilhas, monstros, biblioteca, cofre) e caminho principal garantido até a sala de selos e a
  arena do chefe; passagens que sobram são fechadas. `/locate structure chrono_bubble:arcane_dungeon`.

- **Torre dos Grimórios nova:** octogonal e bem maior (15×15, ~68 de altura), com fundação no chão (sem flutuar nem
  ficar enterrada), quatro níveis (entrada, biblioteca com baú, estudo e salão do altar com tablado, runas e cristais),
  varanda, telhado em cone e agulha luminosa. Corrigidos: vidraças apareciam como postes soltos (agora já vêm ligadas)
  e blocos inteiros no meio da escada obrigavam a pular (agora a espiral é só de degraus). Visualizador de estruturas
  em `tools/structures/preview_structure.py`.

- Primeira versão para Minecraft 26.3 (NeoForge 26.3.0.118), independente do Block Clover.
- Mana e Time próprios (salvos no jogador, copiados ao morrer, sincronizados só com ele) e HUD com as duas barras.
- Chrono Stasis: soco armado (Z) e esfera arremessada (Shift + Z); efeito que para o alvo no lugar e desliga a IA dos
  mobs enquanto dura; sons de início e fim.
- Time Steal (X): soco que rende Time, esfera que drena vida e vira Time (Shift) e apodrecimento do alvo na mira com
  dano e Time em pulsos (Alt).
- **Grimório do Tempo:** a magia do tempo vem desligada e desperta para sempre ao usar o grimório, achado em baús de
  estruturas (`chest_chance`, config de inicialização). Item com o ícone do cilindro de páginas; o modelo 3D do
  ChronoBubble 1.16.5 flutua ao lado de quem o segura e se monta ao despertar. `require_grimoire` na config
  sincronizada; comandos `/chronobubble awaken|forget`. Protocolo de rede 5.
- As barras de mana e Time ficam no canto superior direito, abaixo dos ícones de efeito (não cobrem mais minimapas);
  opção `hud_position` (`top_right` ou `top_left`).
- A faixa de numerais da zona do tempo não segue mais a câmera (de dentro, ficava sempre cortando a tela): fica presa
  no mundo e gira sozinha, devagar.
- **Espadas do Julgamento e lança carregada:** as espadas que giram em volta (tecla e escudo) agora são as espadas 3D
  de verdade, num carrossel com rastro de luz, e disparam do lugar onde estão; a lança segurada cresce e fica mais forte
  quanto mais tempo a tecla é segurada (`held_spear_min_damage` até `held_spear_damage`).
- **Lança segurada:** a tecla da Flecha de Luz agora é de segurar e soltar — uma lança fica no ar ao lado do ombro
  seguindo a mira e dispara quando a tecla é solta; a rajada de 5 lanças foi para o Shift (no lugar das agulhas). Novo
  pacote `KeyUp` (a combat bar avisa quando a tecla de um slot é solta). Protocolo 13.
- **Sino de Luz e Pilar de Luz novos:** a tecla do Clarão agora conjura o **Sino de Luz** (sino dourado 3D que
  protege quem está dentro e se parte num clarão no fim); o **Pilar de Luz** ganhou aviso com círculo de runas e uma
  coluna de luz 3D com anéis de runas e onda no chão. Efeitos desenhados no cliente (`ClientLightFx`). Protocolo 12.
- **Flecha de Luz nova:** a tecla agora conjura uma rajada de **lanças de luz** 3D (com espinhos cruzados) que
  aparecem atrás do mago e disparam na mira; o Alt virou a **Espada de Luz** empunhada por 30 s, com dano que cresce
  com a Radiância (no lugar do feixe grosso).
- **Espada de Luz em 3D:** as Espadas do Julgamento agora são lâminas brancas com guarda dourada e brilho, apontando
  para onde voam e girando devagar; as da chuva caem 2 a 2,5 vezes maiores. As asas e a auréola de luz ficaram sólidas e
  acesas (as partes translúcidas deixavam "buracos" mostrando o céu).
- **Grimório da Luz (etapa 3):** **Forma de Luz** (asas e auréola de luz em 3D depois de cada magia; as asas batem
  no ar e seguram a queda) e as interações com o tempo: a Zona do Tempo segura feixes, espadas e o Passo de Luz (e a
  Descarga), o dano de luz fica represado em alvos congelados e cai de uma vez no fim, e a purificação tira o
  Congelado e solta os aliados dos sustentados. Os modelos JSON aceitam grupos presos em outros grupos.
- **Grimório da Luz (etapa 2):** **Espadas do Julgamento** (espadas que giram e disparam sozinhas; Shift: chuva de
  espadas; Alt: escudo que destrói projéteis), **Luz Curativa** (cura; Shift: cura em área; Alt: purifica e queima
  mortos-vivos) e **Clarão** (cega e atordoa; Shift: orbe de luz que revela; Alt: pilar de luz do céu, só de dia).
- **Grimório da Luz (etapa 1):** quarta magia, com a **Radiância** (a mana volta mais rápido em lugares claros),
  **Flecha de Luz** (feixe que atravessa; Shift: leque de agulhas; Alt: feixe grosso carregado) e **Passo de Luz**
  (teleporte; Shift: nas costas do alvo; Alt: Reflexo de Luz, desvia os próximos golpes). Livro branco e dourado.
- **Transmutação (etapa 3):** **Alquimia** (blocos na mira viram vidro, gelo ou obsidiana; Shift: ponte de folhas;
  Alt: muralha de pedra; tudo volta sozinho) e **Golem de Matéria** (o bloco na mira vira aliado: golem de ferro, de
  neve, espantalho que atrai monstros ou golem pequeno do material; Shift chama, Alt desfaz; sem drops).
  `/chronobubble golem <posição>`. As cinco magias da transmutação estão prontas.
- **Transmutação (etapa 2):** **Disfarce** (copia o mob na mira: visual, tamanho e poderes dele; Shift usa a habilidade
  do enderman ou do creeper; Alt desfaz; monstros ignoram quem está disfarçado de monstro) e **Tamanho** (gigante;
  Shift: minúsculo; Alt: encolhe o alvo). Efeitos Gigante, Minúsculo, Encolhido e Disfarce. Protocolo 11.
- Corrigido: o jogo travava ao desenhar um jogador em Forma de Sapo (o sapo de mentira não tinha id).
- **Grimório da Transmutação** (terceira magia, no altar): **Feitiço do Sapo** — mobs viram um sapo de verdade e
  voltam iguais depois (o sapo guarda o mob inteiro); jogadores ganham a Forma de Sapo (encolhem, desenhados como sapo,
  sem atacar nem usar itens; leite desfaz; respeita o PvP). Livro verde e rosa. `/chronobubble frog`. Protocolo 10.
- **Relâmpago mais barato:** a Carga volta 5 por segundo (antes 1), acertos devolvem 4 e as magias custam menos
  (Descarga 10/30/50, Passo 8/18, Manto e Campo 2 por segundo, Tempestade 100 e 8 por raio sustentado).
- O livro do Relâmpago ficou do tamanho do grimório do Tempo e um pouco mais longe do braço.
- **Grimório do Relâmpago (etapa 3):** **Manto de Raios** (garras, grevas e chifres de luz na cabeça, em 3D numa camada do jogador,
  velocidade, ataque rápido e choque a cada golpe), **Campo Estático** (lentidão e choques em volta; Shift desvia
  projéteis) e **Tempestade** (raios em volta; Alt sustentada). Protocolo 9.
- **Grimório do Relâmpago (etapa 2):** **Descarga** (raio reto; Shift: em cadeia por até 4 alvos; Alt: raio do céu na
  mira, sem fogo) e **Passo Relâmpago** (dash com rastro de raio; Shift: dash duplo; Alt: atravessa e fere). Raios
  desenhados em zigue-zague com brilho ciano; alvos molhados levam mais dano; acertos devolvem Carga. Protocolo 8.
- **Grimório do Relâmpago (etapa 1):** cada jogador agora tem uma magia (tempo ou relâmpago; mundos antigos mantêm o
  tempo). O altar sorteia entre os dois. Recurso novo **Carga** (volta mais rápido na chuva, raios enchem), barra
  ciano no HUD, combat bar e menu com as 5 magias do relâmpago (ainda sem efeito). O grimório é um livro de capa
  azul-gelo em 3D, aberto e virando as páginas, com brilho e faíscas. `/chronobubble awaken time|lightning`. Protocolo de rede 7.
- **Torre dos Grimórios:** estrutura nova e rara com o **Altar dos Grimórios** no topo. O altar sorteia um grimório
  da tag `chrono_bubble:grimoires` (pronta para grimórios futuros) e cada jogador recebe um só, para sempre. Os
  grimórios não aparecem mais nos baús (a config `chest_chance` saiu).
- **Swallowtail** (guarda até 5000 de Time; o modelo enche conforme guarda) e **Ressurreição do Tempo**: ao morrer
  com 1500 de Time ou mais guardado nas Swallowtails, o jogador volta com a vida cheia e 5 s de proteção, gastando
  todo o Time guardado.
- **Conjunto do Rei Mago:** estrela (capacete), manto, vestes e botas, com o visual tirado da skin do Rei Mago feita
  pelo Gabriel. Bônus para quem despertou a magia: Time 2x mais rápido, +250 de mana máxima e +50% de regeneração,
  25% menos Time gasto e sem dano de queda. Receitas com lã, ouro, diamante, lápis e couro. Modelo 3D próprio
  justo no corpo, com detalhes em relevo: gola de pele, broches com corrente e cruz, faixa de pele na abertura do
  manto, punhos e barra de pele, cordão com borla, capa que balança, botas com bico e estrela na testa.
- **Sustentado sem segurar a tecla:** depois de lançado (Alt + esfera, Alt + Grigora), fica até desligar a combat bar,
  lançar de novo com Alt, acabar a mana ou o alvo morrer/se afastar. A mana não regenera enquanto houver sustentado,
  e o slot fica aceso na combat bar. Protocolo de rede 6.
- Corrigido: o Grigora sustentado (Alt) não ficava; o aviso de "tecla segurada" chegava ao servidor depois da magia.
  Agora ele vai antes, e o servidor dá uma pequena folga (6 ticks) no começo do sustentado.
- Corrigido: com a zona do tempo ligada (ou perto de uma bolha), dava para ver através da água. As bolhas agora são
  desenhadas sem gravar profundidade.
- **Menu das magias** (tecla M ou o grimório): descrição, como usar, custos e recargas de cada magia, lidos da config.
- A combat bar virou uma coluna de 5 slots na borda direita da tela (antes ficava em cima dos avisos da barra de
  ação); `combat_bar_position` agora é `right` ou `left`.
- **Combat bar:** a tecla R liga o modo de combate, em que as teclas 1 a 5 lançam as magias dos slots (com Shift e
  Alt, e segurando para o sustentado) em vez de trocar o item; barra acima da hotbar com ícones, números e recarga.
  Ordem configurável (`combat_slots`). Os atalhos diretos Z, X, C, V e G continuam existindo, mas sem tecla por
  padrão. Protocolo de rede 4.
- Time Hop (C) com bolha-fantasma que se parte; zona do tempo (V) que para e desfaz projéteis; Grigora (G); Chrono
  Stasis sustentado (Alt + Z na esfera, Alt + G). Protocolo de rede 3.
- Tempo avançado no fim do Chrono Stasis (regra `AgingRule` da versão 1.16.5, com testes).
- Bolha de numerais romanos com fresnel, entrada animada, ondas nos golpes e quebra em cacos (as mesmas contas da
  versão 1.16.5, em `BubbleFx`, com testes).
