package com.gabriel.chronobubble;

import com.gabriel.chronobubble.common.Messages;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Transmutação, slot 4: <b>Alquimia</b>. Tudo o que ela muda é temporário e volta sozinho depois de
 * {@code alchemy_seconds}:
 * <ul>
 *   <li>Tecla: os blocos em volta do ponto da mira mudam de matéria — terra, pedra e outros blocos sólidos viram vidro,
 *   água vira gelo e lava vira obsidiana.</li>
 *   <li>Shift: uma ponte de folhas para a frente (segue a inclinação do olhar, até 45°).</li>
 *   <li>Alt: uma muralha de tijolos de pedra 3 blocos à frente.</li>
 * </ul>
 * Quebrar um bloco transmutado só o devolve ao original na hora (não dá para farmar vidro, gelo ou obsidiana). Ao
 * desligar o servidor, tudo volta antes de salvar o mundo.
 */
public final class AlchemyMagic {
    /** Até onde a mira alcança (blocos). */
    private static final double RANGE = 24.0D;
    /** Blocos mais duros que isto (obsidiana, blocos indestrutíveis...) não viram vidro. */
    private static final float MAX_HARDNESS = 25.0F;
    /** Muralha: largura, altura e distância à frente. Mude aqui se quiser uma muralha maior. */
    private static final int WALL_WIDTH = 5, WALL_HEIGHT = 3, WALL_DISTANCE = 3;
    /** Largura da ponte (1 = um bloco; 3 = um bloco de cada lado). */
    private static final int BRIDGE_WIDTH = 3;

    private record Change(ResourceKey<Level> dim, BlockState original, BlockState placed, long until) {
    }

    /** Posições mudadas (por mundo e posição) e o que havia lá antes. */
    private static final Map<String, Change> CHANGES = new LinkedHashMap<>();
    private static final Map<String, BlockPos> POSITIONS = new LinkedHashMap<>();

    private AlchemyMagic() {
    }

    static void register(IEventBus bus) {
        bus.addListener(AlchemyMagic::onServerTick);
        bus.addListener(AlchemyMagic::onBreak);
        bus.addListener((ServerStoppingEvent e) -> revertAll(e.getServer()));
    }

    static void cast(ServerPlayer p, int mode) {
        if (!TransmutationMagic.ready(p, TransmutationMagic.ALCHEMY)) return;
        switch (mode) {
            case Payloads.SHIFT -> bridge(p);
            case Payloads.ALT -> wall(p);
            default -> transmute(p);
        }
    }

    // ---------- Tecla: transmutar a área na mira ----------

    private static void transmute(ServerPlayer p) {
        ServerLevel level = (ServerLevel) p.level();
        Vec3 eye = p.getEyePosition();
        BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(p.getViewVector(1.0F).scale(RANGE)),
                ClipContext.Block.OUTLINE, ClipContext.Fluid.SOURCE_ONLY, p));
        if (hit.getType() == HitResult.Type.MISS) {
            Messages.bar(p, ChatFormatting.GRAY, "alchemy_nothing");
            return;
        }
        BlockPos center = hit.getBlockPos();
        int r = TransmutationConfig.ALCHEMY_RADIUS.get();
        List<BlockPos> targets = new ArrayList<>();
        List<BlockState> results = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-r, -r, -r), center.offset(r, r, r))) {
            if (pos.distSqr(center) > r * r + 0.5D || tracked(level, pos) || !p.mayInteract(level, pos)) continue;
            BlockState now = level.getBlockState(pos);
            BlockState result = transmuted(level, pos, now);
            if (result == null) continue;
            targets.add(pos.immutable());
            results.add(result);
        }
        if (targets.isEmpty()) {
            Messages.bar(p, ChatFormatting.GRAY, "alchemy_nothing");
            return;
        }
        if (!TransmutationMagic.pay(p, TransmutationMagic.ALCHEMY, TransmutationConfig.ALCHEMY_MANA.get(), TransmutationConfig.ALCHEMY_COOLDOWN.get())) return;
        for (int i = 0; i < targets.size(); i++) place(level, targets.get(i), results.get(i));
        effects(level, Vec3.atCenterOf(center), targets.size());
        Messages.bar(p, ChatFormatting.LIGHT_PURPLE, "alchemy_done", targets.size());
    }

    /** No que este bloco vira (ou null se ele não muda). */
    private static BlockState transmuted(ServerLevel level, BlockPos pos, BlockState state) {
        if (state.isAir() || level.getBlockEntity(pos) != null) return null;
        var fluid = state.getFluidState();
        if (state.liquid()) {
            if (!fluid.isSource()) return null;
            if (fluid.is(FluidTags.WATER)) return Blocks.ICE.defaultBlockState();
            if (fluid.is(FluidTags.LAVA)) return Blocks.OBSIDIAN.defaultBlockState();
            return null;
        }
        float hardness = state.getDestroySpeed(level, pos);
        if (hardness < 0.0F || hardness > MAX_HARDNESS || !state.isCollisionShapeFullBlock(level, pos)) return null;
        if (state.is(Blocks.GLASS) || state.is(Blocks.ICE) || state.is(Blocks.OBSIDIAN)) return null;
        return Blocks.GLASS.defaultBlockState();
    }

    // ---------- Shift: ponte de folhas ----------

    private static void bridge(ServerPlayer p) {
        ServerLevel level = (ServerLevel) p.level();
        Direction forward = p.getDirection();
        Direction side = forward.getClockWise();
        double slope = Math.max(-1.0D, Math.min(1.0D, -Math.tan(Math.toRadians(p.getXRot()))));
        BlockPos feet = BlockPos.containing(p.getX(), p.getY() - 0.01D, p.getZ());
        BlockState leaves = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        List<BlockPos> targets = new ArrayList<>();
        int half = BRIDGE_WIDTH / 2;
        for (int i = 1; i <= TransmutationConfig.BRIDGE_LENGTH.get(); i++) {
            int dy = (int) Math.round(i * slope) - 1;
            for (int w = -half; w <= half; w++) {
                BlockPos pos = feet.relative(forward, i).relative(side, w).above(dy);
                if (canBuild(p, level, pos)) targets.add(pos.immutable());
            }
        }
        build(p, level, targets, leaves, TransmutationConfig.BRIDGE_MANA.get(), "alchemy_bridge");
    }

    // ---------- Alt: muralha de pedra ----------

    private static void wall(ServerPlayer p) {
        ServerLevel level = (ServerLevel) p.level();
        Direction forward = p.getDirection();
        Direction side = forward.getClockWise();
        BlockPos base = BlockPos.containing(p.getX(), p.getY() + 0.01D, p.getZ()).relative(forward, WALL_DISTANCE);
        List<BlockPos> targets = new ArrayList<>();
        int half = WALL_WIDTH / 2;
        for (int w = -half; w <= half; w++) {
            for (int h = 0; h < WALL_HEIGHT; h++) {
                BlockPos pos = base.relative(side, w).above(h);
                if (canBuild(p, level, pos)) targets.add(pos.immutable());
            }
        }
        build(p, level, targets, Blocks.STONE_BRICKS.defaultBlockState(), TransmutationConfig.WALL_MANA.get(), "alchemy_wall");
    }

    /** Dá para pôr um bloco aqui: está vazio (ar ou líquido), ninguém está em pé ali e o lugar não é protegido. */
    private static boolean canBuild(ServerPlayer p, ServerLevel level, BlockPos pos) {
        if (!level.isInWorldBounds(pos) || tracked(level, pos) || !p.mayInteract(level, pos)) return false;
        BlockState now = level.getBlockState(pos);
        if (!now.isAir() && !now.liquid()) return false;
        return level.getEntitiesOfClass(LivingEntity.class, new AABB(pos)).isEmpty();
    }

    private static void build(ServerPlayer p, ServerLevel level, List<BlockPos> targets, BlockState block, double mana, String msg) {
        if (targets.isEmpty()) {
            Messages.bar(p, ChatFormatting.GRAY, "alchemy_blocked");
            return;
        }
        if (!TransmutationMagic.pay(p, TransmutationMagic.ALCHEMY, mana, TransmutationConfig.ALCHEMY_COOLDOWN.get())) return;
        for (BlockPos pos : targets) place(level, pos, block);
        effects(level, Vec3.atCenterOf(targets.get(targets.size() / 2)), targets.size());
        Messages.bar(p, ChatFormatting.LIGHT_PURPLE, msg);
    }

    // ---------- guardar e desfazer ----------

    private static String key(Level level, BlockPos pos) {
        return level.dimension().identifier() + "|" + pos.asLong();
    }

    /** Há um bloco temporário nosso ali? (Quebrar um só devolve o original.) */
    public static boolean isTemporary(Level level, BlockPos pos) {
        return tracked(level, pos);
    }

    private static boolean tracked(Level level, BlockPos pos) {
        return CHANGES.containsKey(key(level, pos));
    }

    private static void place(ServerLevel level, BlockPos pos, BlockState block) {
        place(level, pos, block, TransmutationConfig.ALCHEMY_SECONDS.get() * 20);
    }

    /** P\u00f5e um bloco tempor\u00e1rio num lugar vazio (usado tamb\u00e9m pelo orbe de luz do Clar\u00e3o); false se n\u00e3o deu. */
    static boolean placeTemporary(ServerLevel level, BlockPos pos, BlockState block, int ticks) {
        if (!level.isInWorldBounds(pos) || tracked(level, pos) || !level.getBlockState(pos).isAir()) return false;
        place(level, pos, block, ticks);
        return true;
    }

    /** Luz invis\u00edvel tempor\u00e1ria (Forma de Luz), sem part\u00edculas: s\u00f3 em ar ou onde j\u00e1 h\u00e1 uma luz nossa. */
    static void placeLight(ServerLevel level, BlockPos pos, int ticks) {
        if (!level.isInWorldBounds(pos) || !level.getBlockState(pos).isAir()) {
            String k = key(level, pos);
            Change c = CHANGES.get(k);
            if (c != null && c.placed().is(net.minecraft.world.level.block.Blocks.LIGHT)) {   // renova o tempo
                CHANGES.put(k, new Change(c.dim(), c.original(), c.placed(), level.getGameTime() + ticks));
            }
            return;
        }
        if (tracked(level, pos)) return;
        String k = key(level, pos);
        CHANGES.put(k, new Change(level.dimension(), level.getBlockState(pos),
                net.minecraft.world.level.block.Blocks.LIGHT.defaultBlockState(), level.getGameTime() + ticks));
        POSITIONS.put(k, pos);
        level.setBlock(pos, net.minecraft.world.level.block.Blocks.LIGHT.defaultBlockState(), Block.UPDATE_ALL);
    }

    private static void place(ServerLevel level, BlockPos pos, BlockState block, int ticks) {
        BlockState original = level.getBlockState(pos);
        String k = key(level, pos);
        CHANGES.put(k, new Change(level.dimension(), original, block, level.getGameTime() + ticks));
        POSITIONS.put(k, pos);
        level.setBlock(pos, block, Block.UPDATE_ALL);
        if (level.getRandom().nextInt(3) == 0) {
            level.sendParticles(ParticleTypes.ENCHANT, pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, 3, 0.3D, 0.3D, 0.3D, 0.5D);
        }
    }

    /** O lugar deixou de existir (a arena caiu): o bloco original não volta mais ali. */
    public static void forget(ServerLevel level, BlockPos pos) {
        if (CHANGES.isEmpty()) return;
        String k = key(level, pos);
        CHANGES.remove(k);
        POSITIONS.remove(k);
    }

    /** Põe o bloco original de volta (se ninguém colocou outra coisa ali no meio tempo). */
    private static void revert(ServerLevel level, BlockPos pos, Change c) {
        BlockState now = level.getBlockState(pos);
        boolean untouched = now == c.placed() || now.isAir() || now.liquid() && c.original().liquid()
                || now.is(c.placed().getBlock());
        if (!untouched) return;
        level.setBlock(pos, c.original(), Block.UPDATE_ALL);
        level.sendParticles(ParticleTypes.WAX_OFF, pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, 1, 0.2D, 0.2D, 0.2D, 0.0D);
    }

    private static void onServerTick(ServerTickEvent.Post event) {
        if (CHANGES.isEmpty()) return;
        MinecraftServer server = event.getServer();
        Iterator<Map.Entry<String, Change>> it = CHANGES.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, Change> e = it.next();
            Change c = e.getValue();
            ServerLevel level = server.getLevel(c.dim());
            if (level == null) {
                it.remove();
                POSITIONS.remove(e.getKey());
                continue;
            }
            BlockPos pos = POSITIONS.get(e.getKey());
            if (level.getGameTime() < c.until() || !level.isLoaded(pos)) continue;   // espera o chunk carregar
            revert(level, pos, c);
            it.remove();
            POSITIONS.remove(e.getKey());
        }
    }

    /** Quebrar um bloco transmutado devolve o original na hora, sem drop. */
    private static void onBreak(BreakBlockEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        String k = key(level, event.getPos());
        Change c = CHANGES.remove(k);
        if (c == null) return;
        POSITIONS.remove(k);
        event.setCanceled(true);
        level.setBlock(event.getPos(), c.original(), Block.UPDATE_ALL);
    }

    /** O servidor vai desligar: tudo volta ao normal antes de o mundo ser salvo. */
    private static void revertAll(MinecraftServer server) {
        for (Map.Entry<String, Change> e : CHANGES.entrySet()) {
            ServerLevel level = server.getLevel(e.getValue().dim());
            if (level != null) revert(level, POSITIONS.get(e.getKey()), e.getValue());
        }
        CHANGES.clear();
        POSITIONS.clear();
    }

    private static void effects(ServerLevel level, Vec3 at, int count) {
        level.sendParticles(ParticleTypes.WITCH, at.x, at.y, at.z, Math.min(40, 8 + count), 1.0D, 0.8D, 1.0D, 0.02D);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.2F, 1.2F);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.EVOKER_CAST_SPELL, SoundSource.PLAYERS, 0.6F, 1.4F);
    }
}
