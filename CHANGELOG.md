# Changelog

## 2.0.0 (não lançado)

- Primeira versão para Minecraft 26.3 (NeoForge 26.3.0.118), independente do Block Clover.
- Mana e Time próprios (salvos no jogador, copiados ao morrer, sincronizados só com ele) e HUD com as duas barras.
- Chrono Stasis: soco armado (Z) e esfera arremessada (Shift + Z); efeito que para o alvo no lugar e desliga a IA dos
  mobs enquanto dura; sons de início e fim.
- Time Steal (X): soco que rende Time, esfera que drena vida e vira Time (Shift) e apodrecimento do alvo na mira com
  dano e Time em pulsos (Alt).
- A combat bar fica à direita da hotbar (antes ficava em cima dos avisos da barra de ação); opção
  `combat_bar_position` (`right`, `left`, `above`).
- **Combat bar:** a tecla R liga o modo de combate, em que as teclas 1 a 5 lançam as magias dos slots (com Shift e
  Alt, e segurando para o sustentado) em vez de trocar o item; barra acima da hotbar com ícones, números e recarga.
  Ordem configurável (`combat_slots`). Os atalhos diretos Z, X, C, V e G continuam existindo, mas sem tecla por
  padrão. Protocolo de rede 4.
- Time Hop (C) com bolha-fantasma que se parte; zona do tempo (V) que para e desfaz projéteis; Grigora (G); Chrono
  Stasis sustentado (Alt + Z na esfera, Alt + G). Protocolo de rede 3.
- Tempo avançado no fim do Chrono Stasis (regra `AgingRule` da versão 1.16.5, com testes).
- Bolha de numerais romanos com fresnel, entrada animada, ondas nos golpes e quebra em cacos (as mesmas contas da
  versão 1.16.5, em `BubbleFx`, com testes).
