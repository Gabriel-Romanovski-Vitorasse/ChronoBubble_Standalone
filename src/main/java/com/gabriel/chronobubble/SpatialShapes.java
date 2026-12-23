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

    /** Os blocos de um cubo de lado {@code size} (ímpar; par vira o ímpar de baixo; mínimo 1) em volta do centro, em ordem y, z, x. */
    public static int[][] cube(int cx, int cy, int cz, int size) {
        int r = Math.max(0, (size - 1) / 2), n = 2 * r + 1;
        int[][] out = new int[n * n * n][];
        int i = 0;
        for (int y = -r; y <= r; y++)
            for (int z = -r; z <= r; z++)
                for (int x = -r; x <= r; x++) out[i++] = new int[] { cx + x, cy + y, cz + z };
        return out;
    }

    /** Os blocos de um cubo de lado {@code size}, par ou ímpar: em cada eixo, de {@code c - size / 2} em diante. */
    public static int[][] block(int cx, int cy, int cz, int size) {
        int[][] out = new int[size * size * size][];
        int x0 = cx - size / 2, y0 = cy - size / 2, z0 = cz - size / 2;
        for (int i = 0; i < out.length; i++) out[i] = new int[] { x0 + i % size, y0 + i / (size * size), z0 + i / size % size };
        return out;
    }

    /**
     * Os blocos cujo centro fica dentro da caixa orientada que começa em o, vai {@code length} na direção d (intervalo
     * [0, length)) e tem seção {@code width × height} centrada na linha. Lado = d × (0,1,0) (com d vertical, (1,0,0));
     * cima = lado × d. Sem repetir, do mais perto de o ao mais longe.
     */
    public static int[][] prism(double ox, double oy, double oz, double dx, double dy, double dz, double width, double height, double length) {
        double dl = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (dl < 1.0E-9D || length <= 0) return new int[0][];
        dx /= dl;
        dy /= dl;
        dz /= dl;
        double sx = -dz, sy = 0, sz = dx;                                   // d × (0,1,0)
        double sl = Math.sqrt(sx * sx + sz * sz);
        if (sl < 1.0E-6D) {
            sx = 1;
            sz = 0;
        } else {
            sx /= sl;
            sz /= sl;
        }
        double ux = sy * dz - sz * dy, uy = sz * dx - sx * dz, uz = sx * dy - sy * dx; // lado × d
        double hw = width / 2.0D + 1.0E-9D, hh = height / 2.0D + 1.0E-9D;
        // a caixa que envolve o prisma
        double ext = Math.abs(hw) + Math.abs(hh);
        int x0 = (int) Math.floor(Math.min(ox, ox + dx * length) - ext), x1 = (int) Math.floor(Math.max(ox, ox + dx * length) + ext);
        int y0 = (int) Math.floor(Math.min(oy, oy + dy * length) - ext), y1 = (int) Math.floor(Math.max(oy, oy + dy * length) + ext);
        int z0 = (int) Math.floor(Math.min(oz, oz + dz * length) - ext), z1 = (int) Math.floor(Math.max(oz, oz + dz * length) + ext);
        java.util.List<double[]> found = new java.util.ArrayList<>();
        for (int x = x0; x <= x1; x++)
            for (int y = y0; y <= y1; y++)
                for (int z = z0; z <= z1; z++) {
                    double px = x + 0.5D - ox, py = y + 0.5D - oy, pz = z + 0.5D - oz;
                    double along = px * dx + py * dy + pz * dz;
                    if (along < -1.0E-9D || along >= length - 1.0E-9D) continue;
                    if (Math.abs(px * sx + py * sy + pz * sz) > hw) continue;
                    if (Math.abs(px * ux + py * uy + pz * uz) > hh) continue;
                    found.add(new double[] { along, x, y, z });
                }
        found.sort(java.util.Comparator.comparingDouble(a -> a[0]));
        int[][] out = new int[found.size()][];
        for (int i = 0; i < out.length; i++) {
            double[] f = found.get(i);
            out[i] = new int[] { (int) f[1], (int) f[2], (int) f[3] };
        }
        return out;
    }

    /**
     * Tira de {@code blocks} os que ficam na coluna do mago: x/z encostando na caixa [minX,maxX]×[minZ,maxZ] e abaixo
     * de {@code maxY} (o corpo e tudo o que está embaixo dele). Assim, olhar para baixo nunca apaga o chão sob os pés.
     */
    public static int[][] outsideColumn(int[][] blocks, double minX, double minZ, double maxX, double maxZ, double maxY) {
        return java.util.Arrays.stream(blocks)
                .filter(b -> !(b[0] + 1 > minX && b[0] < maxX && b[2] + 1 > minZ && b[2] < maxZ && b[1] < maxY))
                .toArray(int[][]::new);
    }

    /** Os blocos cujo centro está a até {@code r} do centro do bloco (cx, cy, cz). */
    public static int[][] sphere(int cx, int cy, int cz, double r) {
        int n = (int) Math.floor(r);
        double r2 = r * r;
        java.util.List<int[]> out = new java.util.ArrayList<>();
        for (int x = -n; x <= n; x++)
            for (int y = -n; y <= n; y++)
                for (int z = -n; z <= n; z++)
                    if (x * x + y * y + z * z <= r2) out.add(new int[] { cx + x, cy + y, cz + z });
        return out.toArray(new int[0][]);
    }
}
