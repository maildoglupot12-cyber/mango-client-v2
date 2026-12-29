package pl.aura;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;

/** Gładkie kształty i własna czcionka w mangowych kolorach. */
final class Ui {
    static final int YELLOW = 0xFFFFD23F, ORANGE = 0xFFFF8A1F, RED = 0xFFFF4E45, LEAF = 0xFF63C74D;
    static final int BG = 0xF21C120C, CARD = 0xFF2B1C12, TEXT = 0xFFFFF4E0, MUTED = 0xFFC2A68C;
    private static final Style FONT = Style.EMPTY.withFont(Identifier.of("auravisuals", "ui"));

    static int mix(int a, int b, float t) {
        t = MathHelper.clamp(t, 0f, 1f);
        int out = 0;
        for (int s = 0; s <= 24; s += 8) {
            out |= (int) MathHelper.lerp(t, (float) (a >>> s & 255), (float) (b >>> s & 255)) << s;
        }
        return out;
    }

    static int alpha(int color, float a) {
        return (int) ((color >>> 24) * MathHelper.clamp(a, 0f, 1f)) << 24 | color & 0xFFFFFF;
    }

    static void rect(DrawContext ctx, float x, float y, float w, float h, float r, int color) {
        gradient(ctx, x, y, w, h, r, color, color);
    }

    /** Zaokrąglony prostokąt z poziomym gradientem, rysowany w prawdziwych pikselach ekranu. */
    static void gradient(DrawContext ctx, float x, float y, float w, float h, float r, int left, int right) {
        float s = (float) MinecraftClient.getInstance().getWindow().getScaleFactor();
        int px = Math.round(x * s), py = Math.round(y * s), pw = Math.round(w * s), ph = Math.round(h * s);
        float pr = Math.min(r * s, Math.min(pw, ph) / 2f);
        ctx.getMatrices().push();
        ctx.getMatrices().scale(1 / s, 1 / s, 1);
        int slices = left == right ? 1 : Math.min(48, Math.max(1, pw));
        for (int i = 0; i < slices; i++) {
            int x0 = px + pw * i / slices, x1 = px + pw * (i + 1) / slices;
            int color = mix(left, right, slices == 1 ? 0 : i / (slices - 1f));
            int row = 0;
            while (row < ph) {
                float dy = Math.max(pr - row - 0.5f, row + 0.5f - (ph - pr));
                if (dy <= 0) {
                    int end = Math.max(row + 1, (int) (ph - pr));
                    ctx.fill(x0, py + row, x1, py + end, color);
                    row = end;
                    continue;
                }
                float inset = pr - (float) Math.sqrt(Math.max(0, pr * pr - dy * dy));
                int full = (int) Math.ceil(inset);
                int a = Math.max(x0, px + full), b = Math.min(x1, px + pw - full);
                if (a < b) ctx.fill(a, py + row, b, py + row + 1, color);
                int edge = alpha(color, full - inset);
                if (full > 0) {
                    int l = px + full - 1, rr = px + pw - full;
                    if (l >= x0 && l < x1) ctx.fill(l, py + row, l + 1, py + row + 1, edge);
                    if (rr >= x0 && rr < x1) ctx.fill(rr, py + row, rr + 1, py + row + 1, edge);
                }
                row++;
            }
        }
        ctx.getMatrices().pop();
    }

    private static Text styled(String s) {
        return Text.literal(s).setStyle(FONT);
    }

    static int width(String s) {
        return MinecraftClient.getInstance().textRenderer.getWidth(styled(s));
    }

    static void text(DrawContext ctx, String s, int x, int y, int color) {
        ctx.drawText(MinecraftClient.getInstance().textRenderer, styled(s), x, y, color, false);
    }

    private static final Identifier MANGO = Identifier.of("auravisuals", "textures/mango.png");

    static void mango(DrawContext ctx, float x, float y, float size) {
        mango(ctx, x, y, size, 0, 1f);
    }

    static void mango(DrawContext ctx, float x, float y, float size, float degrees, float alpha) {
        ctx.getMatrices().push();
        ctx.getMatrices().translate(x + size / 2, y + size / 2, 0);
        ctx.getMatrices().multiply(RotationAxis.POSITIVE_Z.rotationDegrees(degrees));
        ctx.getMatrices().scale(size / 128f, size / 128f, 1);
        ctx.drawTexture(RenderLayer::getGuiTextured, MANGO, -64, -64, 0f, 0f, 128, 128, 128, 128,
                alpha(0xFFFFFFFF, alpha));
        ctx.getMatrices().pop();
    }
}
