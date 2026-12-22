package com.gabriel.chronobubble.dungeon;

/**
 * Os golpes do Cavaleiro do Vazio. Tempos em ticks desde o começo do golpe: o aviso vai até {@link #hit}, e o resto é o
 * tempo em que ele se recompõe (25% menor na última fase; o aviso nunca encurta).
 */
public enum KnightAttack {
    SLASH(1, 14, 30, 0), LUNGE(1, 18, 44, 40), SLAM(1, 20, 66, 100),
    STEP(2, 20, 36, 100), BLADES(2, 16, 34, 80), RIFT(2, 50, 64, 240),
    MAGIC_CUT(3, 30, 46, 500), RAIN(3, 24, 40, 180);

    /** Fase em que ele começa a usar, tick em que acerta, e ticks até poder usar de novo (contados do começo). */
    public final int phase, hit, cooldown;
    private final int total;

    KnightAttack(int phase, int hit, int total, int cooldown) {
        this.phase = phase;
        this.hit = hit;
        this.total = total;
        this.cooldown = cooldown;
    }

    public int total(int phase) {
        return phase < 3 ? total : hit + (total - hit) * 3 / 4;
    }
}
