package dev.cartpvp;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

public final class CartPvpClient implements ClientModInitializer {

    private static KeyMapping triggerKey;
    private final CartPvpRunner runner = new CartPvpRunner();

    @Override
    public void onInitializeClient() {
        KeyMapping.Category category =
                KeyMapping.Category.register(Identifier.fromNamespaceAndPath("cartpvp", "main"));

        // Default key is V. Change it in Options > Controls > Key Binds > Cart PvP.
        triggerKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.cartpvp.trigger", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, category));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (triggerKey.consumeClick()) {
                runner.start(client);
            }
            runner.tick(client);
        });
    }
}
