# Relâmpago, a luta (2.6.6)

**Goal:** todo golpe do Relâmpago conta, acerta só quem deve, e o Eletrizado liga um golpe ao outro.
**Spec:** `docs/superpowers/specs/2026-12-26-relampago-revisao-design.md`, partes 1 e 2.
**Architecture:** `LightningMagic.shock` é o único lugar que fere: confere quem pode ser ferido e zera a espera entre golpes.
`LightningStatic` (novo) guarda a marca com o `CrackBook` que já existe e responde "está eletrizado?" (marca ou molhado).
As contas ficam em `LightningRules` (pura, novo). `Combat.enemy` passa a ser o critério comum de inimigo.

## Global Constraints
- Nenhuma tecla nova, protocolo continua 32, versão 2.6.6. Os desenhos são os que já existem; o visual novo é a 2.6.7.
- Eletrizado: 80 ticks, por mago. Descarga: 2 saltos, 5 blocos, metade do dano. Astrauza: 4 blocos, 1,5x só no alvo dela,
  sem perseguir jogadores. Passo com Alt e Keraunos: 20 ticks por eletrizado atravessado, até 60.
- Nadaras: 3 de dano, na opção nova `nadaras_bolt_damage`.
- Tudo o que é número fica na `LightningConfig`. Textos em pt e en.

## Review Focus
1. Clicar sem parar com o Manto: o choque só sai quando o golpe da mão também conta; senão seriam 3 de dano por clique.
2. Chuva deixa todos eletrizados: a Descarga salta e a Astrauza persegue, mas nunca para aldeões, animais ou bichos seus.
3. Alvo que morre ou some entre o aviso e o raio da Astrauza: o raio cai no lugar mirado.
4. Mago que troca de dimensão com um raio ou orbe no ar: o golpe acontece no mundo do golpe, não no dele.
5. Passo bloqueado: não gasta mana, Carga, recarga nem a janela do segundo dash.

## Tarefas

- [ ] **1. Contas e marca.** Criar `LightningRules` e `LightningRulesTest`; em `CrackBook`, `boolean has(K owner, K target, long now)`.
  - `dashCooldown(int base, int charged, int perTarget, int max)`: (60, 0, 20, 60) = 60; (60, 2, 20, 60) = 20; (100, 9, 20, 60) = 40; (30, 3, 20, 60) = 0.
  - `punchCounts(int damageCooldown)`: 0 e 10 sim; 11 e 20 não.
  - `has` não gasta a marca, é falso para outro mago e falso no tick em que ela acaba.
- [ ] **2. Cenário de antes.** `TempCheckM` (só no scratchpad) mede na versão atual: rajada, Tempestade, Nadaras, soco do
  Manto com espada, bicho próprio, aldeão no Campo, Passo contra a parede e Nadaras com Antimagia e troca de magia. Os
  números ficam guardados para comparar.
- [ ] **3. Consertos.** `shock` (espera zerada, `Combat.canHurt`, mundo do alvo), soco do Manto, `Combat.enemy(ServerPlayer, LivingEntity)`
  no Campo, na Tempestade e na Nadaras, caminho conferido antes de `pay` no Passo e no Keraunos, Nadaras em `negate`,
  `interrupt` e `forget`, chefes sem empurrão nem puxão. Rodar o cenário de novo.
- [ ] **4. Eletrizado.** `LightningStatic.charge/charged/tick/negate/forget/clear`; quem deixa (Tenjolia, orbes pequenos, Campo) e quem
  aproveita (Descarga, Astrauza, Passo com Alt, Keraunos, Salim, Tempestade, Nadaras). Um raio curto no corpo do alvo mostra
  a marca. O Salim vira no máximo 6 graus por tick, para um eletrizado a até 12 blocos e à frente dele.
- [ ] **5. Cenário de depois.** Cada linha da tabela do Eletrizado, seco e na chuva, e os cinco pontos do Review Focus.
- [ ] **6. Fechamento.** Menu (M), config, README, CHANGELOG, versão, `clean build`, revisão do diff inteiro e PR.
