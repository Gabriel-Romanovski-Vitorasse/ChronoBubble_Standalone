package com.gabriel.chronobubble.common;

import java.util.ArrayDeque;

/**
 * Trabalho que mexe em listas que um laço pode estar percorrendo: enquanto o dono está "ocupado" (no meio do tick),
 * o trabalho espera e roda quando o tick acaba; fora disso, roda na hora.
 */
public final class DeferWhileBusy {
    private final ArrayDeque<Runnable> queue = new ArrayDeque<>();
    private boolean busy;

    /** Roda {@code work} já (devolve true) ou o guarda para o fim do tick (devolve false). */
    public boolean runOrDefer(Runnable work) {
        if (busy) {
            queue.add(work);
            return false;
        }
        work.run();
        return true;
    }

    /** Roda {@code tick} marcado como ocupado e, depois, tudo que ficou esperando. */
    public void busy(Runnable tick) {
        busy = true;
        try {
            tick.run();
        } finally {
            busy = false;
        }
        while (!queue.isEmpty()) queue.poll().run();
    }
}
