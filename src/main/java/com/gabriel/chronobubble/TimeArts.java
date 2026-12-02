package com.gabriel.chronobubble;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealSource;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * As artes avançadas do Tempo (as variações com Shift e Alt das teclas de Zona, Time Hop e Grigora):
 * <ul>
 *   <li><b>Reversão do Tempo</b> (Shift + Zona): o corpo do aliado na mira (ou o seu) volta a antes dos golpes dos
 *   últimos segundos: recupera a vida perdida nesse tempo;</li>
 *   <li><b>Decadência Temporal</b> (Alt + Time Hop): o tempo do alvo na mira corre anos de uma vez: monstros
 *   envelhecem (dano, fraqueza e lentidão), filhotes viram adultos e plantas crescem na hora;</li>
 *   <li><b>Aceleração</b> (Shift + Time Hop): o seu próprio tempo corre mais rápido por alguns segundos;</li>
 *   <li><b>Chrono Anastasis</b> (Alt + Grigora): uma cúpula dourada faz a área voltar ao passado: os blocos que
 *   explosões destruíram no último minuto voltam ao lugar e os aliados lá dentro recuperam os golpes recentes.</li>
 * </ul>
 */
public final class TimeArts {
    /** Dano recente de jogadores e pets: tick do golpe e vida perdida. */
    private static final Map<UUID, Deque<long[]>> HURT = new HashMap<>();
    /** Efeitos ruins recentes de jogadores e pets (veneno, wither, lentidão...), para a reversão desfazer. */
    private static final Map<UUID, Deque<Bad>> BAD = new HashMap<>();
    /** Blocos destruídos por explosões, por dimensão (para a Chrono Anastasis). */
    private static final Map<ResourceKey<Level>, List<Lost>> LOST = new HashMap<>();
    /** Restaurações em andamento: os blocos voltam aos poucos, do centro para fora. */
    private static final List<Restore> RESTORES = new ArrayList<>();
    private static final Map<UUID, Long> REVERSAL_READY = new HashMap<>(), DECAY_READY = new HashMap<>(),
            ACCEL_READY = new HashMap<>(), ANASTASIS_READY = new HashMap<>();
    /** Dourado das partículas de relógio. */
    private static final DustParticleOptions GOLD = new DustParticleOptions(0xFFD54A, 1.2F);
    /** Limite de blocos lembrados por dimensão (explosões gigantes não enchem a memória). */
    private static final int MAX_LOST = 20000;

    private record Bad(long at, net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> effect) {
    }

    private record Lost(BlockPos pos, BlockState state, long at) {
    }

    private static final class Restore {
        final ResourceKey<Level> dim;
        final List<Lost> blocks;
        final Vec3 center;
        int next;

        Restore(ResourceKey<Level> dim, List<Lost> blocks, Vec3 center) {
            this.dim = dim;
            this.blocks = blocks;
            this.center = center;
        }
    }

    private TimeArts() {
    }

    static void register(IEventBus bus) {
        bus.addListener(TimeArts::onDamage);
        bus.addListener(TimeArts::onExplosion);
        bus.addListener(TimeArts::onEffect);
    }

    // ---------------------------------------------------------------- lembranças

    private static void onDamage(LivingDamageEvent.Post event) {
        LivingEntity e = event.getEntity();
        if (e.level().isClientSide() || !(e instanceof Player || e instanceof OwnableEntity)) return;
        float lost = event.getHealthDamage();
        if (lost <= 0.0F) return;
        long now = e.level().getGameTime();
        Deque<long[]> d = HURT.computeIfAbsent(e.getUUID(), k -> new ArrayDeque<>());
        d.addLast(new long[] { now, Float.floatToIntBits(lost) });
        prune(d, now);
    }

    private static void prune(Deque<long[]> d, long now) {
        long window = Config.REVERSAL_WINDOW_SECONDS.get() * 20L;
        while (!d.isEmpty() && now - d.peekFirst()[0] > window) d.removeFirst();
        while (d.size() > 200) d.removeFirst();
    }

    /** Vida perdida nos últimos segundos (sem consumir). */
    private static float recentDamage(LivingEntity e) {
        Deque<long[]> d = HURT.get(e.getUUID());
        if (d == null) return 0.0F;
        prune(d, e.level().getGameTime());
        float sum = 0.0F;
        for (long[] h : d) sum += Float.intBitsToFloat((int) h[1]);
        return sum;
    }

    private static void onEffect(net.neoforged.neoforge.event.entity.living.MobEffectEvent.Added event) {
        LivingEntity e = event.getEntity();
        if (e.level().isClientSide() || !(e instanceof Player || e instanceof OwnableEntity)) return;
        var effect = event.getEffectInstance().getEffect();
        // o Chrono Stasis não entra: quem solta aliado congelado é a purificação da luz
        if (effect.value().getCategory() != net.minecraft.world.effect.MobEffectCategory.HARMFUL || effect.is(ChronoBubble.STASIS)) return;
        long now = e.level().getGameTime();
        Deque<Bad> d = BAD.computeIfAbsent(e.getUUID(), k -> new ArrayDeque<>());
        d.addLast(new Bad(now, effect));
        pruneBad(d, now);
    }

    private static void pruneBad(Deque<Bad> d, long now) {
        long window = Config.REVERSAL_WINDOW_SECONDS.get() * 20L;
        while (!d.isEmpty() && now - d.peekFirst().at > window) d.removeFirst();
        while (d.size() > 64) d.removeFirst();
    }

    /** Efeitos ruins recebidos nos últimos segundos que o alvo ainda tem. */
    private static List<net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect>> recentBad(LivingEntity e) {
        Deque<Bad> d = BAD.get(e.getUUID());
        List<net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect>> out = new ArrayList<>();
        if (d == null) return out;
        pruneBad(d, e.level().getGameTime());
        for (Bad b : d) if (e.hasEffect(b.effect) && !out.contains(b.effect)) out.add(b.effect);
        return out;
    }

    /**
     * O corpo volta a antes dos golpes: recupera a vida perdida nos últimos segundos (até {@code cap}), tira os efeitos
     * ruins recebidos nesse tempo e o fogo. Devolve {vida curada, efeitos tirados}.
     */
    private static float[] undo(LivingEntity e, float cap) {
        float heal = Math.min(Math.min(recentDamage(e), cap), e.getMaxHealth() - e.getHealth());
        var bad = recentBad(e);
        if (heal > 0.0F) e.heal(heal);
        for (var effect : bad) e.removeEffect(effect);
        e.clearFire();
        HURT.remove(e.getUUID());
        BAD.remove(e.getUUID());
        return new float[] { Math.max(0.0F, heal), bad.size() };
    }

    /** Tem algo para desfazer (vida perdida ou efeito ruim recente)? */
    private static boolean hasPast(LivingEntity e) {
        return Math.min(recentDamage(e), e.getMaxHealth() - e.getHealth()) > 0.05F || !recentBad(e).isEmpty();
    }

    private static void onExplosion(ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        long now = level.getGameTime();
        List<Lost> list = LOST.computeIfAbsent(level.dimension(), k -> new ArrayList<>());
        for (BlockPos pos : event.getAffectedBlocks()) {
            BlockState state = level.getBlockState(pos);
            // blocos com conteúdo (baús, fornalhas...) ficam de fora: o conteúdo já caiu no chão
            if (state.isAir() || state.hasBlockEntity() || state.getBlock() instanceof net.minecraft.world.level.block.LiquidBlock) continue;
            list.add(new Lost(pos.immutable(), state, now));
        }
        if (list.size() > MAX_LOST) list.subList(0, list.size() - MAX_LOST).clear();
    }

    // ---------------------------------------------------------------- Reversão do Tempo

    static void reversal(ServerPlayer p) {
        if (!ready(p, REVERSAL_READY)) return;
        LivingEntity target = TimeRot.targetInSight(p, Config.REVERSAL_REACH.get());
        if (target == null || !ally(p, target)) target = p;
        if (!hasPast(target)) {
            TimeSteal.bar(p, ChatFormatting.GRAY, "reversal_nothing");
            return;
        }
        if (!pay(p, Config.f(Config.REVERSAL_MANA), Config.REVERSAL_TIME.get())) return;
        REVERSAL_READY.put(p.getUUID(), p.level().getGameTime() + Config.REVERSAL_COOLDOWN_TICKS.get());
        float[] undone = undo(target, Config.f(Config.REVERSAL_CAP));
        ServerLevel level = (ServerLevel) p.level();
        clockCircle(level, target.position().add(0.0D, 0.05D, 0.0D), Math.max(0.8D, target.getBbWidth() + 0.3D));
        level.sendParticles(GOLD, target.getX(), target.getY() + target.getBbHeight() * 0.5D, target.getZ(), 30,
                target.getBbWidth() * 0.5D, target.getBbHeight() * 0.4D, target.getBbWidth() * 0.5D, 0.0D);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, target.getX(), target.getY() + target.getBbHeight() * 0.5D, target.getZ(), 25,
                0.3D, 0.5D, 0.3D, 0.02D);
        level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.8F, 1.6F);
        TimeSteal.bar(p, ChatFormatting.GOLD, "reversal", target.getDisplayName(), String.format(java.util.Locale.ROOT, "%.1f", undone[0] / 2.0F), (int) undone[1]);
    }

    // ---------------------------------------------------------------- Decadência Temporal

    static void decay(ServerPlayer p) {
        if (!ready(p, DECAY_READY)) return;
        double reach = Config.DECAY_REACH.get();
        LivingEntity target = TimeRot.targetInSight(p, reach);
        ServerLevel level = (ServerLevel) p.level();
        if (target != null) {
            if (target instanceof AgeableMob baby && baby.isBaby()) {
                if (!pay(p, Config.f(Config.DECAY_MANA), Config.DECAY_TIME.get())) return;
                baby.setAge(0);
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, target.getX(), target.getY() + target.getBbHeight() * 0.5D, target.getZ(),
                        15, 0.4D, 0.4D, 0.4D, 0.0D);
                clockCircle(level, target.position().add(0.0D, 0.05D, 0.0D), target.getBbWidth() + 0.4D);
                finishDecay(p, level, target.position());
                TimeSteal.bar(p, ChatFormatting.GOLD, "decay_grow", target.getDisplayName());
                return;
            }
            if (ally(p, target) || target instanceof Player victim && !p.canHarmPlayer(victim)) {
                TimeSteal.bar(p, ChatFormatting.GRAY, "no_target");
                return;
            }
            if (!pay(p, Config.f(Config.DECAY_MANA), Config.DECAY_TIME.get())) return;
            int ticks = Config.DECAY_SECONDS.get() * 20;
            target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ticks, 1), p);
            target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ticks, 1), p);
            target.hurtServer(level, p.damageSources().indirectMagic(p, p), Config.f(Config.DECAY_DAMAGE));
            level.sendParticles(ParticleTypes.ASH, target.getX(), target.getY() + target.getBbHeight() * 0.5D, target.getZ(), 60,
                    target.getBbWidth() * 0.5D, target.getBbHeight() * 0.4D, target.getBbWidth() * 0.5D, 0.0D);
            level.sendParticles(ParticleTypes.WHITE_ASH, target.getX(), target.getY() + target.getBbHeight() * 0.7D, target.getZ(), 40,
                    target.getBbWidth() * 0.5D, target.getBbHeight() * 0.3D, target.getBbWidth() * 0.5D, 0.0D);
            clockCircle(level, target.position().add(0.0D, 0.05D, 0.0D), target.getBbWidth() + 0.4D);
            finishDecay(p, level, target.position());
            TimeSteal.bar(p, ChatFormatting.GOLD, "decay_hit", target.getDisplayName());
            return;
        }
        // nenhum ser na mira: o bloco olhado (e os em volta) crescem
        Vec3 eye = p.getEyePosition();
        HitResult hit = level.clip(new ClipContext(eye, eye.add(p.getViewVector(1.0F).scale(reach)), ClipContext.Block.OUTLINE,
                ClipContext.Fluid.NONE, p));
        if (!(hit instanceof BlockHitResult bh) || hit.getType() != HitResult.Type.BLOCK) {
            TimeSteal.bar(p, ChatFormatting.GRAY, "no_target");
            return;
        }
        List<BlockPos> plants = new ArrayList<>();
        int r = Config.DECAY_GROW_RADIUS.get();
        for (BlockPos pos : BlockPos.betweenClosed(bh.getBlockPos().offset(-r, -1, -r), bh.getBlockPos().offset(r, 1, r))) {
            BlockState s = level.getBlockState(pos);
            if (s.getBlock() instanceof BonemealableBlock bm && !(s.getBlock() instanceof net.minecraft.world.level.block.GrassBlock)
                    && bm.isValidBonemealTarget(level, pos, s, BonemealSource.INTERACTION)) {
                plants.add(pos.immutable());
            }
        }
        if (plants.isEmpty()) {
            TimeSteal.bar(p, ChatFormatting.GRAY, "decay_nothing");
            return;
        }
        if (!pay(p, Config.f(Config.DECAY_MANA), Config.DECAY_TIME.get())) return;
        int grown = 0;
        for (BlockPos pos : plants) {
            for (int i = 0; i < Config.DECAY_GROW_STEPS.get(); i++) {
                BlockState s = level.getBlockState(pos);
                if (!(s.getBlock() instanceof BonemealableBlock bm) || !bm.isValidBonemealTarget(level, pos, s, BonemealSource.INTERACTION)) break;
                bm.performBonemeal(level, level.getRandom(), pos, s, BonemealSource.INTERACTION);
            }
            grown++;
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, 8, 0.3D, 0.3D, 0.3D, 0.0D);
        }
        Vec3 c = Vec3.atBottomCenterOf(bh.getBlockPos().above());
        clockCircle(level, c, r + 0.8D);
        finishDecay(p, level, c);
        TimeSteal.bar(p, ChatFormatting.GOLD, "decay_plants", grown);
    }

    private static void finishDecay(ServerPlayer p, ServerLevel level, Vec3 at) {
        DECAY_READY.put(p.getUUID(), level.getGameTime() + Config.DECAY_COOLDOWN_TICKS.get());
        level.playSound(null, at.x, at.y, at.z, ChronoBubble.STASIS_START.get(), SoundSource.PLAYERS, 0.8F, 0.5F);
    }

    // ---------------------------------------------------------------- Aceleração

    static void accelerate(ServerPlayer p) {
        if (!ready(p, ACCEL_READY)) return;
        if (!pay(p, Config.f(Config.ACCEL_MANA), Config.ACCEL_TIME.get())) return;
        ACCEL_READY.put(p.getUUID(), p.level().getGameTime() + Config.ACCEL_COOLDOWN_TICKS.get());
        int ticks = Config.ACCEL_SECONDS.get() * 20, amp = Config.ACCEL_LEVEL.get() - 1;
        p.addEffect(new MobEffectInstance(MobEffects.SPEED, ticks, amp), p);
        p.addEffect(new MobEffectInstance(MobEffects.HASTE, ticks, amp), p);
        ServerLevel level = (ServerLevel) p.level();
        clockCircle(level, p.position().add(0.0D, 0.05D, 0.0D), 1.2D);
        level.sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 1.0D, p.getZ(), 20, 0.3D, 0.5D, 0.3D, 0.08D);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), ChronoBubble.STASIS_START.get(), SoundSource.PLAYERS, 0.7F, 2.0F);
        TimeSteal.bar(p, ChatFormatting.GOLD, "accelerate", Config.ACCEL_SECONDS.get());
    }

    /** Rastro dourado enquanto a Aceleração dura (chamado a cada tick do servidor). */
    private static void accelTrail(MinecraftServer server) {
        if (server.getTickCount() % 3 != 0) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            Long ready = ACCEL_READY.get(p.getUUID());
            if (ready == null) continue;
            long since = p.level().getGameTime() - (ready - Config.ACCEL_COOLDOWN_TICKS.get());
            if (since < 0 || since > Config.ACCEL_SECONDS.get() * 20L || !p.hasEffect(MobEffects.SPEED)) continue;
            ((ServerLevel) p.level()).sendParticles(GOLD, p.getX(), p.getY() + 0.6D, p.getZ(), 2, 0.25D, 0.4D, 0.25D, 0.0D);
        }
    }

    // ---------------------------------------------------------------- Chrono Anastasis

    static void anastasis(ServerPlayer p) {
        if (!ready(p, ANASTASIS_READY)) return;
        ServerLevel level = (ServerLevel) p.level();
        double r = Config.ANASTASIS_RADIUS.get() + (TimeMagic.fullSet(p) ? 4.0D : 0.0D);
        long now = level.getGameTime(), memory = Config.ANASTASIS_MEMORY_SECONDS.get() * 20L;
        Vec3 center = p.position();
        List<Lost> list = LOST.getOrDefault(level.dimension(), List.of());
        // o estado mais antigo de cada lugar (se explodiu duas vezes, volta ao original)
        Map<BlockPos, Lost> back = new HashMap<>();
        for (Lost l : list) {
            if (now - l.at > memory || l.pos.distToCenterSqr(center) > r * r) continue;
            back.putIfAbsent(l.pos, l);
        }
        List<LivingEntity> allies = level.getEntitiesOfClass(LivingEntity.class, new AABB(p.blockPosition()).inflate(r),
                e -> e.isAlive() && (e == p || ally(p, e)) && e.distanceToSqr(p) <= r * r && hasPast(e));
        if (back.isEmpty() && allies.isEmpty()) {
            TimeSteal.bar(p, ChatFormatting.GRAY, "anastasis_nothing");
            return;
        }
        if (!pay(p, Config.f(Config.ANASTASIS_MANA), Config.ANASTASIS_TIME.get())) return;
        ANASTASIS_READY.put(p.getUUID(), now + Config.ANASTASIS_COOLDOWN_TICKS.get());
        List<Lost> blocks = new ArrayList<>(back.values());
        blocks.sort(Comparator.comparingDouble(l -> l.pos.distToCenterSqr(center)));
        list.removeIf(l -> back.containsKey(l.pos));
        if (!blocks.isEmpty()) RESTORES.add(new Restore(level.dimension(), blocks, center));
        float cap = Config.f(Config.REVERSAL_CAP);
        for (LivingEntity e : allies) {
            undo(e, cap);
            level.sendParticles(GOLD, e.getX(), e.getY() + e.getBbHeight() * 0.5D, e.getZ(), 20, 0.4D, 0.5D, 0.4D, 0.0D);
        }
        PacketDistributor.sendToPlayersNear(level, null, center.x, center.y, center.z, 96.0D,
                new Payloads.Anastasis(center.x, center.y, center.z, (float) r, Config.ANASTASIS_TICKS.get() + 20));
        clockCircle(level, center.add(0.0D, 0.05D, 0.0D), r);
        level.playSound(null, center.x, center.y, center.z, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.5F, 0.6F);
        level.playSound(null, center.x, center.y, center.z, ChronoBubble.STASIS_START.get(), SoundSource.PLAYERS, 1.5F, 0.5F);
        TimeSteal.bar(p, ChatFormatting.GOLD, "anastasis", blocks.size(), allies.size());
    }

    static void tick(MinecraftServer server) {
        accelTrail(server);
        if (server.getTickCount() % 200 == 0) cleanup(server);
        if (RESTORES.isEmpty()) return;
        for (Iterator<Restore> it = RESTORES.iterator(); it.hasNext(); ) {
            Restore r = it.next();
            ServerLevel level = server.getLevel(r.dim);
            if (level == null) {
                it.remove();
                continue;
            }
            int per = Math.max(1, (int) Math.ceil(r.blocks.size() / (double) Config.ANASTASIS_TICKS.get()));
            for (int i = 0; i < per && r.next < r.blocks.size(); i++) {
                Lost l = r.blocks.get(r.next++);
                BlockState now = level.getBlockState(l.pos);
                // só volta onde ficou vazio (ar, fogo, água ou planta que se substitui); nada é apagado
                if (!now.isAir() && !now.canBeReplaced()) continue;
                if (!level.isLoaded(l.pos)) continue;
                level.setBlock(l.pos, l.state, Block.UPDATE_ALL);
                takeDrop(level, l);
                if (level.getRandom().nextInt(3) == 0) {
                    level.sendParticles(GOLD, l.pos.getX() + 0.5D, l.pos.getY() + 0.5D, l.pos.getZ() + 0.5D, 2, 0.3D, 0.3D, 0.3D, 0.0D);
                }
            }
            if (r.next >= r.blocks.size()) it.remove();
        }
    }

    /** Esquece o que já passou do tempo (golpes velhos e blocos de explosões antigas). */
    private static void cleanup(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        long memory = Config.ANASTASIS_MEMORY_SECONDS.get() * 20L;
        HURT.values().removeIf(d -> {
            prune(d, now);
            return d.isEmpty();
        });
        BAD.values().removeIf(d -> {
            pruneBad(d, now);
            return d.isEmpty();
        });
        for (Map.Entry<ResourceKey<Level>, List<Lost>> e : LOST.entrySet()) {
            ServerLevel level = server.getLevel(e.getKey());
            long t = level == null ? now : level.getGameTime();
            e.getValue().removeIf(l -> t - l.at > memory);
        }
    }

    /** O bloco que voltou "puxa" de volta o item que tinha caído na explosão (assim não dá para duplicar). */
    private static void takeDrop(ServerLevel level, Lost l) {
        Item item = l.state.getBlock().asItem();
        if (item == net.minecraft.world.item.Items.AIR) return;
        for (ItemEntity drop : level.getEntitiesOfClass(ItemEntity.class, new AABB(l.pos).inflate(8.0D),
                d -> d.isAlive() && d.getItem().is(item))) {
            drop.getItem().shrink(1);
            if (drop.getItem().isEmpty()) drop.discard();
            return;
        }
    }

    // ---------------------------------------------------------------- comum

    private static boolean ready(ServerPlayer p, Map<UUID, Long> map) {
        long now = p.level().getGameTime();
        Long ready = map.get(p.getUUID());
        if (ready != null && now < ready) {
            TimeSteal.bar(p, ChatFormatting.GRAY, "cooldown", TimeSteal.seconds((ready - now) / 20.0D));
            return false;
        }
        return true;
    }

    private static boolean pay(ServerPlayer p, float mana, int time) {
        if (!TimeMagic.canAfford(p, mana, time)) {
            TimeSteal.bar(p, ChatFormatting.RED, "no_mana_or_time");
            return false;
        }
        TimeMagic.spend(p, mana, time);
        return true;
    }

    private static boolean ally(ServerPlayer p, LivingEntity e) {
        return e instanceof Player || e instanceof OwnableEntity pet && p.equals(pet.getOwner());
    }

    /** Mostrador de relógio no chão: anel dourado, doze marcas e os dois ponteiros. */
    static void clockCircle(ServerLevel level, Vec3 c, double r) {
        int n = (int) Math.max(24, Math.min(160, r * 14));
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2.0D * i / n;
            level.sendParticles(GOLD, c.x + Math.cos(a) * r, c.y, c.z + Math.sin(a) * r, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
        for (int h = 0; h < 12; h++) {
            double a = Math.PI * 2.0D * h / 12.0D;
            level.sendParticles(ParticleTypes.END_ROD, c.x + Math.cos(a) * r * 0.85D, c.y + 0.05D, c.z + Math.sin(a) * r * 0.85D,
                    1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
        double hour = level.getGameTime() * 0.05D, minute = hour * 12.0D;
        for (double t = 0.1D; t <= 1.0D; t += 0.15D) {
            level.sendParticles(GOLD, c.x + Math.cos(hour) * r * 0.45D * t, c.y + 0.05D, c.z + Math.sin(hour) * r * 0.45D * t, 1, 0, 0, 0, 0);
            level.sendParticles(GOLD, c.x + Math.cos(minute) * r * 0.7D * t, c.y + 0.05D, c.z + Math.sin(minute) * r * 0.7D * t, 1, 0, 0, 0, 0);
        }
    }

    static void forget(UUID player) {
        HURT.remove(player);
        BAD.remove(player);
        REVERSAL_READY.remove(player);
        DECAY_READY.remove(player);
        ACCEL_READY.remove(player);
        ANASTASIS_READY.remove(player);
    }

    static void clear() {
        HURT.clear();
        BAD.clear();
        LOST.clear();
        RESTORES.clear();
        REVERSAL_READY.clear();
        DECAY_READY.clear();
        ACCEL_READY.clear();
        ANASTASIS_READY.clear();
    }
}
