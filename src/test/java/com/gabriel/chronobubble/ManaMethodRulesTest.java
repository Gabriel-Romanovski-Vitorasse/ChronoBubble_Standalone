package com.gabriel.chronobubble;

import com.gabriel.chronobubble.ManaMethodRules.Place;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ManaMethodRulesTest {
    private static final int[] BASE = { 20, 40, 70 };

    @Test
    void lugarRicoEscreveMaisRapidoEPobreParaNoSegundoEstagio() {
        assertArrayEquals(BASE, ManaMethodRules.times(BASE, Place.COMMON));
        assertArrayEquals(new int[] { 15, 30, 53 }, ManaMethodRules.times(BASE, Place.RICH));
        assertArrayEquals(new int[] { 30, 60 }, ManaMethodRules.times(BASE, Place.POOR));
    }

    @Test
    void estagioPeloTempoEscrito() {
        assertEquals(0, ManaMethodRules.stage(0, BASE));
        assertEquals(0, ManaMethodRules.stage(19, BASE));
        assertEquals(1, ManaMethodRules.stage(20, BASE));
        assertEquals(2, ManaMethodRules.stage(40, BASE));
        assertEquals(3, ManaMethodRules.stage(70, BASE));
        assertEquals(3, ManaMethodRules.stage(9999, BASE));
        assertEquals(2, ManaMethodRules.stage(9999, ManaMethodRules.times(BASE, Place.POOR)));
    }

    @Test
    void temposForaDeOrdemNaConfigNaoPulamEstagio() {
        assertEquals(0, ManaMethodRules.stage(30, new int[] { 40, 20, 70 }));
    }

    @Test
    void aManaNaturalPagaParteDaMagia() {
        assertEquals(30, ManaMethodRules.manaCost(30, 0), 1.0E-9);
        assertEquals(20, ManaMethodRules.manaCost(30, 1), 1.0E-9);
        assertEquals(10, ManaMethodRules.manaCost(30, 2), 1.0E-9);
        assertEquals(0, ManaMethodRules.manaCost(30, 3), 1.0E-9);
    }

    @Test
    void recargaPeloEstagioUsado() {
        int[] per = { 160, 280, 400 };
        assertEquals(100, ManaMethodRules.recharge(0, per, 100));
        assertEquals(160, ManaMethodRules.recharge(1, per, 100));
        assertEquals(400, ManaMethodRules.recharge(3, per, 100));
    }

    @Test
    void medidasDoPoliedroEDoCubo() {
        assertArrayEquals(new double[] { 3, 3, 15 }, ManaMethodRules.prism(0, 3, 3, 15));
        assertArrayEquals(new double[] { 4, 4, 16 }, ManaMethodRules.prism(1, 3, 3, 15));
        assertArrayEquals(new double[] { 4, 4, 24 }, ManaMethodRules.prism(2, 3, 3, 15));
        assertArrayEquals(new double[] { 4, 4, 32 }, ManaMethodRules.prism(3, 3, 3, 15));
        assertArrayEquals(new double[] { 9, 9, 48 }, ManaMethodRules.prism(3, 9, 9, 48));   // a config maior vale
        assertEquals(5, ManaMethodRules.cube(0, 5));
        assertEquals(6, ManaMethodRules.cube(1, 5));
        assertEquals(7, ManaMethodRules.cube(2, 5));
        assertEquals(8, ManaMethodRules.cube(3, 5));
        assertEquals(11, ManaMethodRules.cube(3, 11));
    }

    @Test
    void nuncaMaisDe512BlocosComOCirculo() {
        assertEquals(200, ManaMethodRules.eraseLimit(0, 200));
        assertEquals(512, ManaMethodRules.eraseLimit(1, 125));
        assertEquals(512, ManaMethodRules.eraseLimit(3, 3375));
    }

    @Test
    void danoTensaoEPresos() {
        assertEquals(0, ManaMethodRules.bonus(0));
        assertEquals(2, ManaMethodRules.bonus(1));
        assertEquals(4, ManaMethodRules.bonus(2));
        assertEquals(7, ManaMethodRules.bonus(3));
        assertEquals(8, ManaMethodRules.windup(0, 8));
        assertEquals(17, ManaMethodRules.windup(3, 8));
        assertEquals(0, ManaMethodRules.extraPrisoners(0));
        assertEquals(3, ManaMethodRules.extraPrisoners(3));
    }
}
