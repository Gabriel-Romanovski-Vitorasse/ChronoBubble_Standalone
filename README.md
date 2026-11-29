# ChronoBubble (Minecraft 26.3 · NeoForge)

Magia de **Tempo independente**, sem o Block Clover. Versão para Minecraft **26.3** com **NeoForge 26.3.0.118**
(Java 25). O ChronoBubble original (addon do Block Clover para 1.16.5) continua no repositório `ChronoBubble_addon`.

> Etapa 1 (esta): mana e Time próprios com HUD, e o **Chrono Stasis** (soco e esfera arremessada) com a bolha de
> numerais romanos, a entrada animada, as ondas nos golpes e a quebra em cacos.
> Próximas etapas: Time Steal, apodrecimento e tempo avançado · Time Hop, zona, Grigora e sustentado · grimório,
> renascimento e Swallowtail.

## Como funciona

- **Mana e Time:** cada jogador tem mana (máx. 100, recupera 2/s) e Time (máx. 1000, +1 por segundo). As barras
  aparecem no canto da tela. Ficam salvos e passam para o próximo corpo ao morrer.
- **Chrono Stasis** (tecla **Z**, troque em Controles → ChronoBubble):
  - **Z:** arma o soco por 5 s; o próximo golpe congela o alvo (15 de mana, 20 de Time).
  - **Shift + Z:** arremessa a esfera de Chrono Stasis, que congela quem acertar (15 de mana, 20 de Time, recarga de 3 s).
- **Congelado:** o alvo para no lugar (não anda, não pula, não cai) por 5 s; mobs ficam sem IA enquanto durar.
- **A bolha:** nasce com um clarão e os anéis entram girando; cada golpe no alvo congelado faz uma onda saindo do
  ponto atingido; no fim, ela se parte em cacos que voam e somem.

## Configuração

- `chrono_bubble-synced.toml` (regras, iguais para todos): mana, Time, custos, duração, recarga.
- `config/chrono_bubble-client.toml` (só visual): entrada, ondas, quebra, segundo anel, tamanho da bolha, HUD.

## Compilar

Precisa do **Java 25**.

```bash
./gradlew build
```

O `.jar` fica em `build/libs/`.

## Créditos

Inspirado na magia de Tempo de *Black Clover*. Sem personagens, áudio nem arte da obra. Licença MIT.
