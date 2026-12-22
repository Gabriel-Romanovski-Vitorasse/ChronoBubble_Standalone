# Masmorra Arcana, etapa D: o Arquivista

O último Arquivista vive na Biblioteca da Ordem. Ele orienta a masmorra, compra Cristais do Vazio e lê os Fragmentos.
Falas em `docs/dungeon_lore.md`. Prévias: `tools/models/make_archivist.py` e `tools/previews/archivist_screen_preview.py`.

## Ele no mundo
- Fica diante do atril da Biblioteca da Ordem, olha para quem chega perto, e os três livros giram em volta dele.
- Não anda, não luta, não morre e não é empurrado, transformado, preso nem levado por magia. Os mobs o ignoram.
- Não é salvo no mundo: aparece quando alguém entra na biblioteca, um por masmorra. **Vale para as masmorras da 2.5.5 em
  diante, já geradas.** Continua lá depois do chefe. Um ovo de spawn no criativo cria um avulso, só com trocas e leitura.

## Conversa (clique com o botão direito)
- Primeira vez: as três falas de apresentação. Depois, a dica do que falta **naquela masmorra**.
- Lista do caminho: as três pedras (falta, com você, no pedestal), o Cavaleiro e o cofre.
- Duas perguntas: "Quem é você?" e "E o Cavaleiro?". A resposta da segunda muda depois da vitória.
- Uma fala própria para quem usa o Grimório Negro e outra para quem já leu as cinco páginas; preparam a etapa E.

## Trocas (sem limite)

| Dá | Recebe |
|---|---|
| 2 Cristais do Vazio | Poção de Mana: +100 de mana, recarga de 10 s; não serve para a Antimagia |
| 4 Cristais do Vazio | Livro encantado de nível 30, sorteado |
| 8 Cristais do Vazio | Mapa para outra Masmorra Arcana; se não achar nenhuma, não cobra |
| 1 página repetida | 3 Cristais do Vazio |

## Fragmentos
- 1 Fragmento Ilegível + 1 Cristal viram uma página do Grimório Negro (I a V), um item com o texto do diário.
- **A leitura nunca repete enquanto faltar página.** Com as cinco lidas, vem uma que não esteja no inventário, para
  recuperar uma perdida; se todas estiverem, vem uma repetida.
- "Páginas lidas" fica salvo no jogador, mesmo depois de morrer, e o texto pode ser relido na tela.
- "Repetida" é ter duas ou mais iguais no inventário: a única cópia nunca é vendida.
- Juntar as cinco ainda não desperta nada: o contrato é a etapa E.

## Como fazer
- **Escolhido: tela própria.** O servidor manda o estado, o cliente só pede uma ação, e o servidor confere tudo de novo
  (distância, itens e preço).
- Descartado: a tela de troca do aldeão. É menos trabalho, mas não mostra a conversa, o caminho nem as páginas.
- Config `[archivist]`: preços, mana da poção e distância de busca do mapa.
- Contas puras com testes: qual dica mostrar, qual página sai, o que é repetida e o que cada troca cobra.

## Fora desta etapa
Contrato com o demônio e desabamento (E).
