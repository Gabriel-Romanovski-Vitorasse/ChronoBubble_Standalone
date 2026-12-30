# Relâmpago, o visual (2.6.7)

**Objetivo:** todo o Relâmpago desenhado por código, como na prévia aprovada (`tools/previews/lightning_visual_267_preview.py`), sem partículas do jogo.
**Spec:** `docs/superpowers/specs/2026-12-26-relampago-revisao-design.md`, parte 3.

- [x] `LightningTimeline` (pura, com teste): posição dos círculos da Nadaras, quando cada um atira e acende, tamanhos das esferas, duração do raio e da queimadura. Servidor e cliente usam a mesma.
- [x] `Payloads.LightningFx(kind, id, a, b, size, ticks)`, protocolo 33. O que dura (Salim, Nadaras, Eletrizado) é reenviado em poucos ticks e some sozinho: cancelar, trocar de dimensão ou chegar depois não deixa nada preso na tela.
- [x] `ClientLightningFx` (peças e raios) e `ClientLightningScenes` (cada golpe); `ClientBolts` fica só com o raio negro da Antimagia.
- [x] Servidor: trocar cada partícula por um efeito; dano, custo e tempo não mudam.
- [x] Primeira pessoa: Salim e anéis baixos e transparentes; o que passa colado na câmera some.
- [x] Conferir: testes, cenário do servidor com os mesmos números da 2.6.6, fotos no jogo.
