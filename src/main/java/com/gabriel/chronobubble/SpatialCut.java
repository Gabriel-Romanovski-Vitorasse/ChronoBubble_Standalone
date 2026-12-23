package com.gabriel.chronobubble;

import com.gabriel.chronobubble.common.Combat;
import com.gabriel.chronobubble.common.Messages;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Corte Espacial (slot 1): o espaço se abre como vidro e recorta o que estiver no caminho, inclusive blocos (que voltam
 * sozinhos, veja {@link SpatialErase}). Parte do dano ignora a armadura (o espaço é cortado, não o corpo).
 * <ul>
 *   <li>tecla: um corte à frente;</li>
 *   <li>Shift: corte e passo, o mago reaparece do outro lado do corte;</li>
 *   <li>Alt: sequência de cortes, cada um com um passo que para na frente do inimigo, e um corte a mais por Fragmento de Espaço.</li>
 * </ul>
 */
final class SpatialCut {
    static final ResourceKey<DamageType> DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, ChronoBubble.id("spatial_cut"));
    /** Chaves das recargas (cada variação tem a sua, todas mostradas no slot 1). */
    private static final int KEY_CUT = 0, KEY_STEP = 10, KEY_SEQUENCE = 20;
    /** Meia abertura do cone do corte (graus). */
    private static final double CONE_DEGREES = 25.0D;

    /** Sequências em andamento: quantos cortes faltam e quando sai o próximo. */
    private static final class Sequence {
        int left;
        long next;
        final net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dim;

        Sequence(int left, long next, net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dim) {
            this.left = left;
            this.next = next;
            this.dim = dim;
        }
    }

    private static final Map<UUID, Sequence> SEQUENCES = new HashMap<>();

    /** Cortes em tensão: a mira fica presa onde o mago lançou, e o corte estala depois de {@code cut_windup} ticks. */
    private record Pending(Vec3 eye, Vec3 dir, long castAt, int windup, int stage,
                           net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dim) {
    }

    private static final Map<UUID, Pending> PENDING = new HashMap<>();

    private SpatialCut() {
    }

    /** Antimagia: cortes em tensão cuja linha passa a até {@code r} não estalam. Devolve quantos. */
    static int negate(net.minecraft.server.level.ServerLevel level, Vec3 c, double r) {
        int n = 0;
        for (java.util.Iterator<Pending> it = PENDING.values().iterator(); it.hasNext(); ) {
            Pending pd = it.next();
            Vec3 end = pd.eye().add(pd.dir().scale(range(pd.stage())));
            if (pd.dim() != level.dimension() || CollisionRules.segmentDistance(new double[] { pd.eye().x, pd.eye().y, pd.eye().z },
                    new double[] { end.x, end.y, end.z }, new double[] { c.x, c.y, c.z }) > r) continue;
            it.remove();
            Negation.puff(level, pd.eye());
            n++;
        }
        return n;
    }

    static void cast(ServerPlayer p, int mode) {
        if (mode == Payloads.SHIFT) step(p);
        else if (mode == Payloads.ALT) sequence(p);
        else if (!PENDING.containsKey(p.getUUID())) {
            int stage = SpatialMagic.payAmplified(p, KEY_CUT, SpatialMagic.CUT, SpatialConfig.CUT_MANA.get(),
                    SpatialRules.kingCooldown(SpatialConfig.CUT_COOLDOWN.get(), TimeMagic.leggings(p)));
            if (stage >= 0) prepare(p, stage);
        }
    }

    // ---------------------------------------------------------------- a tensão

    /**
     * A tensão antes do corte: o espaço cede ao longo da linha (fio-guia e rachaduras) e o corte estala depois de
     * {@code cut_windup} ticks, na mira de quando foi lançado. Quem estiver na frente tem esse tempo para sair.
     */
    private static void prepare(ServerPlayer p, int stage) {
        Vec3 eye = p.getEyePosition(), dir = p.getViewVector(1.0F);
        int windup = SpatialConfig.CUT_WINDUP.get();
        if (windup <= 0) {
            cut(p, eye, dir, stage);
            return;
        }
        ServerLevel level = (ServerLevel) p.level();
        PENDING.put(p.getUUID(), new Pending(eye, dir, level.getGameTime(), windup, stage, level.dimension()));
        double range = range(stage);
        fx(level, Payloads.SpatialFx.TENSION, p, start(eye, dir), eye.add(dir.scale(range)).subtract(0, 0.25D, 0), windup);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.9F, 0.7F);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0F, 1.8F);
    }

    /** O alcance do corte no estágio do Mana Method. */
    private static double range(int stage) {
        return ManaMethodRules.cutRange(stage, SpatialConfig.CUT_RANGE.get());
    }

    /** Onde o corte começa e termina na tela: um pouco à frente do olho e abaixo dele (na altura da mão). */
    private static Vec3 start(Vec3 eye, Vec3 dir) {
        return eye.add(dir.scale(0.8D)).subtract(0, 0.25D, 0);
    }

    // ---------------------------------------------------------------- o corte

    /** Um corte à frente, na mira de agora (a sequência não tem tensão). */
    static List<LivingEntity> cut(ServerPlayer p) {
        return cut(p, p.getEyePosition(), p.getViewVector(1.0F), 0);
    }

    /** O estalo: apaga a fenda nos blocos, fere quem está no cone e dá fragmentos se acertou alguém. Devolve os acertados. */
    static List<LivingEntity> cut(ServerPlayer p, Vec3 eye, Vec3 dir, int stage) {
        ServerLevel level = (ServerLevel) p.level();
        double range = range(stage);
        List<BlockPos> path = new ArrayList<>();
        int[][] line = SpatialShapes.line(eye.x, eye.y, eye.z, dir.x, dir.y, dir.z, range);
        for (int i = 1; i < line.length; i++) path.add(new BlockPos(line[i][0], line[i][1], line[i][2]));
        SpatialErase.erase(p, level, path, ManaMethodRules.cutErase(stage, SpatialConfig.CUT_ERASE_LIMIT.get()));
        ArchangelOrbs.cutThrough(p, eye, eye.add(dir.normalize().scale(range)));     // colisão: orbes de outro mago no caminho

        double cos = Math.cos(Math.toRadians(CONE_DEGREES));
        List<LivingEntity> hits = new ArrayList<>();
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(range + 1.0D),
                e -> e != p && e.isAlive() && Combat.canHurt(p, e))) {
            Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
            double dist = to.length();
            if (dist > range + e.getBbWidth() * 0.5D || dist < 1.0E-4D) continue;
            if (to.scale(1.0D / dist).dot(dir) < cos) continue;
            if (!p.hasLineOfSight(e)) continue;
            hurt(p, e, (float) ManaMethodRules.cutDamage(stage, SpatialConfig.CUT_DAMAGE.get()));
            SpatialCracks.crack(p, e, dir);
            hits.add(e);
        }
        SpaceFragments.add(p, hits.size());
        Vec3 end = eye.add(dir.scale(range));
        fx(level, Payloads.SpatialFx.CUT, p, start(eye, dir), end.subtract(0, 0.25D, 0), CutTimeline.TOTAL);
        Vec3 mid = eye.add(dir.scale(range * 0.5D));
        level.playSound(null, mid.x, mid.y, mid.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.0F, 1.6F);
        level.playSound(null, mid.x, mid.y, mid.z, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1.0F, 0.6F);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.7F, 0.6F);
        return hits;
    }

    /** Dano do corte: parte ignora a armadura ({@link SpatialRules#blendArmor}). */
    static void hurt(ServerPlayer p, LivingEntity e) {
        hurt(p, e, SpatialConfig.CUT_DAMAGE.get().floatValue());
    }

    /**
     * Dano espacial {@code raw} (orbes, cubo...): o mesmo tipo e a mesma parte que ignora a armadura do corte.
     * Cada um conta, mesmo logo depois de outro (as mordidas e a Sequência chegam juntas).
     */
    static void hurt(ServerPlayer p, LivingEntity e, float raw) {
        ServerLevel level = (ServerLevel) p.level();
        DamageSource source = new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(DAMAGE), p);
        float toughness = e.getAttributes().hasAttribute(Attributes.ARMOR_TOUGHNESS) ? (float) e.getAttributeValue(Attributes.ARMOR_TOUGHNESS) : 0.0F;
        float armored = CombatRules.getDamageAfterAbsorb(e, raw, source, e.getArmorValue(), toughness);
        e.damageCooldownTime = 0;
        e.hurtServer(level, source, SpatialRules.blendArmor(raw, armored, SpatialConfig.CUT_PIERCE.get().floatValue()));
    }

    // ---------------------------------------------------------------- corte e passo (Shift)

    static void step(ServerPlayer p) {
        if (!SpatialMagic.COOLDOWNS.ready(p, KEY_STEP)) return;
        Vec3 dir = flat(p);
        if (dir == null) return;
        int max = SpatialRules.kingStep(ManaMethodRules.step(ManaCircles.stage(p), SpatialConfig.STEP_RANGE.get()), TimeMagic.boots(p));      // Botas do Rei Mago: +50%
        StepPlan plan = plan(p, dir, max);
        int d = SpatialShapes.stepDistance(plan.passable, max);
        if (d == 0) {
            Messages.bar(p, ChatFormatting.GRAY, "spatial_no_room");
            return;
        }
        if (SpatialMagic.payAmplified(p, KEY_STEP, SpatialMagic.CUT, SpatialConfig.STEP_MANA.get(), SpatialRules.kingCooldown(SpatialConfig.STEP_COOLDOWN.get(), TimeMagic.leggings(p))) < 0) return;
        move(p, plan, d, true);
    }

    /**
     * O passo planejado: para cada bloco à frente (1 a max), onde o mago fica (no centro do bloco, na mesma altura), se
     * ele cabe ali e quais blocos o corte precisa apagar para ele caber.
     */
    private static final class StepPlan {
        final boolean[] passable;
        final Vec3[] dest;
        final List<List<BlockPos>> clear = new ArrayList<>();

        StepPlan(int max) {
            passable = new boolean[max];
            dest = new Vec3[max];
        }
    }

    /**
     * Planeja o passo: o corpo inteiro do mago (a caixa dele, no centro de cada bloco à frente) tem que caber, apagando
     * só blocos que o corte pode apagar; dentro dos limites de altura e da borda do mundo; sem lava nos pés nem embaixo.
     */
    private static StepPlan plan(ServerPlayer p, Vec3 dir, int max) {
        ServerLevel level = (ServerLevel) p.level();
        StepPlan plan = new StepPlan(max);
        Map<BlockPos, Boolean> erasable = new HashMap<>();
        double y = p.getY(), h = p.getBbHeight(), half = p.getBbWidth() / 2.0D;
        int[] cells = SpatialShapes.bodyCells(y, h);
        for (int i = 1; i <= max; i++) {
            BlockPos column = BlockPos.containing(p.position().add(dir.scale(i)));
            Vec3 dest = new Vec3(column.getX() + 0.5D, y, column.getZ() + 0.5D);
            AABB box = new AABB(dest.x - half, y, dest.z - half, dest.x + half, y + h, dest.z + half);
            List<BlockPos> clear = new ArrayList<>();
            boolean ok = level.getWorldBorder().isWithinBounds(box);
            for (int cy = cells[0]; ok && cy <= cells[1]; cy++) {
                BlockPos pos = new BlockPos(column.getX(), cy, column.getZ());
                if (!level.isInWorldBounds(pos)) {
                    ok = false;
                    break;
                }
                BlockState st = level.getBlockState(pos);
                if (st.is(net.minecraft.world.level.block.Blocks.LAVA)) ok = false;
                else if (collides(level, pos, st, box)) {
                    ok = erasable.computeIfAbsent(pos, q -> SpatialErase.canErase(p, level, q));
                    clear.add(pos);
                }
            }
            if (ok && level.getBlockState(column.atY(cells[0] - 1)).is(net.minecraft.world.level.block.Blocks.LAVA)) ok = false;
            plan.passable[i - 1] = ok;
            plan.dest[i - 1] = dest;
            plan.clear.add(clear);
        }
        return plan;
    }

    /** O bloco em {@code pos} encosta na caixa? (A água não segura o passo; a lava já foi recusada.) */
    private static boolean collides(ServerLevel level, BlockPos pos, BlockState st, AABB box) {
        for (AABB part : st.getCollisionShape(level, pos).toAabbs()) {
            if (part.move(pos).intersects(box)) return true;
        }
        return false;
    }

    /**
     * Leva o mago {@code d} blocos pelo passo planejado: apaga os blocos do caminho, fere quem estava nele (se
     * {@code hurt}) e desenha o passo.
     */
    private static void move(ServerPlayer p, StepPlan plan, int d, boolean hurt) {
        ServerLevel level = (ServerLevel) p.level();
        Vec3 from = p.position(), dest = plan.dest[d - 1];
        List<BlockPos> path = new ArrayList<>();
        for (int i = 0; i < d; i++) path.addAll(plan.clear.get(i));
        SpatialErase.erase(p, level, path, path.size());
        AABB arrive = p.getBoundingBox().move(dest.subtract(from));
        if (!level.noCollision(p, arrive)) return;                         // algo mudou no caminho: não teleporta para dentro da parede
        if (hurt) {
            int hits = 0;
            AABB box = new AABB(from, dest).inflate(0.6D, 0.0D, 0.6D).expandTowards(0, p.getBbHeight(), 0);
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, e -> e != p && e.isAlive() && Combat.canHurt(p, e))) {
                hurt(p, e);
                SpatialCracks.crack(p, e, dest.subtract(from));
                hits++;
            }
            SpaceFragments.add(p, hits);
        }
        Vec3 mid = new Vec3(0, p.getBbHeight() * 0.55D, 0);
        fx(level, Payloads.SpatialFx.STEP, p, from.add(mid), dest.add(mid), 10);
        p.teleportTo(dest.x, dest.y, dest.z);
        p.fallDistance = 0.0F;
        level.playSound(null, from.x, from.y, from.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.7F, 1.2F);
        level.playSound(null, dest.x, dest.y, dest.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0F, 1.6F);
    }

    /** A direção para onde o mago olha, só na horizontal (null se olha reto para cima ou para baixo). */
    private static Vec3 flat(ServerPlayer p) {
        Vec3 look = p.getViewVector(1.0F);
        Vec3 flat = new Vec3(look.x, 0, look.z);
        return flat.lengthSqr() < 1.0E-4D ? null : flat.normalize();
    }

    // ---------------------------------------------------------------- sequência (Alt)

    static void sequence(ServerPlayer p) {
        if (SEQUENCES.containsKey(p.getUUID())) return;
        int stage = SpatialMagic.payAmplified(p, KEY_SEQUENCE, SpatialMagic.CUT, SpatialConfig.SEQUENCE_MANA.get(),
                SpatialRules.kingCooldown(SpatialConfig.SEQUENCE_COOLDOWN.get(), TimeMagic.leggings(p)));
        if (stage < 0) return;
        int extra = SpaceFragments.spend(p, SpatialConfig.SEQUENCE_MAX_EXTRA.get());
        int n = SpatialRules.sequenceCuts(extra, ManaMethodRules.sequence(stage, SpatialConfig.SEQUENCE_BASE.get()), SpatialConfig.SEQUENCE_MAX_EXTRA.get());
        SEQUENCES.put(p.getUUID(), new Sequence(n, p.level().getGameTime(), p.level().dimension()));
    }

    /**
     * Quantos blocos do passo cabem antes do inimigo mais perto: quem o corte acertou e continua vivo, ou quem está à
     * vista bem no caminho (um bicho baixo pode escapar do corte).
     */
    private static int inFront(ServerPlayer p, StepPlan plan, Vec3 dir, List<LivingEntity> hit) {
        Vec3 from = p.position(), side = new Vec3(-dir.z, 0, dir.x);
        double half = p.getBbWidth() / 2.0D, front = Double.POSITIVE_INFINITY;
        double[] reach = new double[plan.dest.length];
        for (int i = 0; i < reach.length; i++) reach[i] = plan.dest[i].subtract(from).dot(dir);
        for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(reach.length + 4.0D),
                e -> e != p && e.isAlive() && Combat.canHurt(p, e))) {
            Vec3 to = e.position().subtract(from);
            double wide = e.getBbWidth() / 2.0D, ahead = to.dot(dir);
            if (ahead <= 0.0D) continue;                                    // já ficou para trás
            boolean inPath = Math.abs(to.dot(side)) < half + wide + 0.5D && e.getBoundingBox().minY < p.getBoundingBox().maxY
                    && e.getBoundingBox().maxY > p.getBoundingBox().minY && p.hasLineOfSight(e);
            if (inPath || hit.contains(e)) front = Math.min(front, ahead - wide);
        }
        return SpatialRules.stepsBefore(reach, front, half);
    }

    static void tick(MinecraftServer server) {
        tickPending(server);
        if (SEQUENCES.isEmpty()) return;
        for (Iterator<Map.Entry<UUID, Sequence>> it = SEQUENCES.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Sequence> e = it.next();
            ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
            Sequence s = e.getValue();
            if (p == null || !p.isAlive() || p.level().dimension() != s.dim || !Magic.SPATIAL.equals(TimeMagic.magic(p))) {
                it.remove();
                continue;
            }
            if (p.level().getGameTime() < s.next) continue;
            List<LivingEntity> hit = cut(p);
            Vec3 dir = flat(p);
            int stepMax = (int) Math.round(SpatialConfig.SEQUENCE_STEP.get());
            if (dir != null && stepMax > 0) {
                StepPlan plan = plan(p, dir, stepMax);
                int d = Math.min(SpatialShapes.stepDistance(plan.passable, stepMax), inFront(p, plan, dir, hit));
                if (d > 0) move(p, plan, d, false);
            }
            s.left--;
            s.next = p.level().getGameTime() + SpatialConfig.SEQUENCE_INTERVAL.get();
            if (s.left <= 0) it.remove();
        }
    }

    /** Estala os cortes cuja tensão acabou (e descarta os de quem morreu, saiu, mudou de dimensão ou de magia). */
    private static void tickPending(MinecraftServer server) {
        if (PENDING.isEmpty()) return;
        for (Iterator<Map.Entry<UUID, Pending>> it = PENDING.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Pending> e = it.next();
            ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
            Pending c = e.getValue();
            if (p == null || !p.isAlive() || p.level().dimension() != c.dim() || !Magic.SPATIAL.equals(TimeMagic.magic(p))) {
                it.remove();
                continue;
            }
            if (!CutTimeline.due(p.level().getGameTime(), c.castAt(), c.windup())) continue;
            it.remove();
            cut(p, c.eye(), c.dir(), c.stage());
        }
    }

    static void interrupt(ServerPlayer p) {
        SEQUENCES.remove(p.getUUID());
    }

    static void forget(UUID player) {
        PENDING.remove(player);
        SEQUENCES.remove(player);
    }

    static void clear() {
        PENDING.clear();
        SEQUENCES.clear();
    }

    private static void fx(ServerLevel level, int kind, ServerPlayer p, Vec3 a, Vec3 b, int ticks) {
        PacketDistributor.sendToPlayersNear(level, null, p.getX(), p.getY(), p.getZ(), 64.0D, new Payloads.SpatialFx(kind, p.getId(), a, b, ticks));
    }
}
