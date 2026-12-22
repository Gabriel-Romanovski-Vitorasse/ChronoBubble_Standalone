# Masmorra Arcana, etapa B — selos, Chave Arcana e cofre

Data: 2026-12-22 · Status: **proposta, esperando a aprovação do autor**. Textos e história: `docs/dungeon_lore.md`.

## Problema
Hoje todas as salas dos lados são sorteadas: uma masmorra pode nascer sem biblioteca, sem cofre ou sem as salas dos
guardiões, e o selo nunca abriria. O Mago Renegado também não aparece em sala nenhuma.

## Planta
Dois cruzamentos colados no caminho principal, com quatro salas garantidas:

entrada → corredor → **cruzamento 1** (Sentinela a leste, Espectro a oeste) → **cruzamento 2** (Mago a leste, Biblioteca
da Ordem a oeste, com o cofre atrás dela) → corredor → selos → chefe.

As câmaras têm uma segunda porta, que leva às salas sorteadas de hoje (menos o cofre, que passa a ser só o garantido).
Só vale para masmorras geradas depois da atualização. O fundo da arena fica a 112 blocos do centro da entrada
(limite da estrutura: 116), por isso não há corredor entre os cruzamentos.

## Guardiões
- A **Runa do Guardião**, no chão, invoca o guardião quando um jogador (fora do criativo/espectador) chega a 6 blocos.
- É o mob que já existe, com nome próprio, barra de vida e 3x a vida: Sentinela 120, Espectro 48, Mago 90.
- Derrotado, larga a Pedra de Selo da sua cor (sempre). A runa apaga e volta em 20 minutos, para que outro jogador
  também consiga a pedra e uma pedra perdida não trave a masmorra. Se o guardião sumir sem morrer, a runa reacende.

## Selos
- Três pedestais; clique direito com a pedra certa a encaixa. Pedra errada: mensagem, nada é gasto.
- Com as três, a **Parede Selada** se desfaz de vez e as pedras são gastas ("O selo cede. O cavaleiro acorda.").
- Fechar a arena durante a luta fica para a etapa C, com o chefe.

## Chave Arcana e cofre
- Quatro **Estantes da Ordem** (um olho entre os livros). Uma tem a chave, sorteada em cada masmorra; as outras mordem
  (2 de dano). Revistada, a estante fica vazia; todas voltam em 20 minutos.
- A chave guarda de qual masmorra é e só abre a **Porta Arcana** dela. É gasta, e a porta some de vez.
- Baús do cofre com tabela própria: Cristais do Vazio, Fragmento Ilegível (chance), diamantes, livros encantados,
  garrafas de experiência. Os cristais e fragmentos ganham uso na etapa D, com o Arquivista.

## Proteção contra atalho
Parede Selada, Porta Arcana, pedestais, runas e estantes não quebram. Dentro das salas do cofre, dos selos e da arena,
jogador fora do criativo não quebra nem coloca blocos, e explosões não quebram; a Magia Espacial já não apaga a masmorra.

## Fora desta etapa
Chefe (C), Arquivista e trocas (D), desabamento e contrato (E).
