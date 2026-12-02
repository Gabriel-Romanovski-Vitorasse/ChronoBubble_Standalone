"""Páginas do Grimório do Tempo (cilindro em redemoinho).

  textures/effect/grimoire_pages.png       página lisa (u = do centro para a borda, v = de cima para baixo)
  textures/effect/grimoire_pages_text.png  página com escrita à mão (as do trecho escrito do grimório)
"""
import os, random
from PIL import Image, ImageDraw

OUT = os.path.join(os.path.dirname(__file__), "../../src/main/resources/assets/chrono_bubble/textures/effect")
S = 128


def blank():
    img = Image.new("RGBA", (S, S))
    d = ImageDraw.Draw(img)
    for x in range(S):
        t = x / (S - 1)                      # um pouco mais claro na borda de fora
        c = (int(232 + 20 * t), int(226 + 20 * t), int(212 + 18 * t), 255)
        d.line([(x, 0), (x, S)], fill=c)
    d.rectangle([0, 0, S, 3], fill=(206, 198, 182, 255))        # bordas de cima e de baixo (o corte das folhas)
    d.rectangle([0, S - 4, S, S], fill=(206, 198, 182, 255))
    return img


def written(seed):
    random.seed(seed)
    img = blank()
    d = ImageDraw.Draw(img)
    # colunas de letras à mão (a página fica de pé: cada "linha" corre de cima para baixo)
    x = 44
    while x < S - 8:
        y = 10 + random.randint(0, 6)
        while y < S - 12:
            n = random.randint(2, 6)            # uma "palavra"
            for _ in range(n):
                h = random.randint(3, 5)
                dx = random.choice([-1, 0, 1])
                d.line([(x + dx, y), (x - dx, y + h)], fill=(72, 64, 60, 235), width=1)
                if random.random() < 0.35:
                    d.point((x + random.choice([-2, 2]), y + 1), fill=(72, 64, 60, 200))
                y += h + 1
            y += random.randint(3, 6)           # espaço entre palavras
        x += random.randint(7, 9)
    return img


if __name__ == "__main__":
    blank().save(os.path.join(OUT, "grimoire_pages.png"))
    written(7).save(os.path.join(OUT, "grimoire_pages_text.png"))
