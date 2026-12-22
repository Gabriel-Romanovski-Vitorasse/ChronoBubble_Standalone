package com.gabriel.chronobubble.contract;

/**
 * Os golpes de O Sem-Nome. Tempos em ticks desde o começo, os mesmos das animações de
 * tools/models/make_grimoire_demon.py. Entre {@link #openFrom} e {@link #openTo} ele está aberto e leva mais dano.
 */
public enum DemonAttack {
    CLAW(14, 36, 0, 28, 36), SLAYER(28, 66, 90, 28, 56), DWELLER(62, 110, 240, 62, 102), RETURN(23, 48, 0, 0, 0),
    DESTROYER(20, 44, 60, 24, 38), SLASHER(19, 50, 80, 23, 41), RAIN(26, 98, 300, 82, 98);

    /** A guarda da Habitadora vale deste tick até {@link #hit}. */
    public static final int GUARD_FROM = 8;
    /** As espadas da chuva caem de tantos em tantos ticks, e voltam para ele neste tick. */
    public static final int RAIN_STEP = 18, RAIN_BACK = 84;

    /** Tick em que acerta (na Habitadora, em que ele cansa), duração e recarga contada do começo. */
    public final int hit, total, cooldown, openFrom, openTo;

    DemonAttack(int hit, int total, int cooldown, int openFrom, int openTo) {
        this.hit = hit;
        this.total = total;
        this.cooldown = cooldown;
        this.openFrom = openFrom;
        this.openTo = openTo;
    }

    public boolean open(int tick) {
        return openTo > 0 && tick >= openFrom && tick < openTo;
    }

    /** A espada que ele segura neste golpe (a ordem das teclas da Antimagia), ou -1. */
    public int sword() {
        return switch (this) {
            case SLAYER -> 0;
            case DWELLER, RETURN -> 1;
            case DESTROYER -> 2;
            case SLASHER -> 3;
            default -> -1;
        };
    }
}
