# Plano: etapa D, o Arquivista

Spec: `docs/superpowers/specs/2026-12-22-masmorra-etapa-d-design.md`.

1. `ArchivistRules` (puro, testes antes): dica, página sorteada, página repetida.
2. Itens: página do Grimório Negro (componente `page`), Poção de Mana. Dados salvos no jogador: páginas lidas e "já conversou".
3. `Archivist` (entidade) e visita pela `DungeonGuard`; `Archive`: estado da masmorra, trocas e leitura no servidor.
4. Pacotes `ArchivistState` (servidor → cliente) e `ArchivistAction` (cliente → servidor).
5. Modelo exportado, desenho e tela.
6. Verificação em servidor, documentação e versão 2.5.7.

## Review Focus
1. Nenhuma troca cobra sem entregar, entrega sem cobrar, duplica item ou aceita pedido forjado (distância, item, ação).
2. Nunca dois Arquivistas na mesma biblioteca; ele volta se sumir e não sai do lugar.
3. Nenhuma magia do mod o mata, move, transforma ou prende.
4. A busca do mapa não trava o servidor quando repetida.
5. Páginas lidas sobrevivem a morte e reinício; uma cópia única nunca é vendida.
6. Cliente: tela fecha se ele sumir; nada de cliente alcançado no servidor dedicado.
