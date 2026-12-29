package pl.aura;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.ActionResult;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public class AuraClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        KeyBinding open = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.auravisuals.menu", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_O, "category.auravisuals"));

        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (world.isClient && entity instanceof LivingEntity living) Effects.hit(living);
            return ActionResult.PASS;
        });
        KeyBinding prev = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.auravisuals.prev", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_LEFT_BRACKET, "category.auravisuals"));
        KeyBinding next = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.auravisuals.next", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_BRACKET, "category.auravisuals"));
        Pings.init();
        Spotify.init();
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (open.wasPressed()) {
                if (client.currentScreen == null) client.setScreen(new MenuScreen());
            }
            while (prev.wasPressed()) Spotify.control("prev");
            while (next.wasPressed()) Spotify.control("next");
            Pings.tick(client);
            Spotify.tick();
            if (!client.isPaused()) Effects.tick(client);
        });
        WorldRenderEvents.AFTER_ENTITIES.register(Effects::render);
        WorldRenderEvents.LAST.register(Pings::capture);
        HudRenderCallback.EVENT.register(Hud::render);
    }
}
