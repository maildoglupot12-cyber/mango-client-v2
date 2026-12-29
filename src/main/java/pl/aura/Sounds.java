package pl.aura;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

final class Sounds {
    static final String[] NAMES = {"Wyłączony", "Dzwonek", "Pop", "Moneta", "Arcade", "Bum"};
    private static final String[] IDS = {null, "ding", "pop", "coin", "arcade", "boom"};

    static void kill() {
        int i = Math.floorMod(Config.INSTANCE.sound, IDS.length);
        if (i > 0) play(IDS[i]);
    }

    static void play(String id) {
        SoundEvent event = SoundEvent.of(Identifier.of("auravisuals", id));
        MinecraftClient.getInstance().getSoundManager()
                .play(PositionedSoundInstance.master(event, 1f, Config.INSTANCE.volume));
    }
}
