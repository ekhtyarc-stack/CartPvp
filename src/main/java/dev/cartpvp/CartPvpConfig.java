package dev.cartpvp;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;

/** Settings in .minecraft/config/cartpvp.json (re-read every time you press the key). */
public final class CartPvpConfig {

    /** How many ticks to pull the bow back (20 = full power). Ignored if a loaded crossbow is used. */
    public int bowChargeTicks = 20;

    /** Extra ticks to wait between steps. 0 = as fast as possible. */
    public int actionDelayTicks = 0;

    /** Set to false to stop after lighting the cart (no shooting). */
    public boolean shoot = true;

    public static CartPvpConfig load() {
        Path file = FabricLoader.getInstance().getConfigDir().resolve("cartpvp.json");
        Gson gson = new GsonBuilder().setPrettyPrinting().create();
        try {
            if (Files.exists(file)) {
                try (Reader reader = Files.newBufferedReader(file)) {
                    CartPvpConfig loaded = gson.fromJson(reader, CartPvpConfig.class);
                    if (loaded != null) return loaded;
                }
            }
            CartPvpConfig fresh = new CartPvpConfig();
            Files.writeString(file, gson.toJson(fresh));
            return fresh;
        } catch (Exception e) {
            return new CartPvpConfig();
        }
    }
}
