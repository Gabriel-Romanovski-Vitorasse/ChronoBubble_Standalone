package com.gabriel.chronobubble;

/** As magias que um grimório pode despertar. Cada jogador tem no máximo uma (veja {@link TimeData#magic()}). */
public final class Magic {
    public static final String NONE = "";
    public static final String TIME = "time";
    public static final String LIGHTNING = "lightning";
    public static final String TRANSMUTATION = "transmutation";
    public static final String LIGHT = "light";
    public static final String STAR = "star";
    /** Antimagia (Grimório Negro): sem mana, espadas e Modo Negro; recurso: Energia Negra. */
    public static final String ANTIMAGIC = "antimagic";

    private Magic() {
    }
}
