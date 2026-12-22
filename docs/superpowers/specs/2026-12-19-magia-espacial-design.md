# Magia Espacial — design

Data: 2026-12-19 · Status: aprovado pelo autor (Gabriel) na conversa de brainstorm; implementado nas etapas 1 a 5 (PRs #49 a #54).

## Intenção

A sétima magia do mod, com o **Grimório do Espaço**. O autor quer que ela seja **a mais bem trabalhada de todas** em
mecânica, habilidades e efeitos. A sensação é a de **recortar e quebrar o espaço**, de sentir o poder da magia, e ela
tem que ser **versátil e fácil de controlar**.

Inspiração (só ideias; nomes parecidos, não iguais, e nada de arte de outras obras):

- **Langris** (Black Clover): o foco principal. Magia espacial ofensiva que recorta o que toca; orbes roxos que
  apagam; uma explosão que apaga tudo; barreira automática.
- **Wahlberg** (Mashle): cortes em **cubos e quadrados**; cortar o espaço para mudar de posição; cortes em sequência;
  uma entidade gigante que domina uma área, expulsa a magia inimiga e continua mesmo se o mago morrer; um orbe que a
  potencializa para apagar tudo.
- **Finral**: portais de transporte existem, mas **não são o foco**. O teleporte de longa distância é só para pontos
  marcados.

## Metas

- Cinco magias na combat bar, cada uma com toque, Shift e Alt, como as outras.
- Recorte que **apaga blocos com moderação**; os blocos **voltam sozinhos**.
- Um recurso próprio (**Fragmentos de Espaço**) que premia lutar perto e cortar muito.
- Efeitos **desenhados por código** (geometria), com poucas partículas.
- Entrar no sistema existente: `MagicSchool`, `ClientMagicSchool`, config por magia, menu, HUD, altar, Rei Mago,
  Antimagia.

## Não-metas

- Portais em que se vê o outro lado (renderização de "janela"): caro demais; o portal é só visual + teleporte.
- Viagem livre para qualquer lugar: só pontos marcados, com custo e tempo de abertura.
- Modelos prontos em arquivo ou entidades de exibição para os efeitos grandes (caminhos B e C, descartados).

## Antimetas (o que seria falha mesmo funcionando)

- Destruir construções de forma permanente ou duplicar itens.
- Tela poluída de partículas (o autor já reclamou disso na Antimagia).
- Teleporte que vira fuga instantânea de qualquer luta.
- Uma magia que parece "só mais uma" — sem os cubos de vidro se partindo e o vazio roxo, ela perde a identidade.

## Identidade visual

- Os cortes se abrem como **cubos e placas de vidro ciano e branco** que trincam e se partem.
- **Dentro** de cada corte, um **vazio roxo e negro** (o estilo do Langris).
- Tudo em geometria desenhada a cada quadro (como `UnionLayer`, `ClientBolts`, `WorldEffects`); partículas só como
  detalhe.
- Antes de cada modelo ou efeito grande entrar no jogo, o autor recebe uma **prévia em imagem**.

## As cinco magias

Os números são sugestões iniciais (chamadas minhas); todos vão para a `SpatialConfig`.

### 1 — Corte Espacial (Spaces Bout / Langris)
- **Toque:** um corte com a varinha à frente (~5 blocos). Dano que **ignora parte da armadura** (o espaço é cortado,
  não o corpo). **Corta blocos:** uma fenda fina no caminho (poucos blocos), que volta com o tempo.
- **Shift — Corte e passo:** corta o espaço até ~10 blocos à frente e o mago **reaparece do outro lado**, ferindo
  quem estava no caminho. Não atravessa paredes que ele não poderia cortar.
- **Alt — Sequência:** vários cortes seguidos (3; mais com Fragmentos), cada um com um pequeno passo. Gasta
  Fragmentos de Espaço para ir além de 3.

### 2 — Orbes do Arcanjo (Langris)
- **Toque:** uma revoada de orbes roxos (~12) que buscam os inimigos na frente e "mordem" um pedaço de cada um
  (dano por orbe, com recarga).
- **Shift:** os orbes ficam parados em volta do mago por alguns segundos e atacam quem chegar perto.
- **Alt:** todos os orbes num alvo só (dano concentrado).
- Os orbes **não** apagam blocos.

### 3 — Sacrifício do Cubo (Spaces Sacrifice)
- **Toque:** recorta um **cubo** do espaço onde se mira (até 3×3×3 nos blocos): dano pesado em quem está dentro e
  **apaga os blocos** do cubo (que voltam).
- **Shift — Prisão:** o cubo vira uma cela de vidro: o alvo fica preso alguns segundos (não sai, projéteis não
  entram nem saem).
- **Alt:** (chamada minha) cubo maior e mais lento de abrir, gastando Fragmentos.

### 4 — Domínio do Espaço (defesa e utilidade)
- **Toque (liga/desliga):** a **barreira** que apaga projéteis que chegam perto (como a defesa automática). Gasta
  mana por segundo.
- **Shift — Dissipar:** desfaz magias num cubo em volta da mira (~4 blocos): Chrono Stasis e efeitos mágicos ruins
  dos **aliados**; invocações, projéteis e zonas dos **inimigos** (reaproveitando os `negate` de cada magia, como a
  `Negation` faz). Não tira os buffs do próprio aliado.
- **Alt — Levar:** leva o mago **e o alvo na mira** (até ~8 blocos) para um ponto marcado. Chefes não podem ser levados.

### 5 — Terço do Céu (Uranus Inclination) — o golpe máximo
- **Toque:** invoca uma **entidade gigante de vidro e luz** (anéis girando, cubos se montando) parada numa área
  (~12 blocos). Lá dentro, **expulsa a magia inimiga** e apaga projéteis. **Continua existindo mesmo se o mago morrer**
  (dura um tempo fixo, ~30 s). Uma por mago.
- **Shift — Apagar o Mundo (Delete):** o mago manda o orbe da varinha para a entidade, que **apaga tudo** no alcance:
  dano enorme e uma esfera de blocos apagados (que voltam). Só funciona com a entidade de pé; gasta os Fragmentos de
  Espaço (mais fragmentos, mais forte). A entidade some depois.
- Recarga longa.

### Pontos marcados (teleporte de longa distância)
- Chamada minha: até **3 pontos**, salvos no jogador (continuam depois de morrer), só na **mesma dimensão**.
- Marcar e escolher o destino por uma aba no **menu das magias (M)**.
- Abrir o portal para o ponto custa bastante mana e **leva alguns segundos para abrir** (não serve de fuga).
- O Alt do Domínio usa o ponto escolhido.

## Recurso: Fragmentos de Espaço

- A magia usa **mana** como as outras e também gera **Fragmentos de Espaço**.
- Cada corte que acerta solta um cubinho de vidro que **orbita** o mago, até **9**.
- Gastos pela Sequência (Alt 1), o cubo grande (Alt 3) e o **Apagar o Mundo**.
- No HUD: 9 quadradinhos. Somem devagar fora de luta (chamada minha).
- Ficam na memória do servidor (não precisam ir para o save).

## Blocos apagados

- Apagam blocos: o **Corte** (fenda fina), o **Cubo** (até 3×3×3) e o **Apagar o Mundo** (esfera maior).
  Os orbes não apagam.
- Os blocos **voltam depois de ~30 s**, um por um, com um brilho de vidro ciano (o espaço "se costurando").
- Sem itens caindo: o bloco some e volta igual (sem duplicar).
- **Nunca apaga:** blocos com conteúdo (baús, fornalhas...), bedrock e blocos inquebráveis, blocos das estruturas do
  mod, e onde o jogador não poderia quebrar (proteção de spawn e mods de proteção: dispara o evento de quebra e
  respeita o cancelamento).
- Se o servidor fechar com blocos apagados, eles voltam na hora ao salvar/desligar (chamada minha; não pode ficar
  buraco permanente).
- Config: `spatial_erase_blocks` (liga/desliga) e o tempo de volta.
- Implementação: a lógica de guardar e devolver blocos da **Chrono Anastasis** (`TimeArts`) sai para uma classe comum
  (`common/BlockRestore`), usada pelas duas magias.

## Relações com o resto do mod

- **Colisão:** dois feitiços espaciais de magos diferentes que se encontram se anulam com uma explosão (sem quebrar
  blocos).
- **Antimagia:** as espadas e os golpes especiais cortam cortes, cubos, orbes, barreira e a entidade (um `negate` da
  magia espacial, como as outras).
- **Tempo:** o Dissipar desfaz o Chrono Stasis de um aliado.
- **Altar:** o Grimório do Espaço entra na tag `chrono_bubble:grimoires`.
- **Rei Mago:** uma coluna nova com o bônus do Espaço (por exemplo, recarga menor do Corte).

## Abordagens consideradas (para a entidade e os efeitos)

| Caminho | Como | Prós | Contras |
|---|---|---|---|
| **A — Desenhada por código** (escolhido) | Caixas e planos em Java, animados a cada quadro, como a Forma Negra e a Forma União | Anéis girando, cubos se montando e partindo, brilho pulsando; leve; mesmo estilo das outras formas | Mais trabalho para acertar a forma |
| B — Blocos de exibição | Display entities do jogo com vidro e blocos | Rápido de montar | Cara de blocos, anima mal, cada bloco é uma entidade (pesa no servidor e na rede) |
| C — Modelo em arquivo | Modelo gerado por script, como as espadas da Antimagia | Bonito parado | Anima mal, foge do estilo das formas |

O autor escolheu o **caminho A** para a entidade e para os cortes, cubos e orbes.

## Organização no código (no padrão da refatoração)

- `Magic.SPATIAL = "spatial"`; item `spatial_grimoire`.
- Servidor: `SpatialSchool` (no `MagicSchools`), `SpatialMagic` (junta as partes) e uma classe por habilidade:
  `SpatialCut`, `ArchangelOrbs`, `SpaceCube`, `SpatialDominion`, `HeavenThird`, `SpaceFragments`, `SpatialMarks`.
- Comum: `common/BlockRestore`.
- Config: `SpatialConfig` (seção `[spatial]`), montada pelo `Config`.
- Cliente: `ClientMagicSchool` do Espaço (ícones, menu, HUD dos fragmentos) e os renderizadores dos efeitos.
- Contas puras (testáveis com JUnit): por exemplo, dano que ignora armadura, quantos cortes a Sequência dá com N
  fragmentos, a forma do cubo e da esfera de blocos.

## Etapas (um PR cada)

1. Grimório, Fragmentos de Espaço no HUD, combat bar, menu, **Corte Espacial** (os 3 modos) e `BlockRestore`.
2. **Orbes do Arcanjo** e o **Cubo** (corte e prisão).
3. **Domínio do Espaço**: barreira, dissipar, levar o alvo e os pontos marcados.
4. **Terço do Céu** e o **Apagar o Mundo**.
5. Rei Mago, colisão entre feitiços espaciais, Antimagia e os ajustes finais.

## Deixado para quem constrói

- Os números (dano, custos, recargas, alcances): começam como os sugeridos aqui e se ajustam nos testes.
- Os nomes finais em pt-BR e en-US das magias e dos textos do menu (parecidos com as inspirações, não iguais).
- Os ícones da combat bar e a forma exata da entidade (sempre com prévia em imagem para o autor).
