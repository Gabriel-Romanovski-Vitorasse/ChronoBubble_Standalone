package com.gabriel.chronobubble;

/** As contas da magia do relâmpago. Pura (sem Minecraft). */
final class LightningRules {
    private LightningRules() {
    }

    /** Recarga do Passo com Alt e do Keraunos: cada eletrizado atravessado tira {@code perTarget} ticks, até {@code max}. */
    static int dashCooldown(int base, int charged, int perTarget, int max) {
        return Math.max(0, base - Math.min(max, charged * perTarget));
    }

    /**
     * O choque do Manto só acompanha um golpe que o jogo vai contar inteiro ({@code damageCooldown} é a espera do alvo
     * entre golpes): senão, clicar sem parar daria um choque por clique.
     */
    static boolean punchCounts(int damageCooldown) {
        return damageCooldown <= 10;
    }
}
