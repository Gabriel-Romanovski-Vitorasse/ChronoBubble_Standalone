package com.gabriel.chronobubble;

import com.gabriel.chronobubble.common.Messages;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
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
 * Sacrifício do Cubo (slot 3), inspirado no Spaces Sacrifice: o espaço é recortado em caixas de vidro.
 * <ul>
 *   <li>toque: um poliedro (3×3×15) que sai da frente do mago na direção do olhar e apaga tudo o que estiver dentro;</li>
 *   <li>Alt: um cubo grande onde se mira, gastando Fragmentos de Espaço;</li>
 *   <li>Shift: a prisão de vidro.</li>
 * </ul>
 * O círculo do Mana Method ({@link ManaCircles}) amplia os três; ele só se gasta quando a magia sai.
 * Os dois golpes têm tensão (as arestas se traçando) e o dano sai no estalo, como o Corte.
 */
final class SpaceCube {
    private static final int KEY_PRISM = 2, KEY_BIG = 12, KEY_PRISON = 22;

    /** Uma caixa orientada: começa em {@code origin}, vai {@code length} em {@code dir}, seção {@code width × height}. */
    record Box(Vec3 origin, Vec3 dir, double width, double height, double length) {
        Vec3 side() {
            Vec3 s = dir.cross(new Vec3(0, 1, 0));
            return s.lengthSqr() < 1.0E-6D ? new Vec3(1, 0, 0) : s.normalize();
        }

        Vec3 up() {
            return side().cross(dir).normalize();
        }

        Vec3 center() {
            return origin.add(dir.scale(length / 2.0D));
        }

        /** A caixa alinhada que envolve esta. */
        AABB bounds() {
            Vec3 a = side().scale(width / 2.0D), b = up().scale(height / 2.0D), end = origin.add(dir.scale(length));
            AABB box = new AABB(origin, end);
            double ex = Math.abs(a.x) + Math.abs(b.x), ey = Math.abs(a.y) + Math.abs(b.y), ez = Math.abs(a.z) + Math.abs(b.z);
            return box.inflate(ex, ey, ez);
        }

        /** O centro do corpo de {@code e} está dentro da caixa (alargada pela metade do corpo)? */
        boolean holds(LivingEntity e) {
            Vec3 p = e.getBoundingBox().getCenter().subtract(origin);
            double along = p.dot(dir), w = e.getBbWidth() / 2.0D, h = e.getBbHeight() / 2.0D;
            return along >= -w && along <= length + w && Math.abs(p.dot(side())) <= width / 2.0D + w && Math.abs(p.dot(up())) <= height / 2.0D + h;
        }
    }

    /** Um golpe em tensão: a caixa fica presa onde foi lançada e estala depois de {@code windup} ticks. */
    private record Pending(Box box, int[][] blocks, float damage, int eraseLimit, long castAt, int windup, ResourceKey<Level> dim) {
    }

    private static final Map<UUID, Pending> PENDING = new HashMap<>();

    private SpaceCube() {
    }

    static void cast(ServerPlayer p, int mode) {
        if (PENDING.containsKey(p.getUUID())) return;
        if (mode == Payloads.SHIFT) prison(p);
        else if (mode == Payloads.ALT) bigCube(p);
        else prism(p);
    }

    // ---------------------------------------------------------------- poliedro (toque)

    private static void prism(ServerPlayer p) {
        int stage = ManaCircles.stage(p);
        if (!SpatialMagic.pay(p, KEY_PRISM, SpatialMagic.CUBE, ManaMethodRules.manaCost(SpatialConfig.PRISM_MANA.get(), stage), SpatialConfig.PRISM_COOLDOWN.get())) return;
        ManaCircles.spend(p);
        double[] size = ManaMethodRules.prism(stage, SpatialConfig.PRISM_WIDTH.get(), SpatialConfig.PRISM_HEIGHT.get(), SpatialConfig.PRISM_LENGTH.get());
        Vec3 dir = p.getViewVector(1.0F).normalize(), origin = p.getEyePosition().add(dir);
        Box box = new Box(origin, dir, size[0], size[1], size[2]);
        // com largura par, o centro de um bloco pode cair bem na borda dos dois lados: o desvio mínimo escolhe um só
        Vec3 o = stage > 0 ? origin.add(box.side().add(box.up()).scale(1.0E-4D)) : origin;
        AABB body = p.getBoundingBox();
        int[][] blocks = SpatialShapes.outsideColumn(SpatialShapes.prism(o.x, o.y, o.z, dir.x, dir.y, dir.z, box.width(),
                box.height(), box.length()), body.minX, body.minZ, body.maxX, body.maxZ, body.maxY);
        prepare(p, box, blocks, SpatialConfig.PRISM_DAMAGE.get().floatValue() + ManaMethodRules.bonus(stage),
                ManaMethodRules.eraseLimit(stage, SpatialConfig.PRISM_ERASE_LIMIT.get()), ManaMethodRules.windup(stage, SpatialConfig.PRISM_WINDUP.get()));
    }

    // ---------------------------------------------------------------- cubo grande (Alt)

    private static void bigCube(ServerPlayer p) {
        if (!SpatialMagic.COOLDOWNS.ready(p, KEY_BIG)) return;
        int cost = SpatialConfig.BIG_CUBE_FRAGMENTS.get();
        if (!SpatialRules.canAffordFragments(SpaceFragments.count(p), cost)) {
            Messages.bar(p, ChatFormatting.GRAY, "spatial_no_fragments", cost);
            return;
        }
        double range = SpatialConfig.BIG_CUBE_RANGE.get();
        LivingEntity target = SpatialAim.entity(p, range);
        BlockPos c = BlockPos.containing(target != null ? target.getBoundingBox().getCenter() : SpatialAim.point(p, range));
        int stage = ManaCircles.stage(p);
        if (!SpatialMagic.pay(p, KEY_BIG, SpatialMagic.CUBE, ManaMethodRules.manaCost(SpatialConfig.BIG_CUBE_MANA.get(), stage), SpatialConfig.BIG_CUBE_COOLDOWN.get())) return;
        ManaCircles.spend(p);
        SpaceFragments.spend(p, cost);
        int size = ManaMethodRules.cube(stage, SpatialConfig.BIG_CUBE_SIZE.get() | 1);
        Vec3 corner = new Vec3(c.getX() - size / 2, c.getY() - size / 2, c.getZ() - size / 2);
        Box box = new Box(corner.add(0, size / 2.0D, size / 2.0D), new Vec3(1, 0, 0), size, size, size);
        int[][] blocks = SpatialShapes.block(c.getX(), c.getY(), c.getZ(), size);
        if (stage > 0) {                                                       // ampliado, ele alcança o próprio mago: o chão dele fica
            AABB body = p.getBoundingBox();
            blocks = SpatialShapes.outsideColumn(blocks, body.minX, body.minZ, body.maxX, body.maxZ, body.maxY);
        }
        prepare(p, box, blocks, SpatialConfig.BIG_CUBE_DAMAGE.get().floatValue() + ManaMethodRules.bonus(stage),
                ManaMethodRules.eraseLimit(stage, SpatialConfig.BIG_CUBE_ERASE_LIMIT.get()), ManaMethodRules.windup(stage, SpatialConfig.BIG_CUBE_WINDUP.get()));
    }

    // ---------------------------------------------------------------- tensão e estalo

    private static void prepare(ServerPlayer p, Box box, int[][] blocks, float damage, int eraseLimit, int windup) {
        ServerLevel level = (ServerLevel) p.level();
        Pending c = new Pending(box, blocks, damage, eraseLimit, level.getGameTime(), windup, level.dimension());
        if (windup <= 0) {
            snap(p, c);
            return;
        }
        PENDING.put(p.getUUID(), c);
        send(level, p, Payloads.SpatialBox.TENSION, box, windup);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0F, 0.5F);
        Vec3 m = box.center();
        level.playSound(null, m.x, m.y, m.z, SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.6F, 1.8F);
    }

    /** O estalo: apaga os blocos da caixa (do mais perto ao mais longe), fere quem está dentro e desenha o golpe. */
    private static void snap(ServerPlayer p, Pending c) {
        ServerLevel level = (ServerLevel) p.level();
        List<BlockPos> positions = new ArrayList<>(c.blocks().length);
        for (int[] b : c.blocks()) positions.add(new BlockPos(b[0], b[1], b[2]));
        SpatialErase.erase(p, level, positions, c.eraseLimit());
        int hits = 0;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, c.box().bounds().inflate(1.0D),
                e -> e != p && e.isAlive() && com.gabriel.chronobubble.common.Combat.canHurt(p, e) && c.box().holds(e))) {
            float crush = shatter(level, e, p.getUUID()) ? SpatialConfig.CRUSH_BONUS.get().floatValue() : 1.0F;
            SpatialCut.hurt(p, e, c.damage() * crush);
            hits++;
        }
        SpaceFragments.add(p, hits);
        send(level, p, Payloads.SpatialBox.SNAP, c.box(), CubeTimeline.TOTAL);
        Vec3 m = c.box().center();
        level.playSound(null, m.x, m.y, m.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.6F, 0.7F);
        level.playSound(null, m.x, m.y, m.z, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1.4F, 0.5F);
        level.playSound(null, m.x, m.y, m.z, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.PLAYERS, 0.7F, 1.4F);
    }

    private static void send(ServerLevel level, ServerPlayer p, int kind, Box box, int ticks) {
        Vec3 m = box.center();
        PacketDistributor.sendToPlayersNear(level, null, m.x, m.y, m.z, 96.0D, new Payloads.SpatialBox(kind, p.getId(), box.origin(), box.dir(),
                (float) box.width(), (float) box.height(), (float) box.length(), ticks));
    }

    // ---------------------------------------------------------------- prisão (Shift)

    /** Uma cela de vidro: quem está preso, onde, até quando. Continua mesmo se o mago morrer. */
    private static final class Cell {
        final int prisoner;
        final java.util.UUID owner;
        final ResourceKey<Level> dim;
        final AABB box;
        final long until;

        Cell(int prisoner, java.util.UUID owner, ResourceKey<Level> dim, AABB box, long until) {
            this.prisoner = prisoner;
            this.owner = owner;
            this.dim = dim;
            this.box = box;
            this.until = until;
        }
    }

    private static final List<Cell> CELLS = new ArrayList<>();

    /**
     * Prende o alvo da mira numa cela de vidro: ele não sai (quem escapa, por pérola ou teleporte, volta no tick
     * seguinte) e projéteis não entram nem saem. Chefes não podem ser presos. A cela não mexe em blocos.
     */
    private static void prison(ServerPlayer p) {
        if (!SpatialMagic.COOLDOWNS.ready(p, KEY_PRISON)) return;
        LivingEntity target = SpatialAim.entity(p, SpatialConfig.PRISON_RANGE.get());
        if (target == null) {
            Messages.bar(p, ChatFormatting.GRAY, "spatial_no_target");
            return;
        }
        if (isBoss(target)) {
            Messages.bar(p, ChatFormatting.GRAY, "spatial_boss");
            return;
        }
        int stage = ManaCircles.stage(p);
        if (!SpatialMagic.pay(p, KEY_PRISON, SpatialMagic.CUBE, ManaMethodRules.manaCost(SpatialConfig.PRISON_MANA.get(), stage), SpatialConfig.PRISON_COOLDOWN.get())) return;
        ManaCircles.spend(p);
        ServerLevel level = (ServerLevel) p.level();
        int ticks = SpatialConfig.PRISON_TICKS.get(), extra = target instanceof net.minecraft.world.entity.player.Player ? 0
                : 20 * SpaceFragments.spend(p, SpatialConfig.PRISON_FRAGMENTS.get());
        lock(p, level, target, ticks + extra);
        if (stage > 0) {
            level.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(PRISON_SPREAD), e -> e != p && e != target && e.isAlive()
                            && e.distanceToSqr(target) <= PRISON_SPREAD * PRISON_SPREAD && enemy(p, e) && !isBoss(e) && !locked(level, e))
                    .stream().sorted(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(target))).limit(ManaMethodRules.extraPrisoners(stage))
                    .forEach(e -> lock(p, level, e, ticks));
        }
    }

    /** Até onde do alvo a prisão ampliada procura mais inimigos. */
    private static final double PRISON_SPREAD = 5.0D;

    private static boolean isBoss(LivingEntity e) {
        return TimeAging.isBoss(e) || e.getType().builtInRegistryHolder().is(net.neoforged.neoforge.common.Tags.EntityTypes.BOSSES);
    }

    /** Alguém que a prisão pega sem ter sido mirado: monstros, jogadores que dá para ferir e quem está atacando o mago. */
    private static boolean enemy(ServerPlayer p, LivingEntity e) {
        if (!com.gabriel.chronobubble.common.Combat.canHurt(p, e)) return false;
        return e instanceof net.minecraft.world.entity.monster.Enemy || e instanceof net.minecraft.world.entity.player.Player
                || e instanceof net.minecraft.world.entity.Mob m && m.getTarget() == p;
    }

    private static boolean locked(ServerLevel level, LivingEntity e) {
        for (Cell c : CELLS) if (c.prisoner == e.getId() && c.dim == level.dimension()) return true;
        return false;
    }

    /** Fecha uma cela em volta de {@code target} por {@code ticks}. */
    private static void lock(ServerPlayer p, ServerLevel level, LivingEntity target, int ticks) {
        AABB body = target.getBoundingBox();
        AABB box = new AABB(body.minX - 0.6D, body.minY, body.minZ - 0.6D, body.maxX + 0.6D, body.maxY + 0.4D, body.maxZ + 0.6D);
        CELLS.add(new Cell(target.getId(), p.getUUID(), level.dimension(), box, level.getGameTime() + ticks));
        cellFx(level, Payloads.SpatialFx.PRISON, target.getId(), box, ticks);
        Vec3 c = box.getCenter();
        level.playSound(null, c.x, c.y, c.z, SoundEvents.AMETHYST_BLOCK_PLACE, SoundSource.PLAYERS, 1.4F, 0.6F);
        level.playSound(null, c.x, c.y, c.z, SoundEvents.GLASS_PLACE, SoundSource.PLAYERS, 1.2F, 0.8F);
    }

    private static void tickCells(MinecraftServer server) {
        for (Iterator<Cell> it = CELLS.iterator(); it.hasNext(); ) {
            Cell c = it.next();
            ServerLevel level = server.getLevel(c.dim);
            if (level == null) {
                it.remove();
                continue;
            }
            var e = level.getEntity(c.prisoner);
            if (!(e instanceof LivingEntity prisoner) || !prisoner.isAlive() || level.getGameTime() >= c.until) {
                cellFx(level, Payloads.SpatialFx.PRISON_BREAK, c.prisoner, c.box, 12);
                Vec3 m = c.box.getCenter();
                level.playSound(null, m.x, m.y, m.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.2F, 0.9F);
                it.remove();
                continue;
            }
            prisoner.resetFallDistance();                                          // preso no ar: a queda conta de quando ele sai
            AABB body = prisoner.getBoundingBox(), wall = c.box.inflate(1.0E-3D);
            if (body.minX < wall.minX || body.maxX > wall.maxX || body.minY < wall.minY || body.maxY > wall.maxY
                    || body.minZ < wall.minZ || body.maxZ > wall.maxZ) {             // escapou (pérola, teleporte, empurrão)
                double[] to = PrisonRules.clamp(new double[] { prisoner.getX(), prisoner.getY(), prisoner.getZ() },
                        new double[] { c.box.minX, c.box.minY, c.box.minZ }, new double[] { c.box.maxX, c.box.maxY, c.box.maxZ },
                        prisoner.getBbWidth() / 2.0D, prisoner.getBbHeight());
                if (prisoner.level() == level) prisoner.teleportTo(to[0], to[1], to[2]);
                prisoner.setDeltaMovement(Vec3.ZERO);
            }
            stopProjectiles(level, c.box);
        }
    }

    /** Projéteis que cruzam a parede da cela (de fora para dentro ou de dentro para fora) se desfazem nela. */
    private static void stopProjectiles(ServerLevel level, AABB box) {
        for (var proj : level.getEntitiesOfClass(net.minecraft.world.entity.projectile.Projectile.class, box.inflate(4.0D))) {
            Vec3 now = proj.position(), next = now.add(proj.getDeltaMovement());
            boolean inWall = PrisonRules.inWall(new double[] { now.x, now.y, now.z }, new double[] { box.minX, box.minY, box.minZ },
                    new double[] { box.maxX, box.maxY, box.maxZ }, 0.5D);
            boolean crosses = box.contains(now) != box.contains(next) || (!box.contains(now) && box.clip(now, next).isPresent());
            if (!inWall && !crosses) continue;
            boolean arrowLike = proj instanceof net.minecraft.world.entity.projectile.arrow.AbstractArrow;
            PrisonRules.Wall action = PrisonRules.wall(arrowLike, proj.getDeltaMovement().length());
            if (action == PrisonRules.Wall.IGNORE) continue;
            Vec3 at = crosses ? box.clip(now, next).or(() -> box.clip(next, now)).orElse(now) : now;
            if (action == PrisonRules.Wall.BOUNCE) proj.setDeltaMovement(proj.getDeltaMovement().scale(-0.3D));   // bate no vidro e volta
            else proj.discard();
            PacketDistributor.sendToPlayersNear(level, null, at.x, at.y, at.z, 64.0D,
                    new Payloads.SpatialFx(Payloads.SpatialFx.BITE, -1, at, Vec3.ZERO, 6));
        }
    }

    /** Antimagia: cubos em tensão e celas a até {@code r} se desfazem (o preso sai). Devolve quantos. */
    static int negate(ServerLevel level, Vec3 c, double r) {
        int n = 0;
        for (Iterator<Map.Entry<UUID, Pending>> it = PENDING.entrySet().iterator(); it.hasNext(); ) {
            Pending pd = it.next().getValue();
            if (pd.dim() != level.dimension() || pd.box().center().distanceToSqr(c) > r * r) continue;
            it.remove();
            Negation.puff(level, pd.box().center());
            n++;
        }
        for (Iterator<Cell> it = CELLS.iterator(); it.hasNext(); ) {
            Cell cell = it.next();
            if (cell.dim != level.dimension() || cell.box.getCenter().distanceToSqr(c) > r * r) continue;
            it.remove();
            cellFx(level, Payloads.SpatialFx.PRISON_BREAK, cell.prisoner, cell.box, 12);
            n++;
        }
        return n;
    }

    /** Prender e esmagar: o golpe de {@code owner} estilhaça a cela dele em volta de {@code e}. Falso se não havia. */
    private static boolean shatter(ServerLevel level, LivingEntity e, UUID owner) {
        boolean any = false;
        for (Iterator<Cell> it = CELLS.iterator(); it.hasNext(); ) {
            Cell c = it.next();
            if (c.prisoner != e.getId() || c.dim != level.dimension() || !c.owner.equals(owner)) continue;
            it.remove();
            cellFx(level, Payloads.SpatialFx.PRISON_CRUSH, c.prisoner, c.box, 18);
            Vec3 m = c.box.getCenter();
            level.playSound(null, m.x, m.y, m.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.8F, 0.5F);
            any = true;
        }
        return any;
    }

    /** Solta {@code e} das celas que não são de {@code by} (o Dissipar num aliado). Devolve quantas quebrou. */
    static int release(ServerLevel level, LivingEntity e, java.util.UUID by) {
        int n = 0;
        for (Iterator<Cell> it = CELLS.iterator(); it.hasNext(); ) {
            Cell c = it.next();
            if (c.prisoner != e.getId() || c.dim != level.dimension() || c.owner.equals(by)) continue;
            it.remove();
            cellFx(level, Payloads.SpatialFx.PRISON_BREAK, c.prisoner, c.box, 12);
            n++;
        }
        return n;
    }

    private static void cellFx(ServerLevel level, int kind, int prisoner, AABB box, int ticks) {
        Vec3 c = box.getCenter();
        PacketDistributor.sendToPlayersNear(level, null, c.x, c.y, c.z, 96.0D, new Payloads.SpatialFx(kind, prisoner,
                new Vec3(box.minX, box.minY, box.minZ), new Vec3(box.maxX, box.maxY, box.maxZ), ticks));
    }

    // ---------------------------------------------------------------- tick

    static void tick(MinecraftServer server) {
        if (!CELLS.isEmpty()) tickCells(server);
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
            snap(p, c);
        }
    }

    static void forget(UUID player) {
        PENDING.remove(player);
    }

    static void clear() {
        PENDING.clear();
        CELLS.clear();
    }
}
