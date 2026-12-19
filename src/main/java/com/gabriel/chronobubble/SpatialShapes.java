package com.gabriel.chronobubble;

import java.util.ArrayList;
import java.util.List;

/** Formas da Magia Espacial em blocos, sem depender do Minecraft (por isso dá para testar). */
public final class SpatialShapes {
    private SpatialShapes() {
    }

    /**
     * Os blocos que o segmento de ({@code ox}, {@code oy}, {@code oz}) na direção ({@code dx}, {@code dy}, {@code dz}),
     * com comprimento {@code length}, atravessa, em ordem e sem repetir (cada um encosta no anterior por uma face).
     */
    public static int[][] line(double ox, double oy, double oz, double dx, double dy, double dz, double length) {
        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        int x = (int) Math.floor(ox), y = (int) Math.floor(oy), z = (int) Math.floor(oz);
        List<int[]> out = new ArrayList<>();
        out.add(new int[] { x, y, z });
        if (len == 0.0D || length <= 0.0D) return out.toArray(new int[0][]);
        dx /= len;
        dy /= len;
        dz /= len;
        int sx = (int) Math.signum(dx), sy = (int) Math.signum(dy), sz = (int) Math.signum(dz);
        double tx = next(ox, dx), ty = next(oy, dy), tz = next(oz, dz);
        double ddx = dx == 0 ? Double.POSITIVE_INFINITY : Math.abs(1.0D / dx);
        double ddy = dy == 0 ? Double.POSITIVE_INFINITY : Math.abs(1.0D / dy);
        double ddz = dz == 0 ? Double.POSITIVE_INFINITY : Math.abs(1.0D / dz);
        while (true) {
            double t = Math.min(tx, Math.min(ty, tz));
            if (t > length) break;
            if (t == tx) {
                x += sx;
                tx += ddx;
            } else if (t == ty) {
                y += sy;
                ty += ddy;
            } else {
                z += sz;
                tz += ddz;
            }
            out.add(new int[] { x, y, z });
        }
        return out.toArray(new int[0][]);
    }

    /** Distância (ao longo do raio) até a próxima face de bloco no eixo. */
    private static double next(double o, double d) {
        if (d == 0) return Double.POSITIVE_INFINITY;
        double f = Math.floor(o);
        return d > 0 ? (f + 1.0D - o) / d : (o - f) / -d;
    }

    /**
     * Quantos blocos à frente o mago pode passar: {@code passable[i]} diz se o bloco {@code i + 1} é seguro. Para no
     * primeiro que não é (e nunca passa de {@code max}); 0 se o primeiro já não é.
     */
    public static int stepDistance(boolean[] passable, int max) {
        int d = 0;
        for (int i = 0; i < passable.length && i < max; i++) {
            if (!passable[i]) break;
            d = i + 1;
        }
        return d;
    }

    /** As camadas de blocos (y mínimo e máximo) que um corpo com os pés em {@code y} e altura {@code height} ocupa. */
    public static int[] bodyCells(double y, double height) {
        return new int[] { (int) Math.floor(y), (int) Math.floor(y + height - 1.0E-4D) };
    }
}
