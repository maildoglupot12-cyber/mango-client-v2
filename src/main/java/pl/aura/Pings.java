package pl.aura;

import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Pingi idą do znajomych prywatną wiadomością /msg, którą mod po drugiej stronie ukrywa. */
final class Pings {
    record Ping(Vec3d pos, String dim, long time) { }
    static final Map<String, Ping> ACTIVE = new HashMap<>();
    private static final Pattern CODE = Pattern.compile("\\[mp\\] (-?\\d+) (-?\\d+) (-?\\d+) ([a-z0-9_.\\-]+:[a-z0-9_/.\\-]+)");
    private static boolean wasDown;
    private static long lastSent;
    private static Vec3d camera = Vec3d.ZERO;
    private static final Quaternionf rotation = new Quaternionf();

    static void init() {
        ClientReceiveMessageEvents.ALLOW_CHAT.register((message, signed, sender, params, time) ->
                !receive(message.getString(), sender == null ? null : sender.getName()));
        ClientReceiveMessageEvents.ALLOW_GAME.register((message, overlay) -> !receive(message.getString(), null));
    }

    /** true = to wiadomość moda i trzeba ją ukryć. */
    private static boolean receive(String text, String sender) {
        Matcher m = CODE.matcher(text);
        if (!m.find()) return false;
        String before = text.substring(0, m.start());
        for (String friend : Config.INSTANCE.friends) {
            boolean match = sender != null ? sender.equalsIgnoreCase(friend)
                    : Pattern.compile("(?i)(?<![A-Za-z0-9_])" + Pattern.quote(friend) + "(?![A-Za-z0-9_])").matcher(before).find();
            if (match && Config.INSTANCE.pings) {
                add(friend, new Vec3d(Integer.parseInt(m.group(1)) + 0.5, Integer.parseInt(m.group(2)),
                        Integer.parseInt(m.group(3)) + 0.5), m.group(4));
            }
        }
        return true;
    }

    private static void add(String who, Vec3d pos, String dim) {
        ACTIVE.put(who, new Ping(pos, dim, System.currentTimeMillis()));
        Sounds.play("ping");
    }

    static void tick(MinecraftClient mc) {
        ACTIVE.values().removeIf(p -> System.currentTimeMillis() - p.time() > 10_000);
        if (mc.player == null) {
            ACTIVE.clear();
            return;
        }
        boolean down = GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), GLFW.GLFW_MOUSE_BUTTON_MIDDLE) == GLFW.GLFW_PRESS;
        boolean clicked = down && !wasDown;
        wasDown = down;
        if (!clicked || !Config.INSTANCE.pings || mc.currentScreen != null
                || System.currentTimeMillis() - lastSent < 2000) return;
        HitResult hit = mc.player.raycast(200, 1f, false);
        if (hit.getType() == HitResult.Type.MISS) return;
        lastSent = System.currentTimeMillis();
        BlockPos b = BlockPos.ofFloored(hit.getPos());
        String dim = mc.world.getRegistryKey().getValue().toString();
        String self = mc.player.getName().getString();
        add(self, Vec3d.ofBottomCenter(b), dim);
        // tylko znajomi, którzy są teraz na serwerze
        for (String friend : Config.INSTANCE.friends) {
            if (!friend.equalsIgnoreCase(self) && mc.getNetworkHandler().getPlayerListEntry(friend) != null) {
                mc.getNetworkHandler().sendChatCommand("msg " + friend + " [mp] "
                        + b.getX() + " " + b.getY() + " " + b.getZ() + " " + dim);
            }
        }
    }

    static void capture(WorldRenderContext ctx) {
        camera = ctx.camera().getPos();
        rotation.set(ctx.camera().getRotation());
    }

    /** Znaczniki na ekranie, widoczne także przez ściany. */
    static void draw(net.minecraft.client.gui.DrawContext ctx, MinecraftClient mc) {
        if (!Config.INSTANCE.pings) return;
        String dim = mc.world.getRegistryKey().getValue().toString();
        int w = ctx.getScaledWindowWidth(), h = ctx.getScaledWindowHeight();
        double focal = h / 2.0 / Math.tan(Math.toRadians(mc.options.getFov().getValue()) / 2);
        for (var e : ACTIVE.entrySet()) {
            Ping p = e.getValue();
            if (!p.dim().equals(dim)) continue;
            Vec3d d = p.pos().add(0, 0.5, 0).subtract(camera);
            Vector3f v = new Quaternionf(rotation).conjugate().transform(new Vector3f((float) d.x, (float) d.y, (float) d.z));
            if (v.z > -0.1f) continue;
            int x = (int) Math.max(30, Math.min(w - 30, w / 2.0 + v.x / -v.z * focal));
            int y = (int) Math.max(30, Math.min(h - 30, h / 2.0 - v.y / -v.z * focal));
            Ui.mango(ctx, x - 9, y - 9, 18);
            String label = e.getKey() + "  " + (int) d.length() + "m";
            int tw = Ui.width(label);
            Ui.rect(ctx, x - tw / 2f - 5, y + 11, tw + 10, 14, 6, 0xCC1C120C);
            Ui.text(ctx, label, x - tw / 2, y + 14, Ui.TEXT);
        }
    }
}
