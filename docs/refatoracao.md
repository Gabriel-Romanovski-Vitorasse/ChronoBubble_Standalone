# Plano de refatoração (SOLID / Clean Code)

Ponto de partida para a próxima sessão, sem precisar reler o projeto inteiro. O código tem uns 15 mil linhas em 76
arquivos Java e **não tem testes automáticos**: o visual e o cliente só são conferidos no jogo. Por isso a refatoração vai
**em passos pequenos, um PR por passo**. Cada passo precisa compilar e passar no teste do servidor (`./gradlew runServer`
+ RCON, veja abaixo) antes do próximo. O comportamento no jogo não deve mudar.

## Situação atual (onde dói)

- **Classes gigantes, muitas responsabilidades:** `LightMagic` (1384 linhas), `StarMagic` (1136), `Config` (588),
  `AntimagicMagic` (534), `LightningArts` (534). Cada uma mistura regras, recargas, custos, partículas, sons, mensagens e
  rede.
- **Despacho por `if`:** `Payloads.onCast` decide a magia com uma cadeia de `if (TimeMagic.light(p)) ... else if`. O mesmo
  padrão aparece no cliente (`CombatBar.icon/slots`, `SpellsScreen`, `GrimoireRenderer`, HUD em `ChronoBubbleClient`). Para
  cada magia nova é preciso mexer em todos esses lugares (fere o princípio aberto/fechado).
- **Código repetido:** cada magia tem o seu `READY` (recarga), `pay(...)`, `bar(...)` (mensagem), `ally(...)`,
  `canHurt(...)` e `sound(...)`, quase iguais.
- **Estado estático global:** mapas `static` por UUID em quase todas as classes (`FORMS`, `BELLS`, `STARS`, `DRAWS`...), com
  `forget`/`clear` chamados à mão em `ServerEvents`.
- **`TimeData.charge`** guarda duas coisas: a Carga (relâmpago) e a Energia Negra (antimagia). Já deu bug: o máximo
  cortava em 100 (corrigido em `TimeMagic.set`).
- **`ChronoBubbleClient`** registra tudo (renderizadores, camadas, payloads, HUD) num arquivo só.

## Passos (cada um vira um PR)

1. **Utilitários comuns** (sem mudar comportamento): `Cooldowns` (substitui os `READY`), `Messages.bar`, `Combat.ally` /
   `Combat.canHurt`, `Fx.sound`/`Fx.particles`. Trocar as cópias, uma magia por vez.
2. **Interface `MagicSchool`**: `id()`, `onCast(player, spell, mode)`, `onRelease`, `tick(server)`, `forget(uuid)`,
   `clear()`, `sendState(viewer, target)`, `resource()` (mana/Time/Carga/Radiância/Brilho/Energia). Um registro
   `MagicSchools` substitui os `if` de `Payloads.onCast` e as chamadas à mão em `ServerEvents`.
3. **Lado do cliente da mesma interface** (`ClientMagicSchool`): ícones da combat bar, entradas do menu, linha do HUD e
   livro do grimório. `CombatBar`, `SpellsScreen`, `GrimoireRenderer` e o HUD passam a perguntar à magia, sem `if`.
4. **Quebrar as classes gigantes** em uma classe por habilidade, no modelo do que já existe na Antimagia (`AntimagicArts`,
   `Negation`, `AntimagicSwordItem`):
   - `LightMagic` → sino, pilar, Forma de Luz, katana e bainha, espadas do julgamento, cura;
   - `StarMagic` → estrela, constelação/órbita, quartis (lança, chicote, escudo), jardim;
   - `LightningArts` → raios teleguiados, céu, esferas, salim, nadaras.
5. **Recurso separado da Carga:** `TimeData` ganha o campo `blackEnergy` (com migração do valor salvo), para nunca mais
   misturar os dois máximos.
6. **Config por magia:** `Config` (588 linhas) vira classes por seção (`TimeConfig`, `LightConfig`...), cada uma com os seus
   valores; `Config` só junta as seções.
7. **Cliente organizado:** `ChronoBubbleClient` dividido em `ClientRenderers`, `ClientLayers`, `ClientPayloads` e `Hud`.
8. **Testes** (JUnit) das partes sem Minecraft: custos e recargas, dano contra demônios e combos, conversões dos geradores
   Python (os scripts em `tools/` também podem ganhar testes com `pytest`).

Ordem sugerida: 1 → 2 → 3 → 5 → 4 (uma magia por PR) → 6 → 7 → 8.

## Situação (dez/2026)

Todos os passos feitos no PR da refatoração (`claude/refactor`):

| Passo | Resultado |
|---|---|
| 1 | `common/`: `Cooldowns`, `Messages`, `Combat`, `Fx` |
| 2 | `MagicSchool` + `MagicSchools` (6 magias); `Payloads` e `ServerEvents` só delegam |
| 3 | `ClientMagicSchool` + `ClientMagicSchools`; `Hud` com as funções da barra |
| 4 | `LightMagic` 1384 → 275 linhas, `StarMagic` 1136 → 328, `LightningArts` 534 → 103 (uma classe por habilidade) |
| 5 | `TimeData.blackEnergy` com migração de `charge` |
| 6 | `Config` 588 → 72 linhas: `CoreConfig`, `TimeConfig`, `LightningConfig`, `TransmutationConfig`, `LightConfig`, `StarConfig`, `AntimagicConfig` (mesmas chaves, mesma ordem no arquivo) |
| 7 | `ChronoBubbleClient` 368 → 168 linhas: `ClientRenderers`, `ClientPayloads`, `WorldEffects`, `Hud.render` |
| 8 | Testes novos (28 no total): `AntimagicRules` (combo, demônios, energia), `Cooldowns`, `SaveMigration` (saves antigos do `TimeData`) |

Falta (opcional): `pytest` para os geradores em `tools/`.

## Como testar cada passo

- `./gradlew build` sem erros.
- Servidor de teste com RCON: em `run/server.properties`, `enable-rcon=true` e `rcon.password=teste123` (voltar ao normal
  depois; o arquivo não vai para o git). Rodar `./gradlew runServer` em segundo plano e mandar comandos com um script de
  RCON (por exemplo `summon`, `data get`, `/chronobubble awaken <magia>`), conferindo o resultado.
- No jogo (pelo autor): lançar cada magia da área mexida e conferir HUD, combat bar e menu.

## O que não mexer

- Nomes de itens, entidades, payloads, chaves de config e de tradução: mudar quebra mundos e configs salvos.
- Os geradores em `tools/` só se o passo pedir (eles gravam modelos e texturas que já foram aprovados).
