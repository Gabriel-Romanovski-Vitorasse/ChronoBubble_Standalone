# ChronoBubble (Minecraft 26.3 · NeoForge)

Magia de **Tempo independente**, sem o Block Clover. Versão para Minecraft **26.3** com **NeoForge 26.3.0.118**
(Java 25). O ChronoBubble original (addon do Block Clover para 1.16.5) continua no repositório `ChronoBubble_addon`.

> Pronto: mana e Time com HUD · **Chrono Stasis** (soco e esfera) com a bolha animada · **Time Steal** (soco,
> esfera e apodrecimento) · **tempo avançado** no fim do congelamento.
> Próximas etapas: Time Hop, zona, Grigora e sustentado · grimório, renascimento e Swallowtail.

## Como funciona

- **Mana e Time:** cada jogador tem mana (máx. 100, recupera 2/s) e Time (máx. 1000, +1 por segundo). As barras
  aparecem no canto da tela. Ficam salvos e passam para o próximo corpo ao morrer.
- **Chrono Stasis** (tecla **Z**, troque em Controles → ChronoBubble):
  - **Z:** arma o soco por 5 s; o próximo golpe congela o alvo (15 de mana, 20 de Time).
  - **Shift + Z:** arremessa a esfera de Chrono Stasis, que congela quem acertar (15 de mana, 20 de Time, recarga de 3 s).
- **Time Steal** (tecla **X**):
  - **X:** arma o soco por 5 s; o próximo golpe causa 4 de dano extra e rende 15 de Time (10 de mana).
  - **Shift + X:** arremessa a esfera do Time Steal, que drena metade da vida do alvo (máx. 10) e cada ponto vale
    2 de Time (15 de mana, recarga de 3 s).
  - **Alt + X:** o alvo na mira (até 6 blocos) apodrece por 3 s: cinzas, fumaça e lentidão; leva 8 de dano e você
    ganha 20 de Time aos poucos (20 de mana, recarga de 5 s).
- **Tempo avançado:** quando o Chrono Stasis acaba sozinho, quem congelou paga 3 de Time por ponto de vida do alvo.
  Se o Time cobre a vida toda, o alvo vira pó; se não, leva o dano que o Time pagou. Chefes (Wither, Ender Dragon) só
  levam até 20% da vida máxima e nunca morrem por isso. Tirar o efeito antes (leite) não avança o tempo.
- **Congelado:** o alvo para no lugar (não anda, não pula, não cai) por 5 s; mobs ficam sem IA enquanto durar.
- **A bolha:** nasce com um clarão e os anéis entram girando; cada golpe no alvo congelado faz uma onda saindo do
  ponto atingido; no fim, ela se parte em cacos que voam e somem.

## Configuração

- `chrono_bubble-synced.toml` (regras, iguais para todos): mana, Time, custos, duração, recarga.
- `config/chrono_bubble-client.toml` (só visual): entrada, ondas, quebra, segundo anel, tamanho da bolha, HUD.

## Compilar

Precisa do **Java 25**. Se ele não estiver instalado, o Gradle baixa sozinho na primeira compilação (plugin
`foojay-resolver-convention`).

```bash
./gradlew build
```

O `.jar` fica em `build/libs/`.

## Créditos

Inspirado na magia de Tempo de *Black Clover*. Sem personagens, áudio nem arte da obra. Licença MIT.
