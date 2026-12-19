package com.gabriel.chronobubble;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Regras da magia da Estrela. Montada por {@link Config}, no mesmo arquivo de config (as chaves não mudaram). */
public final class StarConfig {
    public static ModConfigSpec.DoubleValue BRILLIANCE_NIGHT;
    public static ModConfigSpec.DoubleValue BRILLIANCE_DAY;
    public static ModConfigSpec.DoubleValue BRILLIANCE_HIDDEN;
    public static ModConfigSpec.DoubleValue STAR_MANA;
    public static ModConfigSpec.DoubleValue STAR_RANGE;
    public static ModConfigSpec.DoubleValue STAR_DAMAGE;
    public static ModConfigSpec.DoubleValue STAR_SHOT_RANGE;
    public static ModConfigSpec.DoubleValue FALLING_MANA;
    public static ModConfigSpec.DoubleValue FALLING_RANGE;
    public static ModConfigSpec.DoubleValue FALLING_DAMAGE;
    public static ModConfigSpec.DoubleValue FALLING_RADIUS;
    public static ModConfigSpec.DoubleValue CONJUNCTION_MANA;
    public static ModConfigSpec.DoubleValue CONJUNCTION_RANGE;
    public static ModConfigSpec.IntValue STAR_COOLDOWN;
    public static ModConfigSpec.IntValue STAR_SECONDS;
    public static ModConfigSpec.IntValue STAR_MAX;
    public static ModConfigSpec.IntValue STAR_SHOT_TICKS;
    public static ModConfigSpec.IntValue FALLING_COOLDOWN;
    public static ModConfigSpec.IntValue CONJUNCTION_COOLDOWN;
    public static ModConfigSpec.DoubleValue QUARTILE_RANGE;
    public static ModConfigSpec.DoubleValue HASTA_MANA;
    public static ModConfigSpec.DoubleValue HASTA_DAMAGE;
    public static ModConfigSpec.DoubleValue HASTA_RANGE;
    public static ModConfigSpec.DoubleValue HASTA_SPLIT_DAMAGE;
    public static ModConfigSpec.DoubleValue HASTA_MAJOR_MANA;
    public static ModConfigSpec.DoubleValue WHIP_MANA;
    public static ModConfigSpec.DoubleValue WHIP_DAMAGE;
    public static ModConfigSpec.DoubleValue WHIP_RADIUS;
    public static ModConfigSpec.DoubleValue LASSO_RANGE;
    public static ModConfigSpec.DoubleValue SCUTUM_MANA;
    public static ModConfigSpec.DoubleValue SCUTUM_HP;
    public static ModConfigSpec.DoubleValue GARDEN_MANA;
    public static ModConfigSpec.DoubleValue GARDEN_RADIUS;
    public static ModConfigSpec.DoubleValue CONSTELLATION_MANA;
    public static ModConfigSpec.DoubleValue ORBIT_MANA;
    public static ModConfigSpec.DoubleValue FLIGHT_MANA;
    public static ModConfigSpec.IntValue GARDEN_SECONDS;
    public static ModConfigSpec.IntValue GARDEN_COOLDOWN;
    public static ModConfigSpec.IntValue CONSTELLATION_COOLDOWN;
    public static ModConfigSpec.IntValue ORBIT_REGEN;
    public static ModConfigSpec.IntValue HASTA_COOLDOWN;
    public static ModConfigSpec.IntValue HASTA_MAJOR_COOLDOWN;
    public static ModConfigSpec.IntValue WHIP_COOLDOWN;
    public static ModConfigSpec.IntValue LASSO_SECONDS;
    public static ModConfigSpec.IntValue SCUTUM_SECONDS;
    public static ModConfigSpec.IntValue SCUTUM_COOLDOWN;

    private StarConfig() {
    }

    static void define(ModConfigSpec.Builder s) {
        s.comment("Magia da Estrela. Brilho Estelar: \u00e0 noite a c\u00e9u aberto (e no End) as estrelas batem mais forte e duram mais; sem c\u00e9u ficam mais fracas")
                .push("star");
        BRILLIANCE_NIGHT = s.comment("Brilho Estelar \u00e0 noite a c\u00e9u aberto e no End").defineInRange("brilliance_night", 1.5, 0.0, 10.0);
        BRILLIANCE_DAY = s.comment("Brilho Estelar de dia a c\u00e9u aberto").defineInRange("brilliance_day", 1.0, 0.0, 10.0);
        BRILLIANCE_HIDDEN = s.comment("Brilho Estelar sem c\u00e9u (cavernas, Nether)").defineInRange("brilliance_hidden", 0.6, 0.0, 10.0);
        STAR_MANA = s.comment("Estrela: mana de cada estrela").defineInRange("star_mana", 8.0, 0.0, 100000.0);
        STAR_COOLDOWN = s.comment("Estrela: recarga (ticks)").defineInRange("star_cooldown_ticks", 10, 0, 72000);
        STAR_RANGE = s.comment("Estrela: alcance da mira (blocos)").defineInRange("star_range", 24.0, 1.0, 128.0);
        STAR_SECONDS = s.comment("Estrela: quanto tempo cada estrela dura (s; vezes o Brilho Estelar)").defineInRange("star_seconds", 30, 1, 3600);
        STAR_MAX = s.comment("Estrela: quantas estrelas cada mago pode ter ao mesmo tempo").defineInRange("star_max", 8, 1, 64);
        STAR_DAMAGE = s.comment("Estrela: dano de cada feixe (vezes o Brilho Estelar)").defineInRange("star_damage", 3.0, 0.0, 1000.0);
        STAR_SHOT_RANGE = s.comment("Estrela: at\u00e9 que dist\u00e2ncia ela atira nos inimigos (blocos)").defineInRange("star_shot_range", 10.0, 1.0, 64.0);
        STAR_SHOT_TICKS = s.comment("Estrela: intervalo entre os feixes de cada estrela (ticks)").defineInRange("star_shot_ticks", 20, 1, 1200);
        CONSTELLATION_MANA = s.comment("Constela\u00e7\u00e3o (Shift 1): mana das 4 estrelas em volta do mago").defineInRange("constellation_mana", 24.0, 0.0, 100000.0);
        CONSTELLATION_COOLDOWN = s.comment("Constela\u00e7\u00e3o (Shift 1): recarga (ticks)").defineInRange("constellation_cooldown_ticks", 60, 0, 72000);
        ORBIT_MANA = s.comment("\u00d3rbita (Shift 1): mana por segundo enquanto as estrelas giram").defineInRange("orbit_mana_per_second", 0.5, 0.0, 10000.0);
        FLIGHT_MANA = s.comment("\u00d3rbita (Shift 1): mana extra por segundo voando").defineInRange("flight_mana_per_second", 1.0, 0.0, 10000.0);
        ORBIT_REGEN = s.comment("\u00d3rbita (Shift 1): quanto tempo uma estrela quebrada demora para voltar (ticks)").defineInRange("orbit_regen_ticks", 200, 1, 72000);
        FALLING_MANA = s.comment("Estrela Cadente (Alt): mana").defineInRange("falling_mana", 30.0, 0.0, 100000.0);
        FALLING_COOLDOWN = s.comment("Estrela Cadente (Alt): recarga (ticks)").defineInRange("falling_cooldown_ticks", 200, 0, 72000);
        FALLING_RANGE = s.comment("Estrela Cadente (Alt): alcance da mira (blocos)").defineInRange("falling_range", 32.0, 1.0, 128.0);
        FALLING_DAMAGE = s.comment("Estrela Cadente (Alt): dano (vezes o Brilho Estelar)").defineInRange("falling_damage", 10.0, 0.0, 1000.0);
        FALLING_RADIUS = s.comment("Estrela Cadente (Alt): raio da explos\u00e3o (blocos)").defineInRange("falling_radius", 3.0, 0.5, 16.0);
        CONJUNCTION_MANA = s.comment("Conjun\u00e7\u00e3o: mana do teleporte").defineInRange("conjunction_mana", 10.0, 0.0, 100000.0);
        CONJUNCTION_COOLDOWN = s.comment("Conjun\u00e7\u00e3o: recarga (ticks)").defineInRange("conjunction_cooldown_ticks", 40, 0, 72000);
        QUARTILE_RANGE = s.comment("Quartis: at\u00e9 que dist\u00e2ncia do mago as estrelas podem ser usadas (blocos)").defineInRange("quartile_range", 32.0, 1.0, 256.0);
        HASTA_MANA = s.comment("Quartil Hasta: mana").defineInRange("hasta_mana", 25.0, 0.0, 100000.0);
        HASTA_DAMAGE = s.comment("Quartil Hasta: dano da lan\u00e7a (vezes o Brilho Estelar)").defineInRange("hasta_damage", 14.0, 0.0, 1000.0);
        HASTA_RANGE = s.comment("Quartil Hasta: alcance da lan\u00e7a (blocos)").defineInRange("hasta_range", 40.0, 1.0, 256.0);
        HASTA_COOLDOWN = s.comment("Quartil Hasta: recarga (ticks)").defineInRange("hasta_cooldown_ticks", 80, 0, 72000);
        HASTA_SPLIT_DAMAGE = s.comment("Quartil Hasta (Shift): dano de cada estrela num alvo diferente").defineInRange("hasta_split_damage", 6.0, 0.0, 1000.0);
        HASTA_MAJOR_MANA = s.comment("Hasta Maior (Alt): mana").defineInRange("hasta_major_mana", 50.0, 0.0, 100000.0);
        HASTA_MAJOR_COOLDOWN = s.comment("Hasta Maior (Alt): recarga (ticks)").defineInRange("hasta_major_cooldown_ticks", 300, 0, 72000);
        WHIP_MANA = s.comment("Quartil Flagelo: mana").defineInRange("whip_mana", 20.0, 0.0, 100000.0);
        WHIP_DAMAGE = s.comment("Quartil Flagelo: dano do chicote (vezes o Brilho Estelar)").defineInRange("whip_damage", 9.0, 0.0, 1000.0);
        WHIP_RADIUS = s.comment("Quartil Flagelo: alcance do chicote (blocos)").defineInRange("whip_radius", 7.0, 1.0, 32.0);
        WHIP_COOLDOWN = s.comment("Quartil Flagelo: recarga (ticks)").defineInRange("whip_cooldown_ticks", 60, 0, 72000);
        LASSO_RANGE = s.comment("Quartil Flagelo (Alt): alcance do la\u00e7o (blocos)").defineInRange("lasso_range", 16.0, 1.0, 64.0);
        LASSO_SECONDS = s.comment("Quartil Flagelo (Alt): quanto tempo o alvo fica preso (s)").defineInRange("lasso_seconds", 3, 1, 60);
        SCUTUM_MANA = s.comment("Quartil Escudo: mana").defineInRange("shield_mana", 25.0, 0.0, 100000.0);
        SCUTUM_HP = s.comment("Quartil Escudo: quanto dano a barreira aguenta (vezes o Brilho Estelar)").defineInRange("shield_hp", 50.0, 1.0, 100000.0);
        SCUTUM_SECONDS = s.comment("Quartil Escudo: quanto tempo a barreira dura (s)").defineInRange("shield_seconds", 12, 1, 600);
        SCUTUM_COOLDOWN = s.comment("Quartil Escudo: recarga (ticks)").defineInRange("shield_cooldown_ticks", 300, 0, 72000);
        GARDEN_MANA = s.comment("Jardim Estelar (Alt 5): mana").defineInRange("garden_mana", 60.0, 0.0, 100000.0);
        GARDEN_RADIUS = s.comment("Jardim Estelar (Alt 5): raio da c\u00fapula (blocos; vezes o Brilho Estelar, no m\u00ednimo 0,8x)").defineInRange("garden_radius", 10.0, 1.0, 64.0);
        GARDEN_SECONDS = s.comment("Jardim Estelar (Alt 5): quanto tempo dura (s)").defineInRange("garden_seconds", 15, 1, 600);
        GARDEN_COOLDOWN = s.comment("Jardim Estelar (Alt 5): recarga (ticks)").defineInRange("garden_cooldown_ticks", 1200, 0, 72000);
        CONJUNCTION_RANGE = s.comment("Conjun\u00e7\u00e3o: dist\u00e2ncia m\u00e1xima at\u00e9 a estrela (blocos)").defineInRange("conjunction_range", 64.0, 1.0, 512.0);
        s.pop();
    }
}
