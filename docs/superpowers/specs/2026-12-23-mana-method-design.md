# Mana Method — design

Data: 2026-12-23 · Status: feito na 2.6.4 e na 2.6.5; design aprovado pelo autor, que pediu a **mana natural** no centro da técnica; esta versão
traz essa correção e a prévia do visual.

## Intenção

Na obra, o Mana Method escreve runas com a mana do ambiente ("cresça", "persiga o alvo") e as junta num círculo; quanto
maior o círculo, mais forte a magia. O autor pediu isso para levar a Magia Espacial além do normal, com o Sacrifício do
Cubo chegando a **512 blocos de volume**. Não há varinha: o autor preferiu só o Mana Method.

## Metas

- A força vem da **mana natural** do lugar, não da reserva do mago.
- Um momento marcante: o círculo de runas crescendo em volta do mago, desenhado por código.
- Ampliar as cinco magias espaciais. O Sacrifício do Cubo chega a 512 no círculo máximo.
- Ampliar custa tempo e risco, para a versão normal continuar útil.
- Uma base que depois sirva para as outras magias.

## Não-metas

- Varinha ou outro item. Runas escolhidas no menu. Outras magias agora. Mana natural que se esgota no lugar.

## Antimetas

- Virar obrigatório: ninguém deve sentir que lançar sem círculo é errado.
- Matar sem aviso. Mudar o que já existe para quem não usa a tecla. Destruir construções de verdade.

## Caminhos

1. **Tecla própria (escolhido pelo autor):** segura, o círculo cresce, e a próxima magia sai ampliada. Vale para toque,
   Shift e Alt, e nada do que existe muda. Custa uma tecla a mais.
2. **Segurar a própria magia:** sem tecla nova, mas o toque normal só sairia ao soltar e atrapalharia as magias que ligam
   e desligam.
3. **Runas no menu:** mais variedade, mas vira um bônus fixo, sem o momento do círculo. Pode entrar depois.

## Como funciona

- **Tecla:** segurar **V** (livre no jogo; muda em Controles). Só para quem despertou a Magia Espacial.
- **Estágios:** 1 com 1 s, 2 com 2 s, 3 com 3,5 s. Enquanto escreve, o mago anda 40% mais devagar.
- **Risco:** levar dano enquanto escreve quebra o círculo. Dano que a barreira segurou por inteiro não conta.
- **Soltar:** o círculo pronto acompanha o mago por 6 s. A próxima magia espacial sai ampliada e gasta o círculo. Também
  dá para lançar sem soltar a tecla. Soltar antes do estágio 1 não gasta nada.
- **Custo:** a mana natural paga parte da magia (abaixo). Depois de usar, o Mana Method recarrega por 8,
  14 ou 20 s, conforme o estágio. Se o círculo quebrar ou vencer, a recarga é de 5 s.
- **Se a magia não sair** (sem mana, sem Fragmentos, em recarga, sem alvo), o círculo continua.
- **Perde o círculo quem** morre, troca de magia ou de dimensão, sai do jogo ou é atingido pela Antimagia.

## Mana natural

- **Escrever o círculo não gasta a mana do mago.** Ela sai da terra e das plantas em volta: fios de luz que viram runas.
- **Ela também paga a magia ampliada:** no estágio 1 o mago paga 2/3 da mana, no 2 paga 1/3 e no 3 não paga nada.
  Fragmentos de Espaço, recargas e o gasto por segundo da barreira continuam por conta dele.
- **O lugar importa** (pelo bioma; a lista fica em tags e pode ser mudada por datapack):

| Lugar | Exemplos | Tempo para escrever | Estágio máximo |
|---|---|---|---|
| Rico | florestas, selva, taiga, pântano, oceanos, caverna exuberante, campo de cogumelos | 25% mais rápido (3 em 2,6 s) | 3 |
| Comum | planícies, montanhas, rios, cavernas, Torre e Masmorra | normal (3 em 3,5 s) | 3 |
| Pobre | deserto, mesa, Nether, End, Escuridão Profunda | 50% mais lento (2 em 3 s) | 2 |

- O indicador perto da mira mostra se o lugar é rico, comum ou pobre.
- Na obra a técnica é limitada aos atributos da natureza, com a Magia Espacial citada como exceção na versão em inglês da
  wiki; por isso o mago do Espaço pode usá-la aqui.

## O que cada magia ganha (estágio 1 / 2 / 3)

| Magia | Normal | Com o círculo |
|---|---|---|
| **Corte** (1) | alcance 6,25, dano 11 | alcance 8 / 10 / 12, dano 12 / 14 / 16 |
| **Corte e passo** (Shift 1) | até 10 blocos | até 13 / 16 / 20 |
| **Sequência** (Alt 1) | 3 cortes, mais os Fragmentos | 1 / 2 / 3 cortes a mais |
| **Orbes** (2, Shift, Alt) | 12 orbes | 15 / 18 / 22 orbes |
| **Poliedro** (3) | 3×3×15 = 135 blocos, dano 16 | 4×4×16 = 256 / 4×4×24 = 384 / **4×4×32 = 512**, dano 18 / 20 / 23 |
| **Prisão** (Shift 3) | um alvo, 4 s | prende também 1 / 2 / 3 inimigos perto dele (até 5 blocos), cada um na sua cela |
| **Cubo grande** (Alt 3) | 5×5×5 = 125 blocos, dano 18 | 6×6×6 = 216 / 7×7×7 = 343 / **8×8×8 = 512**, dano 20 / 22 / 25 |
| **Barreira** (4) | raio 3, segura 10 de dano | raio 3,5 / 4 / 5, segura 13 / 16 / 20, até desligar |
| **Dissipar** (Shift 4) | cubo de 8 | cubo de 10 / 12 / 16 |
| **Levar** (Alt 4) | abre em 3 s | abre em 2,5 / 2 / 1,5 s |
| **Terço do Céu** (5) | área de 12, soco a cada 2 s | área de 14 / 16 / 18, soco a cada 1,8 / 1,6 / 1,4 s |
| **Apagar o Mundo** (Shift 5) | raio 3 a 7 | 1 / 2 / 3 de raio a mais, com o mesmo dano |
| **Chamar** (Alt 5) | — | não muda e não gasta o círculo |

Desligar a barreira também não gasta o círculo.

## Equilíbrio e segurança

- **512 é teto de blocos apagados** no poliedro e no cubo, mesmo inclinado. O Apagar o Mundo mantém o limite próprio dele.
- A tensão antes do estalo do poliedro e do cubo cresce 3 ticks por estágio, para dar tempo de sair.
- Continua sem apagar baús, blocos protegidos, a Torre e a Masmorra. Os blocos voltam sozinhos, como hoje.
- Os ganhos partem dos valores da config: quem mudou o dano do poliedro recebe a ampliação em cima do valor dele. As
  medidas do poliedro e do cubo com círculo são fixas; se a config já for maior, vale a maior.
- Contra chefes vale o que já vale hoje: não são presos nem levados.

## Visual

- Referências do autor: runas soltas, grossas e curvas, de contorno aceso, sem linhas de anel. Os desenhos são nossos.
- **Escrevendo**, as runas são douradas com contorno âmbar (a mana natural). Estágio 1: círculo na frente das mãos; 2: faixa
  em volta do corpo; 3: matriz gigante no chão, com runas grandes em pé em volta.
- **Pronto**, elas tomam a cor do Espaço (branco com contorno roxo) e ficam nas mãos e nos pés do mago.
- Em primeira pessoa, o círculo das mãos fica baixo e a faixa some perto da câmera, para não tapar a mira.
- Ao lançar, as runas voam para a magia. Ao quebrar, elas se espalham e se apagam.
- Outros jogadores veem o círculo e o estágio: é o aviso. Um indicador pequeno perto da mira mostra o estágio e a recarga.
- Prévia: `tools/previews/mana_method_preview.py`.

## Partes

- `ManaMethodRules` (pura, testada): estágio por tempo, recarga, validade e as medidas e danos de cada magia.
- `ManaCircles` (servidor): quem está escrevendo ou com o círculo pronto; quebra, vence, gasta. Não conhece a Magia
  Espacial: cada escola diz se aceita o Mana Method, e só a Espacial aceita por enquanto.
- `NaturalMana` (servidor): lê o bioma pelas tags e diz se o lugar é rico, comum ou pobre.
- As classes da Magia Espacial perguntam o estágio e só gastam o círculo quando a magia saiu.
- Cliente: tecla, desenho do círculo e indicador. Pacotes novos, então o protocolo sobe.
- Config `[mana_method]`: ligar ou não, tempos, lentidão, validade e recargas.
- Menu de magias, README e CHANGELOG com os números novos.

## Etapas

1. **2.6.4:** o círculo completo (tecla, estágios, visual, risco, recarga) e o **Sacrifício do Cubo** inteiro.
2. **2.6.5:** Corte, Orbes, Domínio e Terço do Céu.

Assim o autor sente o ritmo do círculo antes de ele valer para tudo.

## Como vou conferir

- **Contas com teste antes:** estágios, recargas, volumes (216, 343, 512; 256, 384, 512) e o teto de 512.
- **Servidor com jogador simulado:** quebrar com dano, vencer, magia que não saiu, blocos apagados e devolvidos, Antimagia.
- **Dentro do Minecraft:** fotos do círculo e do cubo de 8×8×8, com a magia de verdade.
- **Pelo autor:** ritmo, equilíbrio e desempenho.
