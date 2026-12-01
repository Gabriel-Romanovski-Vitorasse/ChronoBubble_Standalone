package com.gabriel.chronobubble;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Configuração. Servidor ({@code chrono_bubble-synced.toml}, sincronizada): regras de jogo, copiadas para os clientes
 * ao entrar. Cliente ({@code config/chrono_bubble-client.toml}): só visual deste computador.
 */
public final class Config {
    public static final ModConfigSpec SERVER_SPEC;
    public static final ModConfigSpec CLIENT_SPEC;

    // ---- mana e Time ----
    public static final ModConfigSpec.DoubleValue MAX_MANA;
    public static final ModConfigSpec.DoubleValue MANA_REGEN;
    public static final ModConfigSpec.IntValue MAX_TIME;
    public static final ModConfigSpec.IntValue TIME_REGEN_TICKS;
    // ---- Chrono Stasis ----
    public static final ModConfigSpec.DoubleValue STASIS_SECONDS;
    public static final ModConfigSpec.DoubleValue PUNCH_MANA;
    public static final ModConfigSpec.IntValue PUNCH_TIME;
    public static final ModConfigSpec.DoubleValue PUNCH_ARMED_SECONDS;
    public static final ModConfigSpec.DoubleValue THROW_MANA;
    public static final ModConfigSpec.IntValue THROW_TIME;
    public static final ModConfigSpec.IntValue THROW_COOLDOWN_TICKS;
    public static final ModConfigSpec.DoubleValue THROW_SPEED;
    // ---- Time Steal ----
    public static final ModConfigSpec.DoubleValue STEAL_PUNCH_MANA;
    public static final ModConfigSpec.DoubleValue STEAL_PUNCH_DAMAGE;
    public static final ModConfigSpec.IntValue STEAL_PUNCH_TIME;
    public static final ModConfigSpec.DoubleValue STEAL_THROW_MANA;
    public static final ModConfigSpec.DoubleValue STEAL_THROW_FRACTION;
    public static final ModConfigSpec.DoubleValue STEAL_THROW_CAP;
    public static final ModConfigSpec.DoubleValue STEAL_TIME_PER_HP;
    public static final ModConfigSpec.DoubleValue ROT_MANA;
    public static final ModConfigSpec.DoubleValue ROT_DAMAGE;
    public static final ModConfigSpec.IntValue ROT_TIME;
    public static final ModConfigSpec.DoubleValue ROT_SECONDS;
    public static final ModConfigSpec.DoubleValue ROT_REACH;
    public static final ModConfigSpec.IntValue ROT_COOLDOWN_TICKS;
    // ---- tempo avan\u00e7ado ----
    public static final ModConfigSpec.BooleanValue AGING_ENABLED;
    public static final ModConfigSpec.BooleanValue AGING_PLAYERS;
    public static final ModConfigSpec.DoubleValue AGING_TIME_PER_HP;
    public static final ModConfigSpec.DoubleValue AGING_BOSS_FRACTION;
    // ---- Time Hop ----
    public static final ModConfigSpec.DoubleValue HOP_DISTANCE;
    public static final ModConfigSpec.DoubleValue HOP_MANA;
    public static final ModConfigSpec.IntValue HOP_TIME;
    public static final ModConfigSpec.IntValue HOP_COOLDOWN_TICKS;
    // ---- zona ----
    public static final ModConfigSpec.DoubleValue ZONE_RADIUS;
    public static final ModConfigSpec.DoubleValue ZONE_MANA_PER_SECOND;
    public static final ModConfigSpec.IntValue ZONE_DISSOLVE_TICKS;
    // ---- Grigora ----
    public static final ModConfigSpec.DoubleValue GRIGORA_RADIUS;
    public static final ModConfigSpec.DoubleValue GRIGORA_MANA;
    public static final ModConfigSpec.IntValue GRIGORA_TIME;
    public static final ModConfigSpec.IntValue GRIGORA_COOLDOWN_TICKS;
    // ---- sustentado ----
    public static final ModConfigSpec.DoubleValue SUSTAIN_MANA_PER_SECOND;
    public static final ModConfigSpec.DoubleValue SUSTAIN_RANGE;
    // ---- visual ----
    public static final ModConfigSpec.BooleanValue BUBBLE_ENTRY;
    public static final ModConfigSpec.BooleanValue BUBBLE_RIPPLES;
    public static final ModConfigSpec.BooleanValue BUBBLE_SHATTER;
    public static final ModConfigSpec.BooleanValue SECOND_RING;
    public static final ModConfigSpec.DoubleValue SPHERE_SCALE;
    public static final ModConfigSpec.BooleanValue SHOW_HUD;
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> COMBAT_SLOTS;
    public static final ModConfigSpec.ConfigValue<String> COMBAT_BAR_POSITION;
    public static final ModConfigSpec.BooleanValue REQUIRE_GRIMOIRE;
    public static final ModConfigSpec.DoubleValue ROBE_MANA_BONUS, ROBE_REGEN_BONUS, LEGS_TIME_DISCOUNT;
    public static final ModConfigSpec.IntValue STAR_TIME_REGEN;
    public static final ModConfigSpec.IntValue MAX_CHARGE, CHARGE_REGEN_TICKS, CHARGE_RAIN_MULTIPLIER;
    public static final ModConfigSpec.BooleanValue CHARGE_FROM_LIGHTNING;
    public static final ModConfigSpec.DoubleValue TENJOLIA_RANGE, TENJOLIA_DAMAGE, TENJOLIA_MANA, KERAUNOS_DAMAGE, KERAUNOS_DISTANCE,
            ORB_MANA, ORB_DAMAGE, ORB_PULL_RADIUS, SALIM_MANA, SALIM_MIN_DAMAGE, SALIM_MAX_DAMAGE, SALIM_RADIUS, NADARAS_MANA, NADARAS_DAMAGE;
    public static final ModConfigSpec.IntValue TENJOLIA_CHARGE, TENJOLIA_COOLDOWN, SKY_WARN_TICKS, KERAUNOS_CHARGE, ORB_CHARGE, ORB_COOLDOWN,
            BARRAGE_COUNT, BARRAGE_CHARGE, BARRAGE_COOLDOWN, SALIM_CHARGE, SALIM_COOLDOWN, SALIM_CHARGE_TICKS, NADARAS_CHARGE, NADARAS_COOLDOWN,
            NADARAS_CIRCLES;
    public static final ModConfigSpec.DoubleValue BOLT_RANGE, BOLT_DAMAGE, BOLT_MANA, SKY_RANGE,
            SKY_DAMAGE, SKY_RADIUS, SKY_MANA, WET_MULTIPLIER, DASH_DISTANCE, DASH_MANA, PIERCE_DAMAGE, PIERCE_MANA;
    public static final ModConfigSpec.IntValue BOLT_CHARGE, BOLT_COOLDOWN, SKY_CHARGE,
            SKY_COOLDOWN, CHARGE_PER_HIT, DASH_CHARGE, DASH_COOLDOWN, DOUBLE_DASH_WINDOW, PIERCE_CHARGE, PIERCE_COOLDOWN;
    public static final ModConfigSpec.BooleanValue SKY_FIRE;
    public static final ModConfigSpec.DoubleValue HEX_RANGE, HEX_MANA;
    public static final ModConfigSpec.IntValue HEX_COOLDOWN, HEX_PLAYER_SECONDS, HEX_MOB_SECONDS;
    public static final ModConfigSpec.BooleanValue HEX_PLAYERS;
    public static final ModConfigSpec.DoubleValue DISGUISE_MANA, SIZE_MANA, SHRINK_MANA;
    public static final ModConfigSpec.IntValue DISGUISE_SECONDS, DISGUISE_COOLDOWN, SIZE_SECONDS, SIZE_COOLDOWN, SHRINK_SECONDS;
    public static final ModConfigSpec.DoubleValue RADIANCE_DARK, RADIANCE_BRIGHT, LIGHT_ARROW_MANA, LIGHT_ARROW_DAMAGE, LIGHT_ARROW_RANGE,
            VOLLEY_MANA, HELD_SPEAR_DAMAGE, HELD_SPEAR_MIN_DAMAGE, BLADE_MANA, BLADE_DAMAGE, LIGHT_STEP_MANA, LIGHT_STEP_RANGE, BEHIND_MANA, REFLEX_MANA;
    public static final ModConfigSpec.IntValue LIGHT_ARROW_COOLDOWN, SPEAR_COUNT, BLADE_SECONDS, BLADE_COOLDOWN, LIGHT_STEP_COOLDOWN, REFLEX_COOLDOWN,
            REFLEX_SECONDS, REFLEX_DODGES;
    public static final ModConfigSpec.DoubleValue SWORDS_MANA, SWORDS_DAMAGE, SWORDS_RANGE, RAIN_MANA, SHIELD_MANA, HEAL_MANA, HEAL_AMOUNT,
            HEAL_AROUND_MANA, HEAL_AROUND_AMOUNT, HEAL_RADIUS, PURIFY_MANA, PURIFY_DAMAGE, FLASH_RADIUS, PILLAR_MANA,
            PILLAR_DAMAGE, PILLAR_RADIUS;
    public static final ModConfigSpec.IntValue SWORDS_COUNT, SWORDS_SECONDS, SWORDS_COOLDOWN, RAIN_COUNT, SHIELD_SECONDS, HEAL_COOLDOWN,
            PURIFY_COOLDOWN, FLASH_SECONDS, PILLAR_COOLDOWN, FORM_COOLDOWN;
    public static final ModConfigSpec.DoubleValue FORM_START_MANA, FORM_MANA, FULGOR_DAMAGE, FULGOR_COOLDOWN, SOLAR_RADIUS, SOLAR_DAMAGE,
            SOLAR_DAMAGE_PER_FULGOR, SOLAR_HEAL, SOLAR_HEAL_PER_FULGOR;
    public static final ModConfigSpec.DoubleValue BRILLIANCE_NIGHT, BRILLIANCE_DAY, BRILLIANCE_HIDDEN, STAR_MANA, STAR_RANGE, STAR_DAMAGE,
            STAR_SHOT_RANGE, FALLING_MANA, FALLING_RANGE, FALLING_DAMAGE, FALLING_RADIUS, CONJUNCTION_MANA, CONJUNCTION_RANGE;
    public static final ModConfigSpec.IntValue STAR_COOLDOWN, STAR_SECONDS, STAR_MAX, STAR_SHOT_TICKS, FALLING_COOLDOWN, CONJUNCTION_COOLDOWN;
    public static final ModConfigSpec.DoubleValue QUARTILE_RANGE, HASTA_MANA, HASTA_DAMAGE, HASTA_RANGE, HASTA_SPLIT_DAMAGE, HASTA_MAJOR_MANA,
            WHIP_MANA, WHIP_DAMAGE, WHIP_RADIUS, LASSO_RANGE, SCUTUM_MANA, SCUTUM_HP, GARDEN_MANA, GARDEN_RADIUS, CONSTELLATION_MANA,
            ORBIT_MANA, FLIGHT_MANA;
    public static final ModConfigSpec.IntValue GARDEN_SECONDS, GARDEN_COOLDOWN, CONSTELLATION_COOLDOWN, ORBIT_REGEN;
    public static final ModConfigSpec.IntValue HASTA_COOLDOWN, HASTA_MAJOR_COOLDOWN, WHIP_COOLDOWN, LASSO_SECONDS, SCUTUM_SECONDS, SCUTUM_COOLDOWN;
    public static final ModConfigSpec.DoubleValue STORED_LIGHT_CAP, BELL_MANA, BELL_HP, BELL_BURST_DAMAGE;
    public static final ModConfigSpec.IntValue BELL_SECONDS, BELL_COOLDOWN;
    public static final ModConfigSpec.DoubleValue ALCHEMY_MANA, BRIDGE_MANA, WALL_MANA, GOLEM_MANA;
    public static final ModConfigSpec.IntValue ALCHEMY_RADIUS, ALCHEMY_SECONDS, ALCHEMY_COOLDOWN, BRIDGE_LENGTH, GOLEM_SECONDS, GOLEM_COOLDOWN;
    public static final ModConfigSpec.DoubleValue MANTLE_SPEED, MANTLE_ATTACK_SPEED, MANTLE_PUNCH_DAMAGE, MANTLE_MANA, FIELD_RADIUS,
            FIELD_DAMAGE, FIELD_MANA, STORM_RADIUS, STORM_DAMAGE, STORM_MANA;
    public static final ModConfigSpec.IntValue MANTLE_CHARGE, FIELD_CHARGE, STORM_BOLTS, STORM_INTERVAL, STORM_CHARGE, STORM_COOLDOWN,
            STORM_SUSTAIN_CHARGE, STORM_SUSTAIN_COOLDOWN;
    public static final ModConfigSpec.IntValue SWALLOW_CAPACITY, SWALLOW_TRANSFER, RESURRECTION_MIN_TIME, RESURRECTION_PROTECTION_SECONDS;
    public static final ModConfigSpec.BooleanValue RESURRECTION_ENABLED;
    public static final ModConfigSpec.BooleanValue BOOTS_NO_FALL;
    public static final ModConfigSpec.DoubleValue ROBE_SHOCK_DAMAGE;
    public static final ModConfigSpec.BooleanValue GRIMOIRE_3D;
    public static final ModConfigSpec.ConfigValue<String> HUD_POSITION;
    public static final ModConfigSpec.DoubleValue GRIMOIRE_SIDE, GRIMOIRE_HEIGHT, GRIMOIRE_FRONT, GRIMOIRE_SCALE;

    static {
        ModConfigSpec.Builder s = new ModConfigSpec.Builder();
        s.comment("Grim\u00f3rio do Tempo: a magia vem desligada e desperta para sempre ao usar o grim\u00f3rio (dado pelo altar da Torre dos Grim\u00f3rios)").push("grimoire");
        REQUIRE_GRIMOIRE = s.comment("Exigir o grim\u00f3rio para usar a magia do tempo (false = todos j\u00e1 come\u00e7am com ela)").define("require_grimoire", true);
        s.pop();
        s.comment("Magia do rel\u00e2mpago: Carga (o recurso dela, no lugar do Time)").push("lightning");
        MAX_CHARGE = s.comment("Carga m\u00e1xima").defineInRange("max_charge", 1000, 1, 1000000);
        CHARGE_REGEN_TICKS = s.comment("Ticks para ganhar 1 de Carga (0 = sem regenera\u00e7\u00e3o)").defineInRange("charge_regen_ticks", 4, 0, 72000);
        CHARGE_RAIN_MULTIPLIER = s.comment("Na chuva, a Carga volta este tanto de vezes mais r\u00e1pido").defineInRange("rain_multiplier", 3, 1, 100);
        CHARGE_FROM_LIGHTNING = s.comment("Ser atingido por um raio enche a Carga e n\u00e3o machuca quem tem a magia do rel\u00e2mpago").define("struck_refill", true);
        CHARGE_PER_HIT = s.comment("Carga ganha por alvo atingido pelas magias do rel\u00e2mpago").defineInRange("charge_per_hit", 4, 0, 1000);
        WET_MULTIPLIER = s.comment("Dano extra em alvos molhados (na \u00e1gua ou na chuva)").defineInRange("wet_multiplier", 1.5, 1.0, 10.0);
        s.comment("Descarga (slot 1): raio em linha reta; Shift: Tenjolia (raio que persegue); Alt: Astrauza Celeste (raio do c\u00e9u)").push("discharge");
        TENJOLIA_RANGE = s.comment("Tenjolia: alcance para escolher o alvo (blocos)").defineInRange("tenjolia_range", 32.0, 1.0, 128.0);
        TENJOLIA_DAMAGE = s.comment("Tenjolia: dano").defineInRange("tenjolia_damage", 7.0, 0.0, 1000.0);
        TENJOLIA_MANA = s.comment("Tenjolia: mana gasta").defineInRange("tenjolia_mana", 12.0, 0.0, 100000.0);
        TENJOLIA_CHARGE = s.comment("Tenjolia: Carga gasta").defineInRange("tenjolia_charge", 15, 0, 1000000);
        TENJOLIA_COOLDOWN = s.comment("Tenjolia: recarga (ticks)").defineInRange("tenjolia_cooldown_ticks", 40, 0, 6000);
        SKY_WARN_TICKS = s.comment("Astrauza Celeste: quanto tempo o c\u00edrculo e as nuvens ficam no c\u00e9u antes do raio (ticks)").defineInRange("sky_warn_ticks", 30, 0, 200);
        BOLT_RANGE = s.comment("Alcance do raio (blocos)").defineInRange("range", 24.0, 2.0, 128.0);
        BOLT_DAMAGE = s.comment("Dano do raio").defineInRange("damage", 6.0, 0.0, 1000.0);
        BOLT_MANA = s.comment("Mana gasta").defineInRange("mana", 10.0, 0.0, 100000.0);
        BOLT_CHARGE = s.comment("Carga gasta").defineInRange("charge", 10, 0, 1000000);
        BOLT_COOLDOWN = s.comment("Recarga (ticks)").defineInRange("cooldown_ticks", 15, 0, 6000);
        SKY_RANGE = s.comment("Raio do c\u00e9u: alcance da mira (blocos)").defineInRange("sky_range", 40.0, 2.0, 256.0);
        SKY_DAMAGE = s.comment("Raio do c\u00e9u: dano").defineInRange("sky_damage", 10.0, 0.0, 1000.0);
        SKY_RADIUS = s.comment("Raio do c\u00e9u: \u00e1rea do dano (blocos)").defineInRange("sky_radius", 2.5, 0.5, 16.0);
        SKY_MANA = s.comment("Raio do c\u00e9u: mana gasta").defineInRange("sky_mana", 30.0, 0.0, 100000.0);
        SKY_CHARGE = s.comment("Raio do c\u00e9u: Carga gasta").defineInRange("sky_charge", 50, 0, 1000000);
        SKY_COOLDOWN = s.comment("Raio do c\u00e9u: recarga (ticks)").defineInRange("sky_cooldown_ticks", 100, 0, 6000);
        SKY_FIRE = s.comment("O raio do c\u00e9u p\u00f5e fogo (desligado: s\u00f3 o dano)").define("sky_fire", false);
        s.pop();
        s.comment("Passo Rel\u00e2mpago (slot 2): dash; Shift: dash duplo; Alt: atravessa e fere").push("flash_step");
        DASH_DISTANCE = s.comment("Dist\u00e2ncia do dash (blocos)").defineInRange("distance", 10.0, 1.0, 64.0);
        DASH_MANA = s.comment("Mana gasta").defineInRange("mana", 8.0, 0.0, 100000.0);
        DASH_CHARGE = s.comment("Carga gasta").defineInRange("charge", 8, 0, 1000000);
        DASH_COOLDOWN = s.comment("Recarga (ticks)").defineInRange("cooldown_ticks", 30, 0, 6000);
        DOUBLE_DASH_WINDOW = s.comment("Shift: tempo para o segundo dash, sem recarga (ticks)").defineInRange("double_window_ticks", 40, 1, 400);
        PIERCE_DAMAGE = s.comment("Alt: dano em quem estiver no caminho").defineInRange("pierce_damage", 6.0, 0.0, 1000.0);
        PIERCE_MANA = s.comment("Alt: mana gasta").defineInRange("pierce_mana", 15.0, 0.0, 100000.0);
        PIERCE_CHARGE = s.comment("Alt: Carga gasta").defineInRange("pierce_charge", 18, 0, 1000000);
        PIERCE_COOLDOWN = s.comment("Alt: recarga (ticks)").defineInRange("pierce_cooldown_ticks", 60, 0, 6000);
        s.pop();
        s.comment("Manto de Raios (slot 3, liga/desliga): garras e grevas de energia").push("mantle");
        MANTLE_SPEED = s.comment("Velocidade a mais (0.3 = +30%)").defineInRange("speed_bonus", 0.3, 0.0, 5.0);
        MANTLE_ATTACK_SPEED = s.comment("Velocidade de ataque a mais (0.4 = +40%)").defineInRange("attack_speed_bonus", 0.4, 0.0, 5.0);
        MANTLE_PUNCH_DAMAGE = s.comment("Dano el\u00e9trico a mais em cada golpe").defineInRange("punch_damage", 3.0, 0.0, 1000.0);
        MANTLE_CHARGE = s.comment("Carga gasta por segundo ligado").defineInRange("charge_per_second", 2, 0, 100000);
        MANTLE_MANA = s.comment("Mana gasta por segundo ligado").defineInRange("mana_per_second", 1.0, 0.0, 10000.0);
        s.pop();
        s.comment("Campo Est\u00e1tico (slot 4, liga/desliga): quem entra fica lento e leva choques; Shift: tamb\u00e9m desvia proj\u00e9teis").push("static_field");
        FIELD_RADIUS = s.comment("Raio do campo (blocos)").defineInRange("radius", 5.0, 1.0, 32.0);
        FIELD_DAMAGE = s.comment("Dano do choque (uma vez por segundo)").defineInRange("damage", 1.5, 0.0, 1000.0);
        FIELD_CHARGE = s.comment("Carga gasta por segundo ligado").defineInRange("charge_per_second", 2, 0, 100000);
        FIELD_MANA = s.comment("Mana gasta por segundo ligado").defineInRange("mana_per_second", 1.0, 0.0, 10000.0);
        s.pop();
        s.comment("Feiti\u00e7os da obra: Keraunos (Alt 2 com o Manto), Esfera Derrubadora (Shift/Alt 3 com o Manto), Salim do Trov\u00e3o (Alt 4) e Nadaras (Shift 5)").push("arts");
        KERAUNOS_DAMAGE = s.comment("Keraunos: dano em quem estiver no caminho").defineInRange("keraunos_damage", 12.0, 0.0, 1000.0);
        KERAUNOS_DISTANCE = s.comment("Keraunos: alcance em vezes o do Passo Rel\u00e2mpago").defineInRange("keraunos_distance", 1.6, 1.0, 10.0);
        KERAUNOS_CHARGE = s.comment("Keraunos: Carga gasta").defineInRange("keraunos_charge", 45, 0, 1000000);
        ORB_MANA = s.comment("Esfera Derrubadora: mana de cada orbe").defineInRange("orb_mana", 8.0, 0.0, 100000.0);
        ORB_CHARGE = s.comment("Esfera Derrubadora: Carga gasta").defineInRange("orb_charge", 10, 0, 1000000);
        ORB_COOLDOWN = s.comment("Esfera Derrubadora: recarga (ticks)").defineInRange("orb_cooldown_ticks", 20, 0, 6000);
        ORB_DAMAGE = s.comment("Esfera Derrubadora: dano de cada orbe").defineInRange("orb_damage", 5.0, 0.0, 1000.0);
        ORB_PULL_RADIUS = s.comment("Esfera Derrubadora: raio do colapso que puxa (blocos)").defineInRange("orb_pull_radius", 5.0, 0.5, 32.0);
        BARRAGE_COUNT = s.comment("Esfera Derrubadora (Alt): orbes da rajada").defineInRange("barrage_count", 5, 1, 32);
        BARRAGE_CHARGE = s.comment("Esfera Derrubadora (Alt): Carga da rajada").defineInRange("barrage_charge", 35, 0, 1000000);
        BARRAGE_COOLDOWN = s.comment("Esfera Derrubadora (Alt): recarga da rajada (ticks)").defineInRange("barrage_cooldown_ticks", 100, 0, 6000);
        SALIM_MANA = s.comment("Salim do Trov\u00e3o: mana").defineInRange("salim_mana", 25.0, 0.0, 100000.0);
        SALIM_CHARGE = s.comment("Salim do Trov\u00e3o: Carga").defineInRange("salim_charge", 30, 0, 1000000);
        SALIM_COOLDOWN = s.comment("Salim do Trov\u00e3o: recarga (ticks)").defineInRange("salim_cooldown_ticks", 160, 0, 6000);
        SALIM_CHARGE_TICKS = s.comment("Salim do Trov\u00e3o: quanto tempo segurando at\u00e9 a carga m\u00e1xima (ticks)").defineInRange("salim_charge_ticks", 40, 1, 400);
        SALIM_MIN_DAMAGE = s.comment("Salim do Trov\u00e3o: dano sem carregar").defineInRange("salim_min_damage", 6.0, 0.0, 1000.0);
        SALIM_MAX_DAMAGE = s.comment("Salim do Trov\u00e3o: dano carregado").defineInRange("salim_max_damage", 18.0, 0.0, 1000.0);
        SALIM_RADIUS = s.comment("Salim do Trov\u00e3o: raio da explos\u00e3o carregada (blocos)").defineInRange("salim_radius", 6.0, 2.5, 32.0);
        NADARAS_CIRCLES = s.comment("Nadaras Rel\u00e2mpago: c\u00edrculos m\u00e1gicos").defineInRange("nadaras_circles", 5, 1, 16);
        NADARAS_DAMAGE = s.comment("Nadaras Rel\u00e2mpago: dano de cada raio").defineInRange("nadaras_damage", 5.0, 0.0, 1000.0);
        NADARAS_MANA = s.comment("Nadaras Rel\u00e2mpago: mana").defineInRange("nadaras_mana", 30.0, 0.0, 100000.0);
        NADARAS_CHARGE = s.comment("Nadaras Rel\u00e2mpago: Carga").defineInRange("nadaras_charge", 40, 0, 1000000);
        NADARAS_COOLDOWN = s.comment("Nadaras Rel\u00e2mpago: recarga (ticks)").defineInRange("nadaras_cooldown_ticks", 300, 0, 6000);
        s.pop();
        s.comment("Tempestade (slot 5): v\u00e1rios raios em volta; Alt: sustentada enquanto houver Carga").push("storm");
        STORM_RADIUS = s.comment("Raio da tempestade (blocos)").defineInRange("radius", 8.0, 2.0, 48.0);
        STORM_BOLTS = s.comment("Raios por tempestade").defineInRange("bolts", 6, 1, 64);
        STORM_INTERVAL = s.comment("Ticks entre um raio e outro").defineInRange("interval_ticks", 5, 1, 200);
        STORM_DAMAGE = s.comment("Dano de cada raio (em volta dele)").defineInRange("damage", 6.0, 0.0, 1000.0);
        STORM_MANA = s.comment("Mana gasta").defineInRange("mana", 40.0, 0.0, 100000.0);
        STORM_CHARGE = s.comment("Carga gasta").defineInRange("charge", 100, 0, 1000000);
        STORM_COOLDOWN = s.comment("Recarga (ticks)").defineInRange("cooldown_ticks", 400, 0, 72000);
        STORM_SUSTAIN_CHARGE = s.comment("Alt: Carga gasta por raio").defineInRange("sustain_charge_per_bolt", 8, 0, 100000);
        STORM_SUSTAIN_COOLDOWN = s.comment("Alt: recarga depois de parar (ticks)").defineInRange("sustain_cooldown_ticks", 200, 0, 72000);
        s.pop();
        s.pop();
        s.comment("Magia da transmuta\u00e7\u00e3o: Feiti\u00e7o do Sapo (slot 1) transforma o alvo na mira em sapo por um tempo").push("transmutation");
        HEX_RANGE = s.comment("Alcance do feiti\u00e7o (blocos)").defineInRange("frog_range", 20.0, 2.0, 128.0);
        HEX_MANA = s.comment("Mana gasta").defineInRange("frog_mana", 30.0, 0.0, 100000.0);
        HEX_COOLDOWN = s.comment("Recarga (ticks)").defineInRange("frog_cooldown_ticks", 200, 0, 72000);
        HEX_PLAYER_SECONDS = s.comment("Segundos que um jogador fica sapo").defineInRange("frog_player_seconds", 10, 1, 3600);
        HEX_MOB_SECONDS = s.comment("Segundos que um mob fica sapo").defineInRange("frog_mob_seconds", 30, 1, 36000);
        HEX_PLAYERS = s.comment("O feiti\u00e7o pega em jogadores (respeitando o PvP e os times do servidor)").define("frog_players", true);
        DISGUISE_MANA = s.comment("Disfarce (slot 2): mana gasta").defineInRange("disguise_mana", 35.0, 0.0, 100000.0);
        DISGUISE_SECONDS = s.comment("Disfarce: dura\u00e7\u00e3o (s)").defineInRange("disguise_seconds", 30, 1, 3600);
        DISGUISE_COOLDOWN = s.comment("Disfarce: recarga (ticks)").defineInRange("disguise_cooldown_ticks", 400, 0, 72000);
        SIZE_MANA = s.comment("Tamanho (slot 3): mana gasta para gigante ou min\u00fasculo").defineInRange("size_mana", 25.0, 0.0, 100000.0);
        SIZE_SECONDS = s.comment("Tamanho: dura\u00e7\u00e3o de gigante e min\u00fasculo (s)").defineInRange("size_seconds", 30, 1, 3600);
        SIZE_COOLDOWN = s.comment("Tamanho: recarga (ticks)").defineInRange("size_cooldown_ticks", 200, 0, 72000);
        SHRINK_MANA = s.comment("Tamanho (Alt): mana gasta para encolher o alvo").defineInRange("shrink_mana", 30.0, 0.0, 100000.0);
        SHRINK_SECONDS = s.comment("Tamanho (Alt): quanto tempo o alvo fica encolhido (s)").defineInRange("shrink_seconds", 15, 1, 3600);
        ALCHEMY_MANA = s.comment("Alquimia (slot 4): mana gasta para transmutar os blocos na mira").defineInRange("alchemy_mana", 30.0, 0.0, 100000.0);
        ALCHEMY_RADIUS = s.comment("Alquimia: raio da \u00e1rea transmutada (blocos)").defineInRange("alchemy_radius", 2, 0, 6);
        ALCHEMY_SECONDS = s.comment("Alquimia: quanto tempo os blocos ficam mudados, a ponte e a muralha duram (s)").defineInRange("alchemy_seconds", 20, 1, 3600);
        ALCHEMY_COOLDOWN = s.comment("Alquimia: recarga (ticks)").defineInRange("alchemy_cooldown_ticks", 100, 0, 72000);
        BRIDGE_MANA = s.comment("Alquimia (Shift): mana gasta na ponte de folhas").defineInRange("bridge_mana", 20.0, 0.0, 100000.0);
        BRIDGE_LENGTH = s.comment("Alquimia (Shift): comprimento da ponte (blocos)").defineInRange("bridge_length", 16, 2, 64);
        WALL_MANA = s.comment("Alquimia (Alt): mana gasta na muralha de pedra").defineInRange("wall_mana", 25.0, 0.0, 100000.0);
        GOLEM_MANA = s.comment("Golem de Mat\u00e9ria (slot 5): mana gasta").defineInRange("golem_mana", 50.0, 0.0, 100000.0);
        GOLEM_SECONDS = s.comment("Golem de Mat\u00e9ria: quanto tempo o aliado dura (s)").defineInRange("golem_seconds", 60, 1, 3600);
        GOLEM_COOLDOWN = s.comment("Golem de Mat\u00e9ria: recarga (ticks)").defineInRange("golem_cooldown_ticks", 600, 0, 72000);
        s.pop();
        s.comment("Magia da luz. Radi\u00e2ncia: a mana volta mais r\u00e1pido em lugares claros e mais devagar no escuro").push("light");
        RADIANCE_DARK = s.comment("Radi\u00e2ncia no escuro total (multiplica a recupera\u00e7\u00e3o de mana)").defineInRange("radiance_dark", 0.5, 0.0, 10.0);
        RADIANCE_BRIGHT = s.comment("Radi\u00e2ncia na luz m\u00e1xima (sol, tochas)").defineInRange("radiance_bright", 1.5, 0.0, 10.0);
        LIGHT_ARROW_MANA = s.comment("Flecha de Luz (slot 1): mana da lan\u00e7a segurada").defineInRange("arrow_mana", 12.0, 0.0, 100000.0);
        LIGHT_ARROW_DAMAGE = s.comment("Flecha de Luz (Shift): dano de cada lan\u00e7a da rajada").defineInRange("spear_damage", 3.0, 0.0, 1000.0);
        LIGHT_ARROW_RANGE = s.comment("Flecha de Luz: alcance da mira e das agulhas (blocos)").defineInRange("arrow_range", 32.0, 4.0, 128.0);
        SPEAR_COUNT = s.comment("Flecha de Luz (Shift): quantas lan\u00e7as aparecem atr\u00e1s do mago").defineInRange("spear_count", 5, 1, 16);
        LIGHT_ARROW_COOLDOWN = s.comment("Flecha de Luz e agulhas: recarga (ticks)").defineInRange("arrow_cooldown_ticks", 25, 0, 72000);
        VOLLEY_MANA = s.comment("Flecha de Luz (Shift): mana da rajada de lan\u00e7as").defineInRange("volley_mana", 20.0, 0.0, 100000.0);
        HELD_SPEAR_MIN_DAMAGE = s.comment("Flecha de Luz (tecla): dano da lan\u00e7a solta logo de cara").defineInRange("held_spear_min_damage", 5.0, 0.0, 1000.0);
        HELD_SPEAR_DAMAGE = s.comment("Flecha de Luz (tecla): dano da lan\u00e7a carregada (segurando 1,5 s)").defineInRange("held_spear_damage", 12.0, 0.0, 1000.0);
        BLADE_MANA = s.comment("Flecha de Luz (Alt): mana da Espada de Luz empunhada").defineInRange("blade_mana", 35.0, 0.0, 100000.0);
        BLADE_DAMAGE = s.comment("Katana de Luz: dano extra na Radi\u00e2ncia m\u00e1xima (a base \u00e9 6, como a espada de ferro; no escuro n\u00e3o soma nada)")
                .defineInRange("blade_bonus_damage", 4.0, 0.0, 1000.0);
        BLADE_SECONDS = s.comment("Espada de Luz: quanto tempo ela dura na m\u00e3o (s)").defineInRange("blade_seconds", 30, 1, 3600);
        BLADE_COOLDOWN = s.comment("Espada de Luz: recarga (ticks), contada a partir de quando ela aparece").defineInRange("blade_cooldown_ticks", 900, 0, 72000);
        LIGHT_STEP_MANA = s.comment("Passo de Luz (slot 2): mana gasta").defineInRange("step_mana", 10.0, 0.0, 100000.0);
        LIGHT_STEP_RANGE = s.comment("Passo de Luz: alcance (blocos)").defineInRange("step_range", 24.0, 2.0, 128.0);
        LIGHT_STEP_COOLDOWN = s.comment("Passo de Luz: recarga (ticks)").defineInRange("step_cooldown_ticks", 20, 0, 72000);
        BEHIND_MANA = s.comment("Passo de Luz (Shift): mana para aparecer nas costas do alvo").defineInRange("behind_mana", 15.0, 0.0, 100000.0);
        REFLEX_MANA = s.comment("Passo de Luz (Alt): mana do Reflexo de Luz").defineInRange("reflex_mana", 25.0, 0.0, 100000.0);
        REFLEX_SECONDS = s.comment("Reflexo de Luz: dura\u00e7\u00e3o (s)").defineInRange("reflex_seconds", 5, 1, 600);
        REFLEX_DODGES = s.comment("Reflexo de Luz: quantos golpes desvia").defineInRange("reflex_dodges", 3, 1, 100);
        REFLEX_COOLDOWN = s.comment("Reflexo de Luz: recarga (ticks)").defineInRange("reflex_cooldown_ticks", 200, 0, 72000);
        SWORDS_MANA = s.comment("Espadas do Julgamento (slot 3): mana gasta").defineInRange("swords_mana", 30.0, 0.0, 100000.0);
        SWORDS_COUNT = s.comment("Espadas: quantas giram em volta").defineInRange("swords_count", 3, 1, 12);
        SWORDS_DAMAGE = s.comment("Espadas: dano de cada espada").defineInRange("swords_damage", 6.0, 0.0, 1000.0);
        SWORDS_RANGE = s.comment("Espadas: dist\u00e2ncia em que elas procuram inimigos (blocos)").defineInRange("swords_range", 16.0, 2.0, 64.0);
        SWORDS_SECONDS = s.comment("Espadas: quanto tempo elas esperam por um inimigo (s)").defineInRange("swords_seconds", 15, 1, 600);
        SWORDS_COOLDOWN = s.comment("Espadas: recarga (ticks)").defineInRange("swords_cooldown_ticks", 160, 0, 72000);
        RAIN_MANA = s.comment("Espadas (Shift): mana da chuva de espadas").defineInRange("rain_mana", 45.0, 0.0, 100000.0);
        RAIN_COUNT = s.comment("Espadas (Shift): quantas espadas caem").defineInRange("rain_count", 8, 1, 64);
        SHIELD_MANA = s.comment("Espadas (Alt): mana do escudo de espadas").defineInRange("shield_mana", 35.0, 0.0, 100000.0);
        SHIELD_SECONDS = s.comment("Espadas (Alt): quanto tempo o escudo dura (s)").defineInRange("shield_seconds", 6, 1, 600);
        HEAL_MANA = s.comment("Luz Curativa (slot 4): mana gasta").defineInRange("heal_mana", 30.0, 0.0, 100000.0);
        HEAL_AMOUNT = s.comment("Luz Curativa: vida curada (2 = um cora\u00e7\u00e3o)").defineInRange("heal_amount", 8.0, 0.0, 1000.0);
        HEAL_COOLDOWN = s.comment("Luz Curativa: recarga (ticks)").defineInRange("heal_cooldown_ticks", 200, 0, 72000);
        HEAL_AROUND_MANA = s.comment("Luz Curativa (Shift): mana para curar quem est\u00e1 em volta").defineInRange("heal_around_mana", 45.0, 0.0, 100000.0);
        HEAL_AROUND_AMOUNT = s.comment("Luz Curativa (Shift): vida curada em cada um").defineInRange("heal_around_amount", 6.0, 0.0, 1000.0);
        HEAL_RADIUS = s.comment("Luz Curativa (Shift e Alt): raio (blocos)").defineInRange("heal_radius", 8.0, 1.0, 64.0);
        PURIFY_MANA = s.comment("Luz Curativa (Alt): mana da purifica\u00e7\u00e3o").defineInRange("purify_mana", 35.0, 0.0, 100000.0);
        PURIFY_DAMAGE = s.comment("Luz Curativa (Alt): dano nos mortos-vivos").defineInRange("purify_damage", 6.0, 0.0, 1000.0);
        PURIFY_COOLDOWN = s.comment("Luz Curativa (Alt): recarga (ticks)").defineInRange("purify_cooldown_ticks", 300, 0, 72000);
        BELL_MANA = s.comment("Clar\u00e3o (slot 5): mana do Sino de Luz").defineInRange("bell_mana", 40.0, 0.0, 100000.0);
        BELL_SECONDS = s.comment("Sino de Luz: quanto tempo protege (s)").defineInRange("bell_seconds", 8, 1, 600);
        BELL_HP = s.comment("Sino de Luz: quanto dano de fora ele aguenta antes de quebrar").defineInRange("bell_hp", 40.0, 1.0, 100000.0);
        BELL_BURST_DAMAGE = s.comment("Sino de Luz: dano do clar\u00e3o quando ele se parte").defineInRange("bell_burst_damage", 4.0, 0.0, 1000.0);
        BELL_COOLDOWN = s.comment("Sino de Luz: recarga (ticks)").defineInRange("bell_cooldown_ticks", 400, 0, 72000);
        FLASH_RADIUS = s.comment("Sino de Luz: raio do clar\u00e3o quando ele se parte (blocos)").defineInRange("flash_radius", 8.0, 1.0, 64.0);
        FLASH_SECONDS = s.comment("Sino de Luz: quanto tempo dura a cegueira e a lentid\u00e3o do clar\u00e3o (s)").defineInRange("flash_seconds", 4, 1, 600);
        PILLAR_MANA = s.comment("Clar\u00e3o (Alt): mana do pilar de luz").defineInRange("pillar_mana", 80.0, 0.0, 100000.0);
        PILLAR_DAMAGE = s.comment("Clar\u00e3o (Alt): dano do pilar").defineInRange("pillar_damage", 16.0, 0.0, 1000.0);
        PILLAR_RADIUS = s.comment("Clar\u00e3o (Alt): raio do pilar (blocos)").defineInRange("pillar_radius", 3.0, 0.5, 16.0);
        STORED_LIGHT_CAP = s.comment("Luz represada: dano m\u00e1ximo que cai de uma vez quando o Chrono Stasis acaba").defineInRange("stored_light_cap", 30.0, 0.0, 1000.0);
        FORM_START_MANA = s.comment("Forma de Luz: mana para ligar").defineInRange("light_form_start_mana", 10.0, 0.0, 100000.0);
        FORM_MANA = s.comment("Forma de Luz: mana gasta por segundo ligada (conjunto do Rei Mago: metade)").defineInRange("light_form_mana_per_second", 3.0, 0.0, 10000.0);
        FORM_COOLDOWN = s.comment("Forma de Luz: recarga depois de desligar (ticks)").defineInRange("light_form_cooldown_ticks", 100, 0, 72000);
        FULGOR_DAMAGE = s.comment("Fulgor: dano de luz extra por acumulo (0.06 = +6%)").defineInRange("fulgor_damage", 0.06, 0.0, 1.0);
        FULGOR_COOLDOWN = s.comment("Fulgor: recarga menor por acumulo (0.04 = -4%)").defineInRange("fulgor_cooldown", 0.04, 0.0, 0.19);
        SOLAR_RADIUS = s.comment("Explos\u00e3o Solar: raio (blocos)").defineInRange("solar_radius", 6.0, 1.0, 32.0);
        SOLAR_DAMAGE = s.comment("Explos\u00e3o Solar: dano base").defineInRange("solar_damage", 4.0, 0.0, 1000.0);
        SOLAR_DAMAGE_PER_FULGOR = s.comment("Explos\u00e3o Solar: dano extra por Fulgor").defineInRange("solar_damage_per_fulgor", 2.0, 0.0, 1000.0);
        SOLAR_HEAL = s.comment("Explos\u00e3o Solar: cura base (meios cora\u00e7\u00f5es)").defineInRange("solar_heal", 2.0, 0.0, 1000.0);
        SOLAR_HEAL_PER_FULGOR = s.comment("Explos\u00e3o Solar: cura extra por Fulgor").defineInRange("solar_heal_per_fulgor", 1.0, 0.0, 1000.0);
        PILLAR_COOLDOWN = s.comment("Clar\u00e3o (Alt): recarga (ticks)").defineInRange("pillar_cooldown_ticks", 600, 0, 72000);
        s.pop();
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
        s.comment("Swallowtail: artefato que armazena Time (clique direito guarda, Shift + clique direito devolve)").push("swallowtail");
        SWALLOW_CAPACITY = s.comment("Capacidade de Time armazenado").defineInRange("capacity", 5000, 1, 10000000);
        SWALLOW_TRANSFER = s.comment("Time que passa por clique").defineInRange("transfer_per_use", 100, 1, 100000);
        s.pop();
        s.comment("Ressurrei\u00e7\u00e3o do Tempo: ao morrer com Swallowtails guardando Time suficiente, o jogador volta e TODO o Time delas \u00e9 gasto").push("resurrection");
        RESURRECTION_ENABLED = s.comment("Ligada").define("enabled", true);
        RESURRECTION_MIN_TIME = s.comment("Time m\u00ednimo guardado nas Swallowtails (somadas) para ressuscitar").defineInRange("min_time", 1500, 1, 10000000);
        RESURRECTION_PROTECTION_SECONDS = s.comment("Segundos de prote\u00e7\u00e3o depois de voltar (resist\u00eancia, regenera\u00e7\u00e3o e resist\u00eancia ao fogo)").defineInRange("protection_seconds", 5, 0, 120);
        s.pop();
        s.comment("Conjunto do Rei Mago: b\u00f4nus s\u00f3 para quem j\u00e1 despertou a magia do tempo").push("wizard_king");
        STAR_TIME_REGEN = s.comment("Estrela: Time ganho a cada vez que o Time regenera (1 = normal, 2 = o dobro)").defineInRange("star_time_regen", 2, 1, 100);
        ROBE_MANA_BONUS = s.comment("Manto: mana m\u00e1xima a mais").defineInRange("robe_mana_bonus", 250.0, 0.0, 100000.0);
        ROBE_REGEN_BONUS = s.comment("Manto: regenera\u00e7\u00e3o de mana a mais (0.5 = +50%)").defineInRange("robe_regen_bonus", 0.5, 0.0, 10.0);
        LEGS_TIME_DISCOUNT = s.comment("Vestes: desconto no Time gasto pelas magias (0.25 = 25% a menos)").defineInRange("legs_time_discount", 0.25, 0.0, 1.0);
        BOOTS_NO_FALL = s.comment("Botas: sem dano de queda").define("boots_no_fall", true);
        ROBE_SHOCK_DAMAGE = s.comment("Manto (rel\u00e2mpago): choque em quem bate corpo a corpo").defineInRange("robe_shock_damage", 2.0, 0.0, 1000.0);
        s.pop();
        s.comment("Mana e Time (sem o Block Clover, o mod tem os seus próprios)").push("resources");
        MAX_MANA = s.comment("Mana máxima").defineInRange("max_mana", 500.0, 1.0, 100000.0);
        MANA_REGEN = s.comment("Mana recuperada por segundo").defineInRange("mana_regen", 10.0, 0.0, 10000.0);
        MAX_TIME = s.comment("Time máximo").defineInRange("max_time", 1000, 1, 1000000);
        TIME_REGEN_TICKS = s.comment("Ticks para ganhar 1 de Time parado no tempo (0 = sem regeneração)").defineInRange("time_regen_ticks", 20, 0, 72000);
        s.pop();
        s.comment("Chrono Stasis: tecla de Chrono Stasis arma o soco; com Shift, arremessa a esfera").push("stasis");
        STASIS_SECONDS = s.comment("Duração do congelamento (s)").defineInRange("seconds", 5.0, 0.5, 600.0);
        PUNCH_MANA = s.comment("Mana gasta pelo soco").defineInRange("punch_mana", 15.0, 0.0, 100000.0);
        PUNCH_TIME = s.comment("Time gasto pelo soco").defineInRange("punch_time", 20, 0, 1000000);
        PUNCH_ARMED_SECONDS = s.comment("Quanto tempo o soco fica armado esperando o acerto (s)").defineInRange("punch_armed_seconds", 5.0, 0.5, 60.0);
        THROW_MANA = s.comment("Mana gasta pelo arremesso").defineInRange("throw_mana", 15.0, 0.0, 100000.0);
        THROW_TIME = s.comment("Time gasto pelo arremesso").defineInRange("throw_time", 20, 0, 1000000);
        THROW_COOLDOWN_TICKS = s.comment("Recarga do arremesso (ticks)").defineInRange("throw_cooldown_ticks", 60, 0, 6000);
        THROW_SPEED = s.comment("Velocidade da esfera").defineInRange("throw_speed", 1.6, 0.2, 5.0);
        s.pop();
        s.comment("Time Steal: tecla de Time Steal arma o soco; Shift arremessa a esfera; Alt apodrece o alvo na mira").push("steal");
        STEAL_PUNCH_MANA = s.comment("Mana gasta pelo soco").defineInRange("punch_mana", 10.0, 0.0, 100000.0);
        STEAL_PUNCH_DAMAGE = s.comment("Dano extra do soco").defineInRange("punch_damage", 4.0, 0.0, 1000.0);
        STEAL_PUNCH_TIME = s.comment("Time ganho pelo soco").defineInRange("punch_time", 15, 0, 1000000);
        STEAL_THROW_MANA = s.comment("Mana gasta pela esfera").defineInRange("throw_mana", 15.0, 0.0, 100000.0);
        STEAL_THROW_FRACTION = s.comment("Fra\u00e7\u00e3o da vida atual que a esfera drena").defineInRange("throw_fraction", 0.5, 0.0, 1.0);
        STEAL_THROW_CAP = s.comment("Vida m\u00e1xima drenada pela esfera").defineInRange("throw_cap", 10.0, 0.0, 1000.0);
        STEAL_TIME_PER_HP = s.comment("Time ganho por ponto de vida drenado pela esfera").defineInRange("time_per_hp", 2.0, 0.0, 1000.0);
        ROT_MANA = s.comment("Mana gasta pelo apodrecimento").defineInRange("rot_mana", 20.0, 0.0, 100000.0);
        ROT_DAMAGE = s.comment("Dano total do apodrecimento").defineInRange("rot_damage", 8.0, 0.0, 1000.0);
        ROT_TIME = s.comment("Time total ganho com o apodrecimento").defineInRange("rot_time", 20, 0, 1000000);
        ROT_SECONDS = s.comment("Dura\u00e7\u00e3o do apodrecimento (s)").defineInRange("rot_seconds", 3.0, 0.5, 60.0);
        ROT_REACH = s.comment("Alcance do apodrecimento (blocos)").defineInRange("rot_reach", 6.0, 1.0, 64.0);
        ROT_COOLDOWN_TICKS = s.comment("Recarga do apodrecimento (ticks)").defineInRange("rot_cooldown_ticks", 100, 0, 6000);
        s.pop();
        s.comment("Time Hop (tecla de Time Hop): salto curto no tempo para frente").push("hop");
        HOP_DISTANCE = s.comment("Dist\u00e2ncia m\u00e1xima do salto (blocos)").defineInRange("distance", 8.0, 1.0, 64.0);
        HOP_MANA = s.comment("Mana gasta").defineInRange("mana", 10.0, 0.0, 100000.0);
        HOP_TIME = s.comment("Time gasto").defineInRange("time", 15, 0, 1000000);
        HOP_COOLDOWN_TICKS = s.comment("Recarga (ticks)").defineInRange("cooldown_ticks", 40, 0, 6000);
        s.pop();
        s.comment("Zona do tempo (tecla de zona liga/desliga): esfera em volta do jogador que para os proj\u00e9teis e os desfaz").push("zone");
        ZONE_RADIUS = s.comment("Raio da zona (blocos)").defineInRange("radius", 4.0, 1.0, 32.0);
        ZONE_MANA_PER_SECOND = s.comment("Mana gasta por segundo com a zona ligada").defineInRange("mana_per_second", 3.0, 0.0, 10000.0);
        ZONE_DISSOLVE_TICKS = s.comment("Quanto tempo um proj\u00e9til fica parado antes de se desfazer (ticks)").defineInRange("dissolve_ticks", 40, 1, 6000);
        s.pop();
        s.comment("Chrono Stasis Grigora (tecla de Grigora): congela todos em volta; com Alt, sustentado").push("grigora");
        GRIGORA_RADIUS = s.comment("Raio (blocos)").defineInRange("radius", 6.0, 1.0, 32.0);
        GRIGORA_MANA = s.comment("Mana gasta").defineInRange("mana", 40.0, 0.0, 100000.0);
        GRIGORA_TIME = s.comment("Time gasto").defineInRange("time", 60, 0, 1000000);
        GRIGORA_COOLDOWN_TICKS = s.comment("Recarga (ticks)").defineInRange("cooldown_ticks", 200, 0, 72000);
        s.pop();
        s.comment("Sustentado (Alt + Chrono Stasis arremessado, Alt + Grigora): os alvos ficam congelados at\u00e9 desligar a combat bar, lan\u00e7ar de novo com Alt ou acabar a mana (que n\u00e3o regenera enquanto durar)").push("sustain");
        SUSTAIN_MANA_PER_SECOND = s.comment("Mana gasta por segundo por alvo segurado").defineInRange("mana_per_second", 5.0, 0.0, 10000.0);
        SUSTAIN_RANGE = s.comment("Dist\u00e2ncia m\u00e1xima at\u00e9 o alvo (blocos)").defineInRange("range", 24.0, 2.0, 128.0);
        s.pop();
        s.comment("Tempo avan\u00e7ado: quando o Chrono Stasis acaba sozinho, quem congelou paga Time pela vida do alvo; se o Time cobre a vida toda, o alvo vira p\u00f3. Chefes s\u00f3 levam dano").push("aging");
        AGING_ENABLED = s.define("enabled", true);
        AGING_PLAYERS = s.comment("Jogadores tamb\u00e9m envelhecem").define("players", true);
        AGING_TIME_PER_HP = s.comment("Time por ponto de vida do alvo").defineInRange("time_per_hp", 3.0, 0.1, 1000.0);
        AGING_BOSS_FRACTION = s.comment("Dano m\u00e1ximo em chefes, em fra\u00e7\u00e3o da vida m\u00e1xima").defineInRange("boss_fraction", 0.2, 0.0, 1.0);
        s.pop();
        SERVER_SPEC = s.build();

        ModConfigSpec.Builder c = new ModConfigSpec.Builder();
        c.comment("Visual e HUD (só neste computador)").push("visual");
        BUBBLE_ENTRY = c.comment("A bolha nasce com um clarão e os anéis entram girando").define("bubble_entry", true);
        BUBBLE_RIPPLES = c.comment("Golpes num alvo congelado fazem uma onda na bolha").define("bubble_ripples", true);
        BUBBLE_SHATTER = c.comment("No fim, a bolha se parte em cacos (false = só encolhe)").define("bubble_shatter", true);
        SECOND_RING = c.comment("Segundo anel de numerais, inclinado para o outro lado").define("second_ring", false);
        SPHERE_SCALE = c.comment("Tamanho da bolha em relação ao corpo").defineInRange("sphere_scale", 1.0, 0.3, 3.0);
        GRIMOIRE_3D = c.comment("Mostrar o grim\u00f3rio em 3D (cilindro de p\u00e1ginas) flutuando ao lado de quem o segura ou est\u00e1 em modo de combate").define("grimoire_3d", true);
        GRIMOIRE_SIDE = c.comment("Grim\u00f3rio 3D: deslocamento lateral em blocos (negativo = lado direito do jogador)").defineInRange("grimoire_side", -0.85, -3.0, 3.0);
        GRIMOIRE_HEIGHT = c.comment("Grim\u00f3rio 3D: altura em rela\u00e7\u00e3o aos p\u00e9s, em blocos").defineInRange("grimoire_height", 1.15, 0.0, 4.0);
        GRIMOIRE_FRONT = c.comment("Grim\u00f3rio 3D: deslocamento para frente (negativo = atr\u00e1s), em blocos").defineInRange("grimoire_front", 0.15, -3.0, 3.0);
        GRIMOIRE_SCALE = c.comment("Grim\u00f3rio 3D: tamanho (1 = normal)").defineInRange("grimoire_scale", 1.0, 0.2, 4.0);
        HUD_POSITION = c.comment("Onde ficam as barras de mana e Time: top_right (canto superior direito, abaixo dos efeitos) ou top_left")
                .define("hud_position", "top_right", o -> "top_right".equals(o) || "top_left".equals(o));
        SHOW_HUD = c.comment("Mostrar as barras de mana e Time").define("show_hud", true);
        COMBAT_SLOTS = c.comment("Magias da combat bar, na ordem das teclas 1 a 5. Valores: stasis, steal, hop, zone, grigora")
                .defineList("combat_slots", java.util.List.of("stasis", "steal", "hop", "zone", "grigora"),
                        () -> "stasis", o -> o instanceof String name && CombatSlots.spellOf(name) >= 0);
        COMBAT_BAR_POSITION = c.comment("Onde fica a combat bar (coluna de 5 slots): right (borda direita da tela) ou left (borda esquerda)")
                .define("combat_bar_position", "right", o -> "right".equals(o) || "left".equals(o));
        c.pop();
        CLIENT_SPEC = c.build();

    }

    private Config() {
    }

    public static float f(ModConfigSpec.DoubleValue v) {
        return v.get().floatValue();
    }
}
