package pl.aura;

import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.util.math.MathHelper;
import java.nio.file.Files;
import java.nio.file.Path;

public class Config {
    public boolean hat = true, halo = false, jumpCircles = true, trail = true, orbit = false, wings = false;
    public boolean killEffect = true, hitEffect = true;
    public boolean watermark = true, info = true, keys = true, crosshair = false;
    public int theme = 0, sound = 0, targetStyle = 0;
    public float volume = 0.8f;
    public boolean target = true, spotify = false, pings = true;
    public java.util.List<String> friends = new java.util.ArrayList<>();
    public java.util.Map<String, float[]> positions = new java.util.HashMap<>();
    public float speed = 1f, size = 1f, opacity = 0.6f, density = 1f, crossSize = 5f;

    public static final String[] THEMES = {"Mango", "Aurora", "Zachód", "Ocean", "Sakura", "Toksyk", "Tęcza"};
    private static final int[][] COLORS = {
        {0xFFD23F, 0xFF6A2B}, {0x7CF7C9, 0x8B6CFF}, {0xFFB347, 0xFF3D7F}, {0x43E8FF, 0x2B59FF},
        {0xFFD1E8, 0xFF6FB5}, {0xD4FF3D, 0x00D97E}, {0, 0}
    };

    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("auravisuals.json");
    public static Config INSTANCE = load();

    private static Config load() {
        try {
            Config c = new GsonBuilder().create().fromJson(Files.readString(FILE), Config.class);
            if (c != null) {
                c.theme = Math.floorMod(c.theme, THEMES.length);
                return c;
            }
        } catch (Exception ignored) { }
        return new Config();
    }

    public static void save() {
        try {
            Files.writeString(FILE, new GsonBuilder().setPrettyPrinting().create().toJson(INSTANCE));
        } catch (Exception e) {
            System.err.println("[AuraVisuals] Nie zapisano configu: " + e);
        }
    }

    /** Kolor ARGB z płynnego gradientu motywu; offset przesuwa fazę (0..1). */
    public int color(float offset, float alpha) {
        double t = (System.currentTimeMillis() % 1_000_000L) / 4000.0 * speed + offset;
        int rgb;
        if (theme == THEMES.length - 1) {
            rgb = MathHelper.hsvToRgb((float) (t - Math.floor(t)), 0.65f, 1f);
        } else {
            float m = (float) (0.5 + 0.5 * Math.sin(t * Math.PI * 2));
            int a = COLORS[theme][0], b = COLORS[theme][1];
            rgb = 0;
            for (int s = 0; s <= 16; s += 8) {
                rgb |= (int) MathHelper.lerp(m, (float) (a >> s & 255), (float) (b >> s & 255)) << s;
            }
        }
        return (int) (MathHelper.clamp(alpha, 0f, 1f) * 255) << 24 | rgb;
    }
}
