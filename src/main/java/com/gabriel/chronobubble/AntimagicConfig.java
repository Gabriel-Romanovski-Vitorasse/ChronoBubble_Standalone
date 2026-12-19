package com.gabriel.chronobubble;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Regras da Antimagia (Energia Negra, espadas, Forma Negra e Forma União). Montada por {@link Config}, no mesmo arquivo de config (as chaves não mudaram). */
public final class AntimagicConfig {
    public static ModConfigSpec.IntValue ANTI_MAX_ENERGY;
    public static ModConfigSpec.IntValue ANTI_HIT_GAIN;
    public static ModConfigSpec.IntValue ANTI_HURT_GAIN;
    public static ModConfigSpec.IntValue ANTI_REGEN;
    public static ModConfigSpec.IntValue BLACK_FORM_MIN;
    public static ModConfigSpec.IntValue BLACK_FORM_COST;
    public static ModConfigSpec.IntValue BLACK_FORM_STRENGTH;
    public static ModConfigSpec.IntValue BLACK_FORM_SPEED;
    public static ModConfigSpec.DoubleValue ANTI_DEMON_MULTIPLIER;
    public static ModConfigSpec.DoubleValue ANTI_BOSS_MULTIPLIER;
    public static ModConfigSpec.DoubleValue COMBO_BONUS;
    public static ModConfigSpec.IntValue COMBO_WINDOW;
    public static ModConfigSpec.IntValue UNION_MIN;
    public static ModConfigSpec.IntValue UNION_COST;
    public static ModConfigSpec.IntValue UNION_STRENGTH;
    public static ModConfigSpec.IntValue UNION_SPEED;
    public static ModConfigSpec.IntValue UNION_ORBIT_INTERVAL;
    public static ModConfigSpec.DoubleValue UNION_ORBIT_RANGE;
    public static ModConfigSpec.DoubleValue UNION_ORBIT_FRACTION;
    public static ModConfigSpec.IntValue ANTI_NEGATE_GAIN;
    public static ModConfigSpec.IntValue GUARD_SECONDS;
    public static ModConfigSpec.IntValue GUARD_COST;
    public static ModConfigSpec.IntValue SLAM_COST;
    public static ModConfigSpec.IntValue SLAM_COOLDOWN;
    public static ModConfigSpec.IntValue ABSORB_SECONDS;
    public static ModConfigSpec.IntValue ABSORB_COST;
    public static ModConfigSpec.IntValue RELEASE_COST;
    public static ModConfigSpec.IntValue RELEASE_COOLDOWN;
    public static ModConfigSpec.IntValue CUT_COST;
    public static ModConfigSpec.IntValue CUT_COOLDOWN;
    public static ModConfigSpec.IntValue FAN_COST;
    public static ModConfigSpec.IntValue FAN_COOLDOWN;
    public static ModConfigSpec.IntValue WAVE_COST;
    public static ModConfigSpec.IntValue WAVE_COOLDOWN;
    public static ModConfigSpec.IntValue DRAW_COST;
    public static ModConfigSpec.IntValue DRAW_COOLDOWN;
    public static ModConfigSpec.DoubleValue SLAM_RADIUS;
    public static ModConfigSpec.DoubleValue SLAM_DAMAGE;
    public static ModConfigSpec.DoubleValue ABSORB_CAP;
    public static ModConfigSpec.DoubleValue RELEASE_MULTIPLIER;
    public static ModConfigSpec.DoubleValue RELEASE_RANGE;
    public static ModConfigSpec.DoubleValue CUT_RANGE;
    public static ModConfigSpec.DoubleValue FAN_RADIUS;
    public static ModConfigSpec.DoubleValue FAN_DAMAGE;
    public static ModConfigSpec.DoubleValue WAVE_DAMAGE;
    public static ModConfigSpec.DoubleValue WAVE_RANGE;
    public static ModConfigSpec.DoubleValue DRAW_DISTANCE;
    public static ModConfigSpec.DoubleValue DRAW_DAMAGE;

    private AntimagicConfig() {
    }

    static void define(ModConfigSpec.Builder s) {
        s.comment("Antimagia (Grimório Negro): sem mana; o recurso é a Energia Negra, que enche lutando").push("antimagic");
        ANTI_MAX_ENERGY = s.comment("Energia Negra máxima").defineInRange("max_black_energy", 500, 1, 100000);
        ANTI_HIT_GAIN = s.comment("Energia ganha por golpe dado com uma espada da Antimagia").defineInRange("hit_gain", 4, 0, 1000);
        ANTI_HURT_GAIN = s.comment("Energia ganha por golpe recebido").defineInRange("hurt_gain", 2, 0, 1000);
        ANTI_REGEN = s.comment("Energia que volta sozinha por segundo (fora da Forma Negra)").defineInRange("regen_per_second", 3, 0, 1000);
        BLACK_FORM_MIN = s.comment("Modo Negro: energia mínima para ligar").defineInRange("black_form_min", 20, 0, 100000);
        BLACK_FORM_COST = s.comment("Modo Negro: energia gasta por segundo").defineInRange("black_form_cost", 3, 0, 1000);
        BLACK_FORM_STRENGTH = s.comment("Modo Negro: nível da Força").defineInRange("black_form_strength", 1, 1, 5);
        BLACK_FORM_SPEED = s.comment("Modo Negro: nível da Velocidade").defineInRange("black_form_speed", 2, 1, 5);
        ANTI_DEMON_MULTIPLIER = s.comment("Dano das espadas da Antimagia em seres demoníacos (tag chrono_bubble:demonic: mobs do Nether e do End)").defineInRange("demon_multiplier", 2.0, 1.0, 100.0);
        ANTI_BOSS_MULTIPLIER = s.comment("Dano das espadas em chefes demoníacos (tag chrono_bubble:demonic_boss: Wither e Ender Dragon)").defineInRange("boss_multiplier", 1.5, 1.0, 100.0);
        COMBO_BONUS = s.comment("Forma Negra: dano a mais ao alternar as mãos (0.25 = +25%)").defineInRange("combo_bonus", 0.25, 0.0, 10.0);
        COMBO_WINDOW = s.comment("Forma Negra: ticks para o próximo golpe com a outra mão contar como combo").defineInRange("combo_window", 30, 1, 200);
        UNION_MIN = s.comment("Forma União (Shift + 5, precisa do contrato): energia mínima para ligar").defineInRange("union_min", 150, 0, 100000);
        UNION_COST = s.comment("Forma União: energia gasta por segundo").defineInRange("union_cost", 8, 0, 1000);
        UNION_STRENGTH = s.comment("Forma União: nível da Força").defineInRange("union_strength", 2, 1, 5);
        UNION_SPEED = s.comment("Forma União: nível da Velocidade").defineInRange("union_speed", 2, 1, 5);
        UNION_ORBIT_RANGE = s.comment("Forma União: alcance das espadas em órbita (blocos)").defineInRange("union_orbit_range", 6.0, 1.0, 32.0);
        UNION_ORBIT_INTERVAL = s.comment("Forma União: ticks entre os ataques das espadas em órbita").defineInRange("union_orbit_interval", 20, 1, 200);
        UNION_ORBIT_FRACTION = s.comment("Forma União: parte do dano da espada que cada ataque em órbita causa").defineInRange("union_orbit_fraction", 0.5, 0.0, 10.0);
        ANTI_NEGATE_GAIN = s.comment("Energia ganha por magia desfeita").defineInRange("negate_gain", 5, 0, 1000);
        s.comment("Golpes especiais das espadas (Shift e Alt). Custos em Energia Negra (metade no Modo Negro); recargas em ticks").push("arts");
        GUARD_SECONDS = s.comment("Matadora, Shift: duração da postura de bloqueio (s)").defineInRange("guard_seconds", 3, 1, 60);
        GUARD_COST = s.comment("Matadora, Shift: custo").defineInRange("guard_cost", 5, 0, 1000);
        SLAM_RADIUS = s.comment("Matadora, Alt: raio da anulação (blocos; o dano pega 60% disso)").defineInRange("slam_radius", 6.0, 1.0, 32.0);
        SLAM_DAMAGE = s.comment("Matadora, Alt: dano").defineInRange("slam_damage", 8.0, 0.0, 1000.0);
        SLAM_COST = s.comment("Matadora, Alt: custo").defineInRange("slam_cost", 30, 0, 1000);
        SLAM_COOLDOWN = s.comment("Matadora, Alt: recarga").defineInRange("slam_cooldown", 200, 0, 72000);
        ABSORB_SECONDS = s.comment("Habitadora, Shift: quanto tempo fica pronta para absorver (s)").defineInRange("absorb_seconds", 3, 1, 60);
        ABSORB_COST = s.comment("Habitadora, Shift: custo").defineInRange("absorb_cost", 5, 0, 1000);
        ABSORB_CAP = s.comment("Habitadora: dano máximo guardado").defineInRange("absorb_cap", 40.0, 1.0, 10000.0);
        RELEASE_MULTIPLIER = s.comment("Habitadora, Alt: o corte devolve o dano guardado vezes isto (mínimo 6)").defineInRange("release_multiplier", 1.5, 0.0, 100.0);
        RELEASE_RANGE = s.comment("Habitadora, Alt: alcance do corte (blocos)").defineInRange("release_range", 18.0, 1.0, 64.0);
        RELEASE_COST = s.comment("Habitadora, Alt: custo").defineInRange("release_cost", 10, 0, 1000);
        RELEASE_COOLDOWN = s.comment("Habitadora, Alt: recarga").defineInRange("release_cooldown", 30, 0, 72000);
        CUT_RANGE = s.comment("Destruidora, Shift: alcance da mira no aliado (blocos)").defineInRange("cut_range", 6.0, 1.0, 32.0);
        CUT_COST = s.comment("Destruidora, Shift: custo").defineInRange("cut_cost", 15, 0, 1000);
        CUT_COOLDOWN = s.comment("Destruidora, Shift: recarga").defineInRange("cut_cooldown", 100, 0, 72000);
        FAN_RADIUS = s.comment("Destruidora, Alt: alcance do leque (blocos)").defineInRange("fan_radius", 5.0, 1.0, 32.0);
        FAN_DAMAGE = s.comment("Destruidora, Alt: dano").defineInRange("fan_damage", 9.0, 0.0, 1000.0);
        FAN_COST = s.comment("Destruidora, Alt: custo").defineInRange("fan_cost", 25, 0, 1000);
        FAN_COOLDOWN = s.comment("Destruidora, Alt: recarga").defineInRange("fan_cooldown", 120, 0, 72000);
        WAVE_DAMAGE = s.comment("Katana, Shift: dano da onda de corte").defineInRange("wave_damage", 7.0, 0.0, 1000.0);
        WAVE_RANGE = s.comment("Katana, Shift: alcance (blocos)").defineInRange("wave_range", 20.0, 1.0, 64.0);
        WAVE_COST = s.comment("Katana, Shift: custo").defineInRange("wave_cost", 10, 0, 1000);
        WAVE_COOLDOWN = s.comment("Katana, Shift: recarga").defineInRange("wave_cooldown", 30, 0, 72000);
        DRAW_DISTANCE = s.comment("Katana, Alt: distância do saque (blocos; +4 no Modo Negro)").defineInRange("dash_distance", 8.0, 1.0, 32.0);
        DRAW_DAMAGE = s.comment("Katana, Alt: dano em quem está no caminho").defineInRange("dash_damage", 10.0, 0.0, 1000.0);
        DRAW_COST = s.comment("Katana, Alt: custo").defineInRange("dash_cost", 20, 0, 1000);
        DRAW_COOLDOWN = s.comment("Katana, Alt: recarga").defineInRange("dash_cooldown", 80, 0, 72000);
        s.pop();
        s.pop();
    }
}
