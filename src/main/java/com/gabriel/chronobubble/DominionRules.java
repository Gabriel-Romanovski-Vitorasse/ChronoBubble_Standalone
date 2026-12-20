package com.gabriel.chronobubble;

/** Contas do Domínio do Espaço (puras, sem Minecraft). */
public final class DominionRules {
    private DominionRules() {
    }

    /** A mana depois de um tick de barreira (nunca negativa). */
    public static float drain(float mana, float perTick) {
        return Math.max(0.0F, mana - perTick);
    }

    /** Não dá para pagar mais um tick? (A barreira desliga.) */
    public static boolean empty(float mana, float perTick) {
        return mana < perTick;
    }

    /** O Dissipar tira efeitos ruins só de aliados: num mob, o efeito pode ser magia de um aliado. */
    public static boolean stripsBadEffects(boolean ally) {
        return ally;
    }

    /** Um sustentado que prende o alvo se desfaz só se o dono dele não é poupado. */
    public static boolean releasesSession(boolean ownerSpared) {
        return !ownerSpared;
    }

    /** O mago poupa o que é dele, de quem está fora do servidor e de quem ele não pode ferir (PvP desligado). */
    public static boolean spares(boolean ownerIsCaster, boolean ownerOnline, boolean ownerHarmable) {
        return ownerIsCaster || !ownerOnline || !ownerHarmable;
    }

    /** O projétil em {@code pos} está a até {@code r} do mago e vindo na direção dele? */
    public static boolean approaching(double[] pos, double[] vel, double[] center, double r) {
        double dx = center[0] - pos[0], dy = center[1] - pos[1], dz = center[2] - pos[2];
        if (dx * dx + dy * dy + dz * dz > r * r) return false;
        double speed = Math.sqrt(vel[0] * vel[0] + vel[1] * vel[1] + vel[2] * vel[2]);
        return speed >= 0.05D && vel[0] * dx + vel[1] * dy + vel[2] * dz > 0.0D;
    }
}
