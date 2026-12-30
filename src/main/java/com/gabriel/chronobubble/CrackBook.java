package com.gabriel.chronobubble;

import java.util.HashMap;
import java.util.Map;
import java.util.function.BiPredicate;
import java.util.function.Predicate;

/** Quem está marcado (rachado ou eletrizado), por qual mago e até quando (sem Minecraft). */
final class CrackBook<K> {
    private record Crack<K>(K owner, K target) {
    }

    private final Map<Crack<K>, Long> cracks = new HashMap<>();

    void crack(K owner, K target, long until) {
        cracks.put(new Crack<>(owner, target), until);
    }

    boolean has(K owner, K target, long now) {
        Long until = cracks.get(new Crack<>(owner, target));
        return until != null && now < until;
    }

    /** Gasta a rachadura; falso se não havia. */
    boolean take(K owner, K target, long now) {
        boolean had = has(owner, target, now);
        cracks.remove(new Crack<>(owner, target));
        return had;
    }

    void heal(K target) {
        cracks.keySet().removeIf(c -> c.target().equals(target));
    }

    void forgetOwner(K owner) {
        cracks.keySet().removeIf(c -> c.owner().equals(owner));
    }

    /** Fica só com as rachaduras dos magos que ainda servem. */
    void keepOwners(Predicate<K> fits) {
        cracks.keySet().removeIf(c -> !fits.test(c.owner()));
    }

    /** Tira as marcas em que {@code gone} (mago, alvo) é verdade. */
    void removeIf(BiPredicate<K, K> gone) {
        cracks.keySet().removeIf(c -> gone.test(c.owner(), c.target()));
    }

    void expire(long now) {
        cracks.values().removeIf(until -> now >= until);
    }

    int size() {
        return cracks.size();
    }

    void clear() {
        cracks.clear();
    }
}
