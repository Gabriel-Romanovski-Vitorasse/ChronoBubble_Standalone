# Mana Method do Relâmpago (2.6.8) — plano

**Objetivo:** o círculo de runas (V) amplia as cinco magias do Relâmpago.
**Spec:** `docs/superpowers/specs/2026-12-26-relampago-revisao-design.md`, parte 4.
**Como:** as contas ficam na `LightningAmp` (pura); `LightningMagic.pay` passa a cobrar a parte do mago e devolver o estágio
(-1 = não deu para pagar); cada golpe guarda o estágio com que saiu. Nada quebra blocos.

## Decisões que a spec deixou em aberto

- **Saltos da Descarga:** os do círculo valem em qualquer alvo; no eletrizado somam aos 2 de sempre.
- **Raios a mais da Tenjolia:** cada um vai para outro inimigo perto do alvo (8 blocos); sem outro, vão para o mesmo alvo.
- **Passos a mais:** repetem o mesmo modo (toque, Shift ou Alt), cada um até 2 s depois do anterior (`double_window_ticks`).
- **Ricochetes do Keraunos:** um a cada 5 ticks, no inimigo mais perto ainda não ferido (10 blocos, com visão); só onde há
  chão para parar. Sem inimigo ou sem chão, acaba ali.
- **Manto e Campo** não têm custo de lançar: o círculo se gasta ao ligar, nunca ao desligar.
- **Tempestade sustentada:** ganha só a área; os raios já não têm fim.

## Tarefas

- [x] 1. `LightningAmp` e `ManaMethodRules.chargeCost`, com `LightningAmpTest` falhando antes.
- [x] 2. Lugar rico pela chuva (`MagicSchool.naturalMana`) e `LightningSchool.usesManaMethod`.
- [x] 3. `pay` com estágio e os golpes: Descarga, Tenjolia, Astrauza, Passo, Keraunos, orbes, Salim, Tempestade, Nadaras.
- [x] 4. Manto e Campo guardam o estágio; `Aura` leva o estágio para o desenho do Campo (protocolo 34).
- [x] 5. Menu dos feitiços, textos (pt/en), README, CHANGELOG.
- [x] 6. Conferir: testes, cenário no servidor com cada linha da tabela nos estágios 0 a 3, custos, chuva, círculo que não se
  gasta quando a magia não sai, Antimagia no meio dos ricochetes; fotos do Campo maior e do Keraunos com ricochete.
