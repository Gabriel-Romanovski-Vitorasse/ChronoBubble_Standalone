package com.gabriel.chronobubble.client;

import com.gabriel.chronobubble.ChronoBubble;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.level.block.Block;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * Camada a mais no desenho do golem de ferro: o Golem de Matéria pequeno é desenhado de novo por cima com a textura do
 * bloco de que foi feito (pedra, terra, obsidiana...), do mesmo jeito que o jogo desenha as rachaduras do golem. Assim
 * funciona com qualquer desenho de golem (o do jogo ou o de outro mod), sem trocar o desenho inteiro. A textura é montada uma vez por bloco: o desenho do golem de ferro dá a luz e a sombra,
 * e a cor vem do bloco repetido por cima; os olhos e as trepadeiras do golem continuam como eram.
 */
public class MatterGolemLayer extends RenderLayer<LivingEntityRenderState, EntityModel<LivingEntityRenderState>> {
    static final ContextKey<String> BLOCK = new ContextKey<>(ChronoBubble.id("matter_block"));
    private static final Identifier GOLEM = Identifier.withDefaultNamespace("textures/entity/iron_golem/iron_golem.png");
    /** Bloco -> textura pronta (ou null se não deu para montar: fica o golem de ferro normal). */
    private static final Map<String, Identifier> CACHE = new HashMap<>();
    /** Marca de "n\u00e3o deu para montar" no cache (para n\u00e3o tentar de novo a cada quadro). */
    private static final Identifier NONE = ChronoBubble.id("matter_golem/none");
    /** Golem (id da entidade) -> bloco, como o servidor avisou. */
    private static final Map<Integer, String> BLOCKS = new HashMap<>();

    static void remember(int entityId, String block) {
        if (!block.equals(BLOCKS.put(entityId, block))) ChronoBubble.LOGGER.debug("[golem] cliente recebeu: golem {} feito de {}", entityId, block);
    }

    static void forget(int entityId) {
        BLOCKS.remove(entityId);
    }

    static void forgetAll() {
        BLOCKS.clear();
    }

    public MatterGolemLayer(RenderLayerParent<LivingEntityRenderState, EntityModel<LivingEntityRenderState>> parent) {
        super(parent);
    }

    /** De que bloco \u00e9 este golem (ou null se \u00e9 um golem de ferro comum). */
    static String blockOf(IronGolem golem) {
        String block = BLOCKS.getOrDefault(golem.getId(), golem.getData(ChronoBubble.MATTER_BLOCK));
        return block.isEmpty() ? null : block;
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector out, int light, LivingEntityRenderState state, float yRot, float xRot) {
        String block = state.getRenderData(BLOCK);
        if (block == null || state.isInvisible) return;
        Identifier tex = CACHE.computeIfAbsent(block, b -> {
            Identifier made = build(b);
            ChronoBubble.LOGGER.debug("[golem] textura de {}: {}", b, made == null ? "falhou (fica a de ferro)" : made);
            return made == null ? NONE : made;
        });
        if (tex == NONE) return;
        renderColoredCutoutModel(getParentModel(), tex, poseStack, out, light, state, -1, 1);
    }

    static void clearCache() {
        CACHE.clear();
    }

    /** Monta a textura do golem com a cor do bloco. */
    private static Identifier build(String blockId) {
        Minecraft mc = Minecraft.getInstance();
        Identifier id = Identifier.tryParse(blockId);
        if (id == null) return null;
        Block block = BuiltInRegistries.BLOCK.getValue(id);
        try {
            // a textura do bloco: a mesma que as partículas dele usam (ex.: minecraft:block/stone)
            Identifier sprite = mc.getModelManager().getBlockStateModelSet().getParticleMaterial(block.defaultBlockState()).sprite().contents().name();
            Identifier blockPng = Identifier.fromNamespaceAndPath(sprite.getNamespace(), "textures/" + sprite.getPath() + ".png");
            ChronoBubble.LOGGER.debug("[golem] {} usa a textura {}", blockId, blockPng);
            try (NativeImage golem = read(mc, GOLEM); NativeImage tile = readOrFlat(mc, blockPng, block)) {
                if (golem == null) {
                    ChronoBubble.LOGGER.warn("[golem] textura do golem de ferro n\u00e3o encontrada: {}", GOLEM);
                    return null;
                }
                int w = golem.getWidth(), h = golem.getHeight();
                int tw = tile.getWidth(), th = Math.min(tile.getHeight(), tw);   // blocos animados: só o 1º quadro
                // brilho médio do golem, para saber o que é luz e o que é sombra
                double sum = 0;
                int n = 0;
                for (int y = 0; y < h; y++) {
                    for (int x = 0; x < w; x++) {
                        int c = golem.getPixel(x, y);
                        if (ARGB.alpha(c) > 0) {
                            sum += lum(c);
                            n++;
                        }
                    }
                }
                double avg = n == 0 ? 0.5D : sum / n;
                NativeImage out = new NativeImage(w, h, true);
                for (int y = 0; y < h; y++) {
                    for (int x = 0; x < w; x++) {
                        int c = golem.getPixel(x, y);
                        int a = ARGB.alpha(c);
                        if (a == 0) continue;
                        int r = ARGB.red(c), g = ARGB.green(c), b = ARGB.blue(c);
                        boolean vine = g > r + 25 && g > b + 10;                    // trepadeiras: ficam verdes
                        boolean eye = r > g + 60 && r > b + 60;                     // olhos vermelhos
                        double l = lum(c);
                        if (vine || eye || l < 0.12D) {
                            out.setPixel(x, y, c);
                            continue;
                        }
                        int t = tile.getPixel(x % tw, y % th);
                        double k = Math.max(0.45D, Math.min(1.5D, l / avg));         // luz e sombra do golem
                        out.setPixel(x, y, ARGB.color(a, clamp(ARGB.red(t) * k), clamp(ARGB.green(t) * k), clamp(ARGB.blue(t) * k)));
                    }
                }
                Identifier key = ChronoBubble.id("matter_golem/" + id.getNamespace() + "/" + id.getPath());
                mc.getTextureManager().register(key, new DynamicTexture(() -> "chrono_bubble matter golem " + blockId, out));
                return key;
            }
        } catch (Exception e) {
            ChronoBubble.LOGGER.warn("Não deu para montar a textura do golem de {}: {}", blockId, e.toString());
            return null;
        }
    }

    /** A textura do bloco; se n\u00e3o achar, um quadrado da cor do bloco no mapa (sempre d\u00e1 para pintar). */
    private static NativeImage readOrFlat(Minecraft mc, Identifier png, Block block) throws java.io.IOException {
        NativeImage img = read(mc, png);
        if (img != null) return img;
        ChronoBubble.LOGGER.warn("[golem] textura do bloco n\u00e3o encontrada ({}), usando a cor do mapa", png);
        int rgb = block.defaultMapColor().col;
        NativeImage flat = new NativeImage(16, 16, true);
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                int v = ((x * 7 + y * 13) % 5) - 2;                              // um granulado leve
                flat.setPixel(x, y, ARGB.color(255, clamp(((rgb >> 16) & 255) + v * 6), clamp(((rgb >> 8) & 255) + v * 6), clamp((rgb & 255) + v * 6)));
            }
        }
        return flat;
    }

    private static NativeImage read(Minecraft mc, Identifier png) throws java.io.IOException {
        var res = mc.getResourceManager().getResource(png);
        if (res.isEmpty()) return null;
        try (InputStream in = res.get().open()) {
            return NativeImage.read(in);
        }
    }

    private static double lum(int c) {
        return (0.299D * ARGB.red(c) + 0.587D * ARGB.green(c) + 0.114D * ARGB.blue(c)) / 255.0D;
    }

    private static int clamp(double v) {
        return (int) Math.max(0, Math.min(255, Math.round(v)));
    }
}
