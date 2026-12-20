package com.gabriel.chronobubble;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Valores da Magia Espacial (seção {@code [spatial]} da config sincronizada). */
public final class SpatialConfig {
    public static ModConfigSpec.DoubleValue CUT_MANA;
    public static ModConfigSpec.DoubleValue CUT_DAMAGE;
    public static ModConfigSpec.DoubleValue CUT_RANGE;
    public static ModConfigSpec.DoubleValue CUT_PIERCE;
    public static ModConfigSpec.IntValue CUT_COOLDOWN;
    public static ModConfigSpec.IntValue CUT_ERASE_LIMIT;
    public static ModConfigSpec.IntValue CUT_WINDUP;
    public static ModConfigSpec.DoubleValue ORBS_MANA, ORBS_DAMAGE, ORBS_SPEED, ORBS_TURN_DEGREES, GUARD_MANA, GUARD_RADIUS, FOCUS_MANA;
    public static ModConfigSpec.DoubleValue PRISM_MANA, PRISM_DAMAGE, PRISM_WIDTH, PRISM_HEIGHT, PRISM_LENGTH, BIG_CUBE_MANA, BIG_CUBE_DAMAGE;
    public static ModConfigSpec.IntValue PRISM_WINDUP, PRISM_ERASE_LIMIT, PRISM_COOLDOWN, BIG_CUBE_SIZE, BIG_CUBE_RANGE, BIG_CUBE_FRAGMENTS,
            BIG_CUBE_WINDUP, BIG_CUBE_ERASE_LIMIT, BIG_CUBE_COOLDOWN;
    public static ModConfigSpec.DoubleValue PRISON_MANA;
    public static ModConfigSpec.IntValue PRISON_TICKS, PRISON_RANGE, PRISON_COOLDOWN;
    public static ModConfigSpec.DoubleValue BARRIER_MANA_PER_SECOND, BARRIER_RADIUS, DISSIPATE_MANA;
    public static ModConfigSpec.IntValue DISSIPATE_SIZE, DISSIPATE_RANGE, DISSIPATE_COOLDOWN;
    public static ModConfigSpec.DoubleValue PORTAL_MANA;
    public static ModConfigSpec.IntValue PORTAL_OPEN_TICKS, PORTAL_COOLDOWN;
    public static ModConfigSpec.DoubleValue THIRD_MANA, THIRD_RADIUS, CALL_MANA;
    public static ModConfigSpec.IntValue THIRD_RANGE, THIRD_TICKS, THIRD_COOLDOWN, THIRD_SWEEP_INTERVAL, CALL_COOLDOWN;
    public static ModConfigSpec.DoubleValue DELETE_MANA, DELETE_BASE_DAMAGE, DELETE_DAMAGE_PER_FRAGMENT, DELETE_BASE_RADIUS, DELETE_RADIUS_PER_FRAGMENT, DELETE_MAX_RADIUS;
    public static ModConfigSpec.IntValue DELETE_ERASE_LIMIT, DELETE_WINDUP, DELETE_COOLDOWN;
    public static ModConfigSpec.IntValue ORBS_COUNT, ORBS_RANGE, ORBS_LIFE, ORBS_COOLDOWN, GUARD_TICKS, GUARD_COOLDOWN, FOCUS_RANGE, FOCUS_COOLDOWN;
    public static ModConfigSpec.DoubleValue STEP_MANA;
    public static ModConfigSpec.IntValue STEP_RANGE;
    public static ModConfigSpec.IntValue STEP_COOLDOWN;
    public static ModConfigSpec.DoubleValue SEQUENCE_MANA;
    public static ModConfigSpec.IntValue SEQUENCE_BASE;
    public static ModConfigSpec.IntValue SEQUENCE_MAX_EXTRA;
    public static ModConfigSpec.DoubleValue SEQUENCE_STEP;
    public static ModConfigSpec.IntValue SEQUENCE_INTERVAL;
    public static ModConfigSpec.IntValue SEQUENCE_COOLDOWN;
    public static ModConfigSpec.IntValue FRAGMENTS_MAX;
    public static ModConfigSpec.IntValue FRAGMENTS_GRACE;
    public static ModConfigSpec.IntValue FRAGMENTS_DECAY_INTERVAL;
    public static ModConfigSpec.BooleanValue ERASE_BLOCKS;
    public static ModConfigSpec.IntValue ERASE_RETURN_SECONDS;
    public static ModConfigSpec.IntValue ERASE_RETURN_SPREAD;

    private SpatialConfig() {
    }

    static void define(ModConfigSpec.Builder s) {
        s.comment("Magia Espacial: cortes que recortam o espa\u00e7o (e os blocos, que voltam sozinhos) e os Fragmentos de Espa\u00e7o")
                .push("spatial");
        CUT_MANA = s.comment("Mana do Corte Espacial").defineInRange("cut_mana", 12.0, 0.0, 1000.0);
        CUT_DAMAGE = s.comment("Dano do Corte Espacial").defineInRange("cut_damage", 11.0, 0.0, 1000.0);
        CUT_RANGE = s.comment("Alcance do Corte Espacial (blocos)").defineInRange("cut_range", 6.25, 1.0, 32.0);
        CUT_PIERCE = s.comment("Parte do dano que ignora a armadura (0 a 1)").defineInRange("cut_pierce", 0.5, 0.0, 1.0);
        CUT_COOLDOWN = s.comment("Recarga do Corte Espacial (ticks)").defineInRange("cut_cooldown", 16, 0, 72000);
        CUT_ERASE_LIMIT = s.comment("Blocos que um corte pode apagar").defineInRange("cut_erase_limit", 6, 0, 64);
        CUT_WINDUP = s.comment("Ticks de tens\u00e3o antes do Corte Espacial estalar (o dano sai no estalo; 0 = na hora)").defineInRange("cut_windup", 5, 0, 40);
        ORBS_MANA = s.comment("Mana da Revoada (Orbes do Arcanjo)").defineInRange("orbs_mana", 25.0, 0.0, 1000.0);
        ORBS_COUNT = s.comment("Orbes por lan\u00e7amento").defineInRange("orbs_count", 12, 1, 32);
        ORBS_DAMAGE = s.comment("Dano de cada mordida de orbe").defineInRange("orbs_damage", 2.0, 0.0, 1000.0);
        ORBS_RANGE = s.comment("Alcance da busca da Revoada (blocos)").defineInRange("orbs_range", 16, 1, 64);
        ORBS_SPEED = s.comment("Velocidade dos orbes (blocos por tick)").defineInRange("orbs_speed", 0.7, 0.1, 3.0);
        ORBS_TURN_DEGREES = s.comment("Quanto um orbe vira por tick em dire\u00e7\u00e3o ao alvo (graus)").defineInRange("orbs_turn_degrees", 18.0, 1.0, 180.0);
        ORBS_LIFE = s.comment("Ticks de voo de um orbe antes de se desfazer").defineInRange("orbs_life", 60, 5, 600);
        ORBS_COOLDOWN = s.comment("Recarga da Revoada (ticks)").defineInRange("orbs_cooldown", 60, 0, 72000);
        GUARD_MANA = s.comment("Mana da Guarda dos Orbes (Shift)").defineInRange("guard_mana", 30.0, 0.0, 1000.0);
        GUARD_TICKS = s.comment("Ticks em que os orbes ficam em volta do mago").defineInRange("guard_ticks", 100, 10, 72000);
        GUARD_RADIUS = s.comment("Dist\u00e2ncia em que a Guarda ataca quem chega perto (blocos)").defineInRange("guard_radius", 4.0, 1.0, 32.0);
        GUARD_COOLDOWN = s.comment("Recarga da Guarda (ticks)").defineInRange("guard_cooldown", 200, 0, 72000);
        FOCUS_MANA = s.comment("Mana do Foco (Alt)").defineInRange("focus_mana", 35.0, 0.0, 1000.0);
        FOCUS_RANGE = s.comment("Alcance da mira do Foco (blocos)").defineInRange("focus_range", 24, 1, 64);
        FOCUS_COOLDOWN = s.comment("Recarga do Foco (ticks)").defineInRange("focus_cooldown", 100, 0, 72000);
        PRISM_MANA = s.comment("Mana do Sacrif\u00edcio do Cubo (poliedro, toque)").defineInRange("prism_mana", 30.0, 0.0, 1000.0);
        PRISM_DAMAGE = s.comment("Dano do poliedro").defineInRange("prism_damage", 12.0, 0.0, 1000.0);
        PRISM_WIDTH = s.comment("Largura do poliedro (blocos)").defineInRange("prism_width", 3.0, 1.0, 9.0);
        PRISM_HEIGHT = s.comment("Altura do poliedro (blocos)").defineInRange("prism_height", 3.0, 1.0, 9.0);
        PRISM_LENGTH = s.comment("Comprimento do poliedro (blocos)").defineInRange("prism_length", 15.0, 1.0, 48.0);
        PRISM_WINDUP = s.comment("Ticks de tens\u00e3o antes do poliedro estalar (0 = na hora)").defineInRange("prism_windup", 8, 0, 60);
        PRISM_ERASE_LIMIT = s.comment("M\u00e1ximo de blocos que o poliedro pode apagar (inclinado, a caixa 3\u00d73\u00d715 cobre at\u00e9 ~160)").defineInRange("prism_erase_limit", 200, 0, 1000);
        PRISM_COOLDOWN = s.comment("Recarga do poliedro (ticks)").defineInRange("prism_cooldown", 100, 0, 72000);
        BIG_CUBE_MANA = s.comment("Mana do cubo grande (Alt)").defineInRange("big_cube_mana", 40.0, 0.0, 1000.0);
        BIG_CUBE_SIZE = s.comment("Lado do cubo grande (blocos, \u00edmpar)").defineInRange("big_cube_size", 5, 1, 15);
        BIG_CUBE_RANGE = s.comment("Alcance da mira do cubo grande (blocos)").defineInRange("big_cube_range", 12, 1, 64);
        BIG_CUBE_FRAGMENTS = s.comment("Fragmentos de Espa\u00e7o que o cubo grande gasta").defineInRange("big_cube_fragments", 3, 0, 64);
        BIG_CUBE_WINDUP = s.comment("Ticks de tens\u00e3o do cubo grande").defineInRange("big_cube_windup", 16, 0, 100);
        BIG_CUBE_DAMAGE = s.comment("Dano do cubo grande").defineInRange("big_cube_damage", 18.0, 0.0, 1000.0);
        BIG_CUBE_ERASE_LIMIT = s.comment("Blocos que o cubo grande pode apagar").defineInRange("big_cube_erase_limit", 125, 0, 3375);
        BIG_CUBE_COOLDOWN = s.comment("Recarga do cubo grande (ticks)").defineInRange("big_cube_cooldown", 240, 0, 72000);
        PRISON_MANA = s.comment("Mana da pris\u00e3o de vidro (Shift do Cubo)").defineInRange("prison_mana", 35.0, 0.0, 1000.0);
        PRISON_TICKS = s.comment("Ticks que o alvo fica preso").defineInRange("prison_ticks", 80, 10, 72000);
        PRISON_RANGE = s.comment("Alcance da mira da pris\u00e3o (blocos)").defineInRange("prison_range", 12, 1, 64);
        PRISON_COOLDOWN = s.comment("Recarga da pris\u00e3o (ticks)").defineInRange("prison_cooldown", 300, 0, 72000);
        BARRIER_MANA_PER_SECOND = s.comment("Mana por segundo da barreira do Dom\u00ednio do Espa\u00e7o (ligada)").defineInRange("barrier_mana_per_second", 3.0, 0.0, 1000.0);
        BARRIER_RADIUS = s.comment("Raio da barreira (blocos)").defineInRange("barrier_radius", 3.0, 1.0, 16.0);
        DISSIPATE_MANA = s.comment("Mana do Dissipar (Shift do Dom\u00ednio)").defineInRange("dissipate_mana", 25.0, 0.0, 1000.0);
        DISSIPATE_SIZE = s.comment("Lado do cubo que o Dissipar desfaz (blocos)").defineInRange("dissipate_size", 8, 1, 32);
        DISSIPATE_RANGE = s.comment("Alcance da mira do Dissipar (blocos)").defineInRange("dissipate_range", 16, 1, 64);
        DISSIPATE_COOLDOWN = s.comment("Recarga do Dissipar (ticks)").defineInRange("dissipate_cooldown", 160, 0, 72000);
        PORTAL_MANA = s.comment("Mana do Levar (Alt do Dom\u00ednio): o portal at\u00e9 o ponto escolhido").defineInRange("portal_mana", 60.0, 0.0, 1000.0);
        PORTAL_OPEN_TICKS = s.comment("Ticks que o portal leva para abrir (mexer, levar dano ou trocar de magia cancela)").defineInRange("portal_open_ticks", 60, 1, 1200);
        PORTAL_COOLDOWN = s.comment("Recarga do Levar (ticks)").defineInRange("portal_cooldown", 200, 0, 72000);
        THIRD_MANA = s.comment("Mana do Ter\u00e7o do C\u00e9u (invocar a entidade)").defineInRange("third_mana", 80.0, 0.0, 1000.0);
        THIRD_RANGE = s.comment("Alcance da mira para invocar ou chamar a entidade (blocos)").defineInRange("third_range", 16, 1, 64);
        THIRD_RADIUS = s.comment("Raio da \u00e1rea da entidade (blocos)").defineInRange("third_radius", 12.0, 2.0, 48.0);
        THIRD_TICKS = s.comment("Quanto a entidade dura (ticks; continua se o mago morrer)").defineInRange("third_ticks", 600, 20, 72000);
        THIRD_COOLDOWN = s.comment("Recarga do Ter\u00e7o do C\u00e9u (ticks, a partir da invoca\u00e7\u00e3o)").defineInRange("third_cooldown", 1200, 0, 72000);
        THIRD_SWEEP_INTERVAL = s.comment("Ticks entre as varreduras de magia inimiga na \u00e1rea").defineInRange("third_sweep_interval", 10, 1, 200);
        CALL_MANA = s.comment("Mana do Chamar (Alt do Ter\u00e7o): a entidade vai para a mira").defineInRange("call_mana", 15.0, 0.0, 1000.0);
        CALL_COOLDOWN = s.comment("Recarga do Chamar (ticks)").defineInRange("call_cooldown", 60, 0, 72000);
        DELETE_MANA = s.comment("Mana do Apagar o Mundo (Shift do Ter\u00e7o)").defineInRange("delete_mana", 50.0, 0.0, 1000.0);
        DELETE_BASE_DAMAGE = s.comment("Dano do Apagar o Mundo com 1 Fragmento").defineInRange("delete_base_damage", 20.0, 0.0, 1000.0);
        DELETE_DAMAGE_PER_FRAGMENT = s.comment("Dano a mais por Fragmento al\u00e9m do primeiro").defineInRange("delete_damage_per_fragment", 4.0, 0.0, 1000.0);
        DELETE_BASE_RADIUS = s.comment("Raio da esfera de blocos apagados com 1 Fragmento").defineInRange("delete_base_radius", 3.0, 0.0, 16.0);
        DELETE_RADIUS_PER_FRAGMENT = s.comment("Raio a mais por Fragmento al\u00e9m do primeiro").defineInRange("delete_radius_per_fragment", 0.5, 0.0, 4.0);
        DELETE_MAX_RADIUS = s.comment("Raio m\u00e1ximo da esfera de blocos apagados").defineInRange("delete_max_radius", 7.5, 0.0, 16.0);
        DELETE_ERASE_LIMIT = s.comment("Blocos que o Apagar o Mundo pode apagar").defineInRange("delete_erase_limit", 1200, 0, 20000);
        DELETE_WINDUP = s.comment("Ticks do orbe voando at\u00e9 a entidade").defineInRange("delete_windup", 24, 1, 200);
        DELETE_COOLDOWN = s.comment("Recarga do Apagar o Mundo (ticks)").defineInRange("delete_cooldown", 600, 0, 72000);
        STEP_MANA = s.comment("Mana do Corte e Passo (Shift)").defineInRange("step_mana", 20.0, 0.0, 1000.0);
        STEP_RANGE = s.comment("Dist\u00e2ncia m\u00e1xima do Corte e Passo (blocos)").defineInRange("step_range", 10, 1, 32);
        STEP_COOLDOWN = s.comment("Recarga do Corte e Passo (ticks)").defineInRange("step_cooldown", 40, 0, 72000);
        SEQUENCE_MANA = s.comment("Mana da Sequ\u00eancia (Alt)").defineInRange("sequence_mana", 30.0, 0.0, 1000.0);
        SEQUENCE_BASE = s.comment("Cortes da Sequ\u00eancia sem fragmentos").defineInRange("sequence_base", 3, 1, 20);
        SEQUENCE_MAX_EXTRA = s.comment("Cortes a mais da Sequ\u00eancia (um por Fragmento de Espa\u00e7o gasto)").defineInRange("sequence_max_extra", 3, 0, 20);
        SEQUENCE_STEP = s.comment("Passo a cada corte da Sequ\u00eancia (blocos)").defineInRange("sequence_step", 3.0, 0.0, 10.0);
        SEQUENCE_INTERVAL = s.comment("Ticks entre os cortes da Sequ\u00eancia").defineInRange("sequence_interval", 6, 1, 100);
        SEQUENCE_COOLDOWN = s.comment("Recarga da Sequ\u00eancia (ticks)").defineInRange("sequence_cooldown", 120, 0, 72000);
        FRAGMENTS_MAX = s.comment("M\u00e1ximo de Fragmentos de Espa\u00e7o").defineInRange("fragments_max", 9, 1, 64);
        FRAGMENTS_GRACE = s.comment("Ticks sem acertar antes dos fragmentos come\u00e7arem a sumir").defineInRange("fragments_grace", 160, 0, 72000);
        FRAGMENTS_DECAY_INTERVAL = s.comment("Ticks entre cada fragmento que some fora de luta").defineInRange("fragments_decay_interval", 200, 1, 72000);
        ERASE_BLOCKS = s.comment("Os cortes apagam blocos (que voltam sozinhos)").define("erase_blocks", true);
        ERASE_RETURN_SECONDS = s.comment("Segundos at\u00e9 os blocos apagados come\u00e7arem a voltar").defineInRange("erase_return_seconds", 30, 1, 3600);
        ERASE_RETURN_SPREAD = s.comment("Ticks em que os blocos de um corte voltam, um por um").defineInRange("erase_return_spread", 40, 1, 1200);
        s.pop();
    }
}
