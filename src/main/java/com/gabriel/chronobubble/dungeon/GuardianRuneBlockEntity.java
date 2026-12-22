package com.gabriel.chronobubble.dungeon;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

import java.util.UUID;

/**
 * Cuida do guardião de uma câmara: invoca um por vez, mostra a barra de vida, não o deixa sair da sala, larga a Pedra
 * de Selo sobre a runa quando ele morre e acende de novo depois de um tempo.
 */
public final class GuardianRuneBlockEntity extends BlockEntity {
    /** Quem vê a barra de vida e até onde o guardião pode ir antes de voltar para a runa. */
    private static final double SEEN = 24.0D, LEASH = 11.0D;

    private UUID guardian;
    private long readyAt;
    private int missing;
    private ServerBossEvent bar;

    public GuardianRuneBlockEntity(BlockPos pos, BlockState state) {
        super(DungeonContent.GUARDIAN_RUNE_ENTITY.get(), pos, state);
    }

    static void register(IEventBus bus) {
        bus.addListener(EventPriority.LOWEST, false, LivingDeathEvent.class, GuardianRuneBlockEntity::onDeath);
        bus.addListener((EntityJoinLevelEvent e) -> {
            if (e.getLevel() instanceof ServerLevel level && isStray(level, e.getEntity())) e.setCanceled(true);
        });
    }

    /** É o guardião de alguma runa? */
    public static boolean isGuardian(Entity e) {
        return e.hasData(DungeonContent.GUARDIAN.get());
    }

    /** Guardião que a runa já deu como perdido e trocou por outro (voltou de um portal ou de um chunk descarregado). */
    private static boolean isStray(ServerLevel level, Entity e) {
        if (!isGuardian(e)) return false;
        GlobalPos home = e.getData(DungeonContent.GUARDIAN.get()).rune();
        return home.dimension() == level.dimension() && level.isLoaded(home.pos())
                && level.getChunkSource().getChunkNow(home.pos().getX() >> 4, home.pos().getZ() >> 4) != null
                && level.getBlockEntity(home.pos()) instanceof GuardianRuneBlockEntity rune && !e.getUUID().equals(rune.guardian);
    }

    void serverTick(ServerLevel level, BlockPos pos, BlockState state) {
        if (level.getGameTime() % 5 == 0) check(level, pos, state);
    }

    void check(ServerLevel level, BlockPos pos, BlockState state) {
        Vec3 center = Vec3.atBottomCenterOf(pos.above());
        if (guardian != null) {
            watch(level, center, state.getValue(GuardianRuneBlock.GUARDIAN));
        } else if (state.getValue(GuardianRuneBlock.SPENT)) {
            if (level.getGameTime() >= readyAt) level.setBlock(pos, state.setValue(GuardianRuneBlock.SPENT, false), Block.UPDATE_ALL);
        } else if (level.getDifficulty() != Difficulty.PEACEFUL) {
            ServerPlayer near = nearest(level, center, DungeonConfig.GUARDIAN_RANGE.get());
            if (near != null) summon(level, pos, center, state.getValue(GuardianRuneBlock.GUARDIAN), near);
        }
    }

    private static ServerPlayer nearest(ServerLevel level, Vec3 center, double range) {
        ServerPlayer best = null;
        double d = range * range;
        for (ServerPlayer p : level.players()) {
            double at = p.position().distanceToSqr(center);
            if (at <= d && p.isAlive() && !p.isCreative() && !p.isSpectator()) {
                best = p;
                d = at;
            }
        }
        return best;
    }

    private void summon(ServerLevel level, BlockPos pos, Vec3 center, GuardianKind kind, ServerPlayer target) {
        Mob mob = kind.entity().create(level, EntitySpawnReason.TRIGGERED);
        if (mob == null) return;
        mob.snapTo(center.x, center.y, center.z, target.getYRot() + 180.0F, 0.0F);
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.TRIGGERED, null);
        var health = mob.getAttribute(Attributes.MAX_HEALTH);
        if (health != null) health.setBaseValue(health.getBaseValue() * DungeonConfig.GUARDIAN_HEALTH.get());
        if (health != null) health.removeModifiers();                      // o "líder" sorteado do zumbi teria até 5x mais vida
        var calls = mob.getAttribute(Attributes.SPAWN_REINFORCEMENTS_CHANCE);
        if (calls != null) calls.removeModifiers();
        mob.setHealth(mob.getMaxHealth());
        mob.setCustomName(Component.translatable("entity.chrono_bubble.guardian_" + kind.getSerializedName()));
        mob.setPersistenceRequired();
        mob.setData(DungeonContent.GUARDIAN.get(), new DungeonContent.Guardian(kind, GlobalPos.of(level.dimension(), pos.immutable())));
        mob.setTarget(target);
        guardian = mob.getUUID();                                           // antes de entrar no mundo: quem não é o da runa não entra
        if (!level.addFreshEntity(mob)) {
            guardian = null;
            return;
        }
        missing = 0;
        setChanged();
        level.playSound(null, pos, SoundEvents.EVOKER_PREPARE_SUMMON, SoundSource.HOSTILE, 1.0F, 0.7F);
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, center.x, center.y + 0.5D, center.z, 24, 0.5D, 0.6D, 0.5D, 0.03D);
    }

    private void watch(ServerLevel level, Vec3 center, GuardianKind kind) {
        if (level.getEntity(guardian) instanceof Mob mob && mob.isAlive()) {
            missing = 0;
            if (mob.position().distanceToSqr(center) > LEASH * LEASH) mob.teleportTo(center.x, center.y, center.z);
            if (bar == null) {
                bar = new ServerBossEvent(UUID.randomUUID(), mob.getDisplayName(), kind.color, BossEvent.BossBarOverlay.PROGRESS);
            }
            bar.setProgress(Math.clamp(mob.getHealth() / mob.getMaxHealth(), 0.0F, 1.0F));
            for (ServerPlayer p : level.players()) {
                if (p.position().distanceToSqr(center) <= SEEN * SEEN) bar.addPlayer(p);
            }
            for (ServerPlayer p : java.util.List.copyOf(bar.getPlayers())) {
                if (p.level() != level || p.position().distanceToSqr(center) > SEEN * SEEN) bar.removePlayer(p);
            }
            return;
        }
        hideBar();
        // sem ninguém perto, as entidades podem só não estar carregadas: não conta
        boolean seen = level.players().stream().anyMatch(p -> p.position().distanceToSqr(center) <= SEEN * SEEN);
        if (seen && DungeonRules.guardianLost(++missing)) {
            guardian = null;
            missing = 0;
            setChanged();
        }
    }

    /** O guardião morreu: apaga a runa e larga a pedra em cima dela (ele pode ter morrido dentro de uma parede). */
    private static void onDeath(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        if (event.isCanceled() || !(dead.level() instanceof ServerLevel here) || !dead.hasData(DungeonContent.GUARDIAN.get())) return;
        DungeonContent.Guardian mark = dead.getData(DungeonContent.GUARDIAN.get());
        dead.removeData(DungeonContent.GUARDIAN.get());                    // uma pedra só, aconteça o que acontecer
        ServerLevel home = here.getServer().getLevel(mark.rune().dimension());
        BlockPos pos = mark.rune().pos();
        if (home != null && home.getBlockEntity(pos) instanceof GuardianRuneBlockEntity rune) {
            if (!dead.getUUID().equals(rune.guardian)) return;               // já foi trocado por outro: sem pedra
            rune.defeated(home, pos);
            drop(home, Vec3.atBottomCenterOf(pos.above()), mark.kind());
        } else {
            drop(here, dead.position(), mark.kind());
        }
    }

    private void defeated(ServerLevel level, BlockPos pos) {
        guardian = null;
        missing = 0;
        readyAt = level.getGameTime() + DungeonConfig.GUARDIAN_RESPAWN_MINUTES.get() * 1200L;
        hideBar();
        level.setBlock(pos, getBlockState().setValue(GuardianRuneBlock.SPENT, true), Block.UPDATE_ALL);
        level.playSound(null, pos, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1.0F, 0.8F);
        setChanged();
    }

    private static void drop(ServerLevel level, Vec3 at, GuardianKind kind) {
        ItemEntity item = new ItemEntity(level, at.x, at.y + 0.2D, at.z, new ItemStack(kind.stone()), 0.0D, 0.2D, 0.0D);
        item.setDefaultPickUpDelay();
        item.setGlowingTag(true);
        level.addFreshEntity(item);
    }

    private void hideBar() {
        if (bar != null) bar.removeAllPlayers();
        bar = null;
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        hideBar();
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.storeNullable("guardian", UUIDUtil.CODEC, guardian);
        output.putLong("ready_at", readyAt);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        guardian = input.read("guardian", UUIDUtil.CODEC).orElse(null);
        readyAt = input.getLongOr("ready_at", 0L);
    }
}
