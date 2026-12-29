package pl.aura;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.LivingEntity;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public class Effects {
    private record Circle(Vec3d pos, long born) { }
    private static final List<Circle> CIRCLES = new ArrayList<>();
    private record Spark(Vec3d start, Vec3d velocity, long born, int life, float phase) { }
    private static final List<Spark> SPARKS = new ArrayList<>();
    private static final Map<LivingEntity, Long> TARGETS = new HashMap<>();
    private static final Random RANDOM = new Random();
    private static final ArrayDeque<Vec3d> TRAIL = new ArrayDeque<>();
    private static ClientWorld lastWorld;
    private static boolean wasOnGround = true;

    static void tick(MinecraftClient client) {
        ClientPlayerEntity p = client.player;
        if (client.world != lastWorld) {
            lastWorld = client.world;
            CIRCLES.clear();
            SPARKS.clear();
            TARGETS.clear();
            TRAIL.clear();
        }
        if (p == null || client.world == null) return;
        Config c = Config.INSTANCE;
        Vec3d pos = p.getPos();

        boolean ground = p.isOnGround();
        if (c.jumpCircles && ground != wasOnGround) CIRCLES.add(new Circle(pos, System.currentTimeMillis()));
        wasOnGround = ground;

        TRAIL.addFirst(pos);
        while (TRAIL.size() > 20) TRAIL.removeLast();

        for (Iterator<Map.Entry<LivingEntity, Long>> it = TARGETS.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            LivingEntity target = e.getKey();
            long now = System.currentTimeMillis();
            if (target.isDead()) {
                Sounds.kill();
                if (c.killEffect) burst(target.getPos().add(0, target.getHeight() / 2, 0), 70, 1900);
                it.remove();
            } else if (now - e.getValue() > 5000 || target.isRemoved()) {
                it.remove();
            }
        }
    }

    static void hit(LivingEntity target) {
        TARGETS.put(target, System.currentTimeMillis());
        Hud.target(target);
        if (Config.INSTANCE.hitEffect) burst(target.getPos().add(0, target.getHeight() * 0.6, 0), 10, 450);
    }

    private static void burst(Vec3d at, int count, int life) {
        long now = System.currentTimeMillis();
        for (int i = 0; i < Math.round(count * Config.INSTANCE.density); i++) {
            Vec3d v = new Vec3d(RANDOM.nextGaussian(), RANDOM.nextGaussian() + 0.6, RANDOM.nextGaussian())
                    .normalize().multiply(1 + RANDOM.nextDouble() * 2.5);
            SPARKS.add(new Spark(at, v, now, life, RANDOM.nextFloat()));
        }
        if (life > 1000) CIRCLES.add(new Circle(at.add(0, -0.8, 0), now));
    }

    /** Świecący dysk zawsze zwrócony do kamery: jasny środek i miękka poświata. */
    private static void glow(VertexConsumer vc, Matrix4f m, Quaternionf rot, Vec3d p, double r, int color) {
        Vector3f x = rot.transform(new Vector3f(1, 0, 0)), y = rot.transform(new Vector3f(0, 1, 0));
        disc(vc, m, p, x, y, r, color, color & 0xFFFFFF);
        disc(vc, m, p, x, y, r * 0.35, color, color);
    }

    private static void disc(VertexConsumer vc, Matrix4f m, Vec3d p, Vector3f x, Vector3f y, double r, int center, int edge) {
        for (int i = 0; i < 16; i++) {
            double a = i * Math.PI / 8, b = (i + 1) * Math.PI / 8;
            vertex(vc, m, p, center);
            vertex(vc, m, rim(p, x, y, a, r), edge);
            vertex(vc, m, rim(p, x, y, b, r), edge);
            vertex(vc, m, p, center);
        }
    }

    private static Vec3d rim(Vec3d p, Vector3f x, Vector3f y, double a, double r) {
        double cos = Math.cos(a) * r, sin = Math.sin(a) * r;
        return p.add(x.x * cos + y.x * sin, x.y * cos + y.y * sin, x.z * cos + y.z * sin);
    }

    static void render(WorldRenderContext ctx) {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayerEntity p = client.player;
        if (p == null || ctx.consumers() == null || ctx.matrixStack() == null) return;
        Config c = Config.INSTANCE;
        float delta = ctx.tickCounter().getTickDelta(false);
        Vec3d pos = p.getLerpedPos(delta);
        Vec3d cam = ctx.camera().getPos();
        MatrixStack ms = ctx.matrixStack();
        ms.push();
        ms.translate(-cam.x, -cam.y, -cam.z);
        Matrix4f m = ms.peek().getPositionMatrix();
        VertexConsumer vc = ctx.consumers().getBuffer(RenderLayer.getDebugQuads());

        boolean third = !client.options.getPerspective().isFirstPerson() && !p.isInvisible();
        Vec3d head = pos.add(0, p.getHeight(), 0);
        if (third && c.hat) {
            // stożek z gradientem i jasną obwódką
            ring(vc, m, head.add(0, 0.28, 0), 0, head.add(0, -0.02, 0), 0.6 * c.size, c.opacity * 0.9f, c.opacity * 0.55f);
            ring(vc, m, head.add(0, -0.02, 0), 0.6 * c.size, head.add(0, -0.025, 0), 0.63 * c.size, 1f, 1f);
        }
        if (third && c.halo) {
            Vec3d h = head.add(0, (c.hat ? 0.55 : 0.25) + Math.sin(System.currentTimeMillis() / 500.0) * 0.04, 0);
            ring(vc, m, h, 0.24 * c.size, h, 0.34 * c.size, 1f, 1f);
            ring(vc, m, h, 0.34 * c.size, h, 0.5 * c.size, c.opacity * 0.6f, 0f);
        }

        long now = System.currentTimeMillis();
        Quaternionf rot = ctx.camera().getRotation();
        double time = now / 1000.0 * c.speed;

        for (Iterator<Spark> it = SPARKS.iterator(); it.hasNext(); ) {
            Spark k = it.next();
            float t = (now - k.born) / (float) k.life;
            if (t >= 1) {
                it.remove();
                continue;
            }
            double sec = (now - k.born) / 1000.0;
            double drag = (1 - Math.exp(-2.5 * sec)) / 2.5;
            Vec3d at = k.start.add(k.velocity.multiply(drag)).add(0, -1.2 * sec * sec, 0);
            glow(vc, m, rot, at, 0.14 * c.size * (1 - t * 0.7), c.color(k.phase * 0.5f, 1 - t));
        }

        if (c.orbit) {
            for (int i = 0; i < 3; i++) {
                for (int j = 0; j < 10; j++) {
                    double a = time * 3 - j * 0.11 + i * Math.PI * 2 / 3;
                    Vec3d at = pos.add(Math.cos(a) * 0.9, 1 + Math.sin(a * 0.7) * 0.7, Math.sin(a) * 0.9);
                    glow(vc, m, rot, at, 0.13 * c.size * (1 - j / 12f), c.color(i / 3f, 1 - j / 10f));
                }
            }
        }

        if (c.wings && third) {
            double yaw = Math.toRadians(p.getBodyYaw());
            Vec3d right = new Vec3d(-Math.cos(yaw), 0, -Math.sin(yaw));
            Vec3d back = new Vec3d(Math.sin(yaw), 0, -Math.cos(yaw));
            double flap = 0.35 + Math.sin(time * 2.5) * 0.25;
            Vec3d root = pos.add(back.multiply(0.22)).add(0, p.getHeight() * 0.68, 0);
            for (int side = -1; side <= 1; side += 2) {
                for (int i = 0; i < 9; i++) {
                    float f = i / 8f;
                    Vec3d out = right.multiply(side * Math.cos(flap)).add(back.multiply(Math.sin(flap)));
                    double angle = 0.9 - f * 1.7;
                    double len = (1.35 - f * 0.6) * c.size;
                    Vec3d dir = out.multiply(Math.cos(angle)).add(0, Math.sin(angle), 0);
                    Vec3d mid = root.add(dir.multiply(len * 0.6));
                    Vec3d width = new Vec3d(0, 0.11 * c.size, 0);
                    vertex(vc, m, root, c.color(f * 0.4f, c.opacity));
                    vertex(vc, m, mid.add(width), c.color(f * 0.4f + 0.15f, c.opacity));
                    vertex(vc, m, root.add(dir.multiply(len)), c.color(f * 0.4f + 0.3f, 0.05f));
                    vertex(vc, m, mid.subtract(width), c.color(f * 0.4f + 0.15f, c.opacity * 0.6f));
                }
            }
        }

        for (Iterator<Circle> it = CIRCLES.iterator(); it.hasNext(); ) {
            Circle circle = it.next();
            float t = (now - circle.born) / 900f * c.speed;
            if (t >= 1f) {
                it.remove();
                continue;
            }
            double r = (1 - Math.pow(1 - t, 3)) * 1.6 * c.size;
            Vec3d at = circle.pos.add(0, 0.02, 0);
            ring(vc, m, at, r * 0.65, at, r, 0f, (1 - t) * c.opacity);
            ring(vc, m, at, r, at, r + 0.05, 1 - t, 1 - t);
        }

        if (c.trail && !TRAIL.isEmpty()) {
            Vec3d prev = pos;
            int i = 0;
            boolean newest = true;
            for (Vec3d next : TRAIL) {
                // pomijamy najnowszy punkt, bo wyprzedza interpolowaną pozycję gracza
                if (newest) {
                    newest = false;
                    continue;
                }
                if (prev.squaredDistanceTo(next) > 16) break; // teleport
                float a1 = c.opacity * (1 - i / 20f), a2 = c.opacity * (1 - (i + 1) / 20f);
                if (prev.squaredDistanceTo(next) > 0.0004) {
                    double h = 0.5 * c.size;
                    vertex(vc, m, prev.add(0, 0.1, 0), c.color(i / 30f, a1));
                    vertex(vc, m, next.add(0, 0.1, 0), c.color((i + 1) / 30f, a2));
                    vertex(vc, m, next.add(0, 0.1 + h, 0), c.color((i + 1) / 30f + 0.2f, a2));
                    vertex(vc, m, prev.add(0, 0.1 + h, 0), c.color(i / 30f + 0.2f, a1));
                }
                prev = next;
                i++;
            }
        }
        ms.pop();
    }

    private static void ring(VertexConsumer vc, Matrix4f m, Vec3d c1, double r1, Vec3d c2, double r2, float a1, float a2) {
        int n = 64;
        Config c = Config.INSTANCE;
        for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2 / n, b = (i + 1) * Math.PI * 2 / n;
            float fa = (float) i / n, fb = (float) (i + 1) / n;
            vertex(vc, m, c1.add(Math.cos(a) * r1, 0, Math.sin(a) * r1), c.color(fa, a1));
            vertex(vc, m, c2.add(Math.cos(a) * r2, 0, Math.sin(a) * r2), c.color(fa, a2));
            vertex(vc, m, c2.add(Math.cos(b) * r2, 0, Math.sin(b) * r2), c.color(fb, a2));
            vertex(vc, m, c1.add(Math.cos(b) * r1, 0, Math.sin(b) * r1), c.color(fb, a1));
        }
    }

    private static void vertex(VertexConsumer vc, Matrix4f m, Vec3d v, int argb) {
        vc.vertex(m, (float) v.x, (float) v.y, (float) v.z).color(argb);
    }
}
