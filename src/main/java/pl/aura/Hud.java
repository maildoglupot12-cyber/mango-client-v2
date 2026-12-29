package pl.aura;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.entity.LivingEntity;

public class Hud {
    static final String[] IDS = {"logo", "info", "keys", "target", "spotify"};
    static final String[] TARGET_STYLES = {"Mango", "Minimal", "Duży", "Neon"};
    private static final float[][] DEFAULTS = {{0.01f, 0.02f}, {0.01f, 0.1f}, {0.01f, 0.78f}, {0.56f, 0.56f}, {0.72f, 0.02f}};
    private static LivingEntity target;
    private static long targetTime;
    private static float shownHp = 1;

    static void target(LivingEntity entity) {
        target = entity;
        targetTime = System.currentTimeMillis();
    }

    static int[] size(String id) {
        return switch (id) {
            case "logo" -> new int[]{Ui.width("Mango Visuals") + 30, 18};
            case "info" -> new int[]{Ui.width(info()) + 14, 18};
            case "keys" -> new int[]{70, 70};
            case "target" -> switch (Config.INSTANCE.targetStyle) {
                case 1 -> new int[]{110, 28};
                case 2 -> new int[]{170, 56};
                default -> new int[]{140, 40};
            };
            default -> new int[]{160, 46};
        };
    }

    static int[] position(String id, int screenW, int screenH) {
        int i = java.util.Arrays.asList(IDS).indexOf(id);
        float[] p = Config.INSTANCE.positions.getOrDefault(id, DEFAULTS[i]);
        int[] s = size(id);
        return new int[]{Math.max(0, Math.min((int) (p[0] * screenW), screenW - s[0])),
                Math.max(0, Math.min((int) (p[1] * screenH), screenH - s[1]))};
    }

    static void render(DrawContext ctx, RenderTickCounter counter) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.options.hudHidden || mc.currentScreen instanceof HudEditorScreen) return;
        Config c = Config.INSTANCE;
        Pings.draw(ctx, mc);
        elements(ctx, false);
        if (c.crosshair && mc.options.getPerspective().isFirstPerson() && mc.currentScreen == null) {
            float x = ctx.getScaledWindowWidth() / 2f, y = ctx.getScaledWindowHeight() / 2f, s = c.crossSize;
            Ui.rect(ctx, x - s - 2, y - 0.75f, s, 1.5f, 0.75f, Ui.ORANGE);
            Ui.rect(ctx, x + 2, y - 0.75f, s, 1.5f, 0.75f, Ui.ORANGE);
            Ui.rect(ctx, x - 0.75f, y - s - 2, 1.5f, s, 0.75f, Ui.ORANGE);
            Ui.rect(ctx, x - 0.75f, y + 2, 1.5f, s, 0.75f, Ui.ORANGE);
            Ui.rect(ctx, x - 1, y - 1, 2, 2, 1, Ui.YELLOW);
        }
    }

    static void elements(DrawContext ctx, boolean editing) {
        Config c = Config.INSTANCE;
        boolean[] on = {c.watermark, c.info, c.keys, c.target, c.spotify};
        for (int i = 0; i < IDS.length; i++) {
            if (!on[i] && !editing) continue;
            int[] p = position(IDS[i], ctx.getScaledWindowWidth(), ctx.getScaledWindowHeight());
            ctx.getMatrices().push();
            ctx.getMatrices().translate(p[0], p[1], 0);
            draw(ctx, IDS[i], editing);
            ctx.getMatrices().pop();
        }
    }

    private static String info() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return "";
        return String.format("%d FPS  •  %.0f  %.0f  %.0f", mc.getCurrentFps(),
                mc.player.getX(), mc.player.getY(), mc.player.getZ());
    }

    private static void draw(DrawContext ctx, String id, boolean editing) {
        MinecraftClient mc = MinecraftClient.getInstance();
        int[] s = size(id);
        switch (id) {
            case "logo" -> {
                panel(ctx, s[0], s[1]);
                Ui.mango(ctx, 5, 4, 11);
                Ui.text(ctx, "Mango Visuals", 22, 5, Ui.YELLOW);
            }
            case "info" -> {
                panel(ctx, s[0], s[1]);
                Ui.text(ctx, info(), 7, 5, Ui.TEXT);
            }
            case "keys" -> {
                key(ctx, mc.options.forwardKey, "W", 24, 0, 22);
                key(ctx, mc.options.leftKey, "A", 0, 24, 22);
                key(ctx, mc.options.backKey, "S", 24, 24, 22);
                key(ctx, mc.options.rightKey, "D", 48, 24, 22);
                key(ctx, mc.options.jumpKey, "—", 0, 48, 70);
            }
            case "target" -> drawTarget(ctx, mc, s, editing);
            default -> drawSpotify(ctx, s, editing);
        }
    }

    private static void drawTarget(DrawContext ctx, MinecraftClient mc, int[] s, boolean editing) {
        if (mc.targetedEntity instanceof LivingEntity looked) target(looked);
        LivingEntity t = editing ? mc.player : target;
        if (t == null || !editing && (System.currentTimeMillis() - targetTime > 4000 || t.isRemoved())) return;
        int style = Config.INSTANCE.targetStyle;
        float max = Math.max(1, t.getMaxHealth());
        float hp = Math.max(0, Math.min(1, t.getHealth() / max));
        shownHp += (hp - shownHp) * 0.12f;

        if (style == 3) {
            Ui.gradient(ctx, -1, -1, s[0] + 2, s[1] + 2, 9, 0xFF43E8FF, 0xFFFF4FD8);
            Ui.rect(ctx, 0, 0, s[0], s[1], 8, 0xF20B0B14);
        } else if (style != 1) {
            Ui.rect(ctx, 0, 0, s[0], s[1], 9, 0xE61C120C);
        }
        int head = style == 2 ? 44 : style == 1 ? 24 : 30;
        int pad = (s[1] - head) / 2;
        if (t instanceof AbstractClientPlayerEntity player) {
            PlayerSkinDrawer.draw(ctx, player.getSkinTextures(), pad, pad, head);
        } else {
            Ui.mango(ctx, pad, pad, head);
        }
        int x = pad + head + 6, bar = s[0] - x - 6;
        Ui.text(ctx, t.getName().getString(), x, style == 2 ? 9 : style == 1 ? 3 : 7, Ui.TEXT);
        if (style == 2) Ui.text(ctx, String.format("%.1f / %.0f HP", t.getHealth(), max), x, 23, Ui.MUTED);
        int by = s[1] - (style == 2 ? 15 : style == 1 ? 9 : 14);
        Ui.rect(ctx, x, by, bar, 6, 3, 0xFF4A382C);
        Ui.gradient(ctx, x, by, bar * shownHp, 6, 3, style == 3 ? 0xFF43E8FF : Ui.RED, style == 3 ? 0xFFFF4FD8 : Ui.YELLOW);
    }

    private static void drawSpotify(DrawContext ctx, int[] s, boolean editing) {
        String title = Spotify.title.isEmpty() ? "Spotify: nic nie gra" : Spotify.title;
        panel(ctx, s[0], s[1]);
        Ui.mango(ctx, 6, 6, 18);
        Ui.text(ctx, cut(title, 125), 29, 6, Ui.TEXT);
        Ui.text(ctx, cut(Spotify.artist, 125), 29, 17, Ui.MUTED);
        double now = Spotify.now(), len = Spotify.duration;
        Ui.rect(ctx, 6, 29, 148, 3, 1.5f, 0xFF4A382C);
        if (len > 0) Ui.gradient(ctx, 6, 29, (float) (148 * now / len), 3, 1.5f, Ui.YELLOW, Ui.ORANGE);
        Ui.text(ctx, time(now), 6, 34, Ui.MUTED);
        Ui.text(ctx, time(len), 154 - Ui.width(time(len)), 34, Ui.MUTED);
    }

    private static String cut(String s, int width) {
        if (Ui.width(s) <= width) return s;
        while (!s.isEmpty() && Ui.width(s + "…") > width) s = s.substring(0, s.length() - 1);
        return s + "…";
    }

    private static String time(double sec) {
        return String.format("%d:%02d", (int) sec / 60, (int) sec % 60);
    }

    private static void key(DrawContext ctx, KeyBinding k, String label, int x, int y, int w) {
        if (k.isPressed()) Ui.gradient(ctx, x, y, w, 22, 6, Ui.YELLOW, Ui.ORANGE);
        else Ui.rect(ctx, x, y, w, 22, 7, 0xCC1C120C);
        Ui.text(ctx, label, x + (w - Ui.width(label)) / 2, y + 7, k.isPressed() ? Ui.BG : Ui.TEXT);
    }

    private static void panel(DrawContext ctx, int w, int h) {
        Ui.rect(ctx, 0, 0, w, h, 7, 0xCC1C120C);
    }
}
