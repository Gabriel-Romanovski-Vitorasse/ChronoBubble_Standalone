# ChronoBubble (Minecraft 26.3 · NeoForge)

Magia de **Tempo independente**, sem o Block Clover. Versão para Minecraft **26.3** com **NeoForge 26.3.0.118**
(Java 25). O ChronoBubble original (addon do Block Clover para 1.16.5) continua no repositório `ChronoBubble_addon`.

> Pronto: mana e Time com HUD · **Chrono Stasis** (soco, esfera e sustentado) com a bolha animada · **Time Steal**
> (soco, esfera e apodrecimento) · **tempo avançado** · **Time Hop** · **zona do tempo** · **Grigora**.
> Próxima etapa: grimório, renascimento e Swallowtail.

## Combat bar

Aperte **R** para ligar o **modo de combate**. Com ele ligado, as teclas **1 a 5** lançam as magias da barra (que
aparece à direita da hotbar) em vez de trocar o item da mão; a roda do mouse continua trocando o item. **R** de novo
desliga.

| Tecla | Magia |
|---|---|
| 1 | Chrono Stasis: soco · Shift: arremessa a esfera · Alt: esfera sustentada |
| 2 | Time Steal: soco · Shift: esfera que drena vida · Alt: apodrece o alvo na mira |
| 3 | Time Hop |
| 4 | Zona do tempo (liga/desliga) |
| 5 | Chrono Stasis Grigora · Alt: sustentado |

- Segurar a tecla do slot mantém o sustentado (Alt + 1 na esfera, Alt + 5 no Grigora).
- A recarga aparece escurecendo o ícone; a zona ligada e o sustentado acendem a borda do slot.
- A posição da barra fica em `combat_bar_position` (`right`, `left` ou `above`), na config do cliente.
- A ordem dos slots fica em `combat_slots`, na config do cliente (`stasis`, `steal`, `hop`, `zone`, `grigora`).
- Cada magia também tem um atalho direto em Controles → ChronoBubble, **sem tecla por padrão**, para quem preferir.

## Como funciona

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
- **Zona do tempo** (slot 4): esfera de 4 blocos em volta de você que para os projéteis de outros (flechas, bolas de fogo,
  tridentes...). Eles ficam presos numa bolhinha e se desfazem em 2 s. Gasta 3 de mana por segundo e desliga sozinha
  sem mana; desligar solta os projéteis presos.
- **Grigora** (slot 5): congela todos num raio de 6 blocos (40 de mana, 60 de Time, recarga de 10 s).
- **Sustentado** (Alt + 1 na esfera, Alt + 5 no Grigora): os alvos ficam congelados enquanto você segura a tecla,
  gastando 5 de mana por segundo por alvo. Soltar a tecla, ficar sem mana ou o alvo se afastar mais de 24 blocos
  solta. O sustentado e o Grigora não avançam o tempo no fim.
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
