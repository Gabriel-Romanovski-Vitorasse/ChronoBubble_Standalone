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

    @Test
    void cutAndStepGrowFromTheConfig() {
        assertArrayEquals(new double[] { 6.25, 8, 10, 12 }, each(s -> ManaMethodRules.cutRange(s, 6.25)), 1e-9);
        assertArrayEquals(new double[] { 11, 12, 14, 16 }, each(s -> ManaMethodRules.cutDamage(s, 11)), 1e-9);
        assertArrayEquals(new double[] { 6, 8, 10, 12 }, each(s -> ManaMethodRules.cutErase(s, 6)), 1e-9);
        assertEquals(0, ManaMethodRules.cutErase(3, 0));                    // desligado na config continua desligado
        assertArrayEquals(new double[] { 10, 13, 16, 20 }, each(s -> ManaMethodRules.step(s, 10)), 1e-9);
        assertArrayEquals(new double[] { 3, 4, 5, 6 }, each(s -> ManaMethodRules.sequence(s, 3)), 1e-9);
    }

    @Test
    void orbsAndDominionGrowFromTheConfig() {
        assertArrayEquals(new double[] { 12, 15, 18, 22 }, each(s -> ManaMethodRules.orbs(s, 12)), 1e-9);
        assertArrayEquals(new double[] { 3, 3.5, 4, 5 }, each(s -> ManaMethodRules.barrier(s, 3)), 1e-9);
        assertArrayEquals(new double[] { 10, 13, 16, 20 }, each(s -> ManaMethodRules.hold(s, 10)), 1e-9);
        assertEquals(0, ManaMethodRules.hold(3, 0), 1e-9);
        assertArrayEquals(new double[] { 8, 10, 12, 16 }, each(s -> ManaMethodRules.dissipate(s, 8)), 1e-9);
        assertArrayEquals(new double[] { 60, 50, 40, 30 }, each(s -> ManaMethodRules.portal(s, 60)), 1e-9);
        assertEquals(1, ManaMethodRules.portal(3, 1));
    }

    @Test
    void heavensThirdGrowsFromTheConfig() {
        assertArrayEquals(new double[] { 12, 14, 16, 18 }, each(s -> ManaMethodRules.third(s, 12)), 1e-9);
        assertArrayEquals(new double[] { 40, 36, 32, 28 }, each(s -> ManaMethodRules.punch(s, 40)), 1e-9);
        assertArrayEquals(new double[] { 7, 8, 9, 10 }, each(s -> ManaMethodRules.blast(s, 7)), 1e-9);
    }

    private static double[] each(java.util.function.IntToDoubleFunction f) {
        return java.util.stream.IntStream.range(0, 4).mapToDouble(f).toArray();
    }
}
