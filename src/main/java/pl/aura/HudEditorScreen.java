package pl.aura;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

public class HudEditorScreen extends Screen {
    private String dragging;
    private double offX, offY;

    public HudEditorScreen() {
        super(Text.literal("Edytuj GUI"));
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        ctx.fill(0, 0, width, height, 0x80000000);
        for (String id : Hud.IDS) {
            int[] p = Hud.position(id, width, height), s = Hud.size(id);
            Ui.rect(ctx, p[0] - 3, p[1] - 3, s[0] + 6, s[1] + 6, 9, id.equals(dragging) ? 0x90FFD23F : 0x50FF8A1F);
        }
        Hud.elements(ctx, true);
        String help = "Przeciągnij elementy  •  PPM: reset  •  ESC: zapisz";
        Ui.text(ctx, help, (width - Ui.width(help)) / 2, height / 2 - 30, Ui.YELLOW);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        for (String id : Hud.IDS) {
            int[] p = Hud.position(id, width, height), s = Hud.size(id);
            if (mx >= p[0] && mx < p[0] + s[0] && my >= p[1] && my < p[1] + s[1]) {
                if (button == 1) {
                    Config.INSTANCE.positions.remove(id);
                } else {
                    dragging = id;
                    offX = mx - p[0];
                    offY = my - p[1];
                }
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (dragging == null) return false;
        Config.INSTANCE.positions.put(dragging, new float[]{(float) ((mx - offX) / width), (float) ((my - offY) / height)});
        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        dragging = null;
        return true;
    }

    @Override
    public void removed() {
        Config.save();
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
