package net.luojiayuan.ineedpython.fabric.client;

import com.mojang.blaze3d.platform.InputConstants;
import me.shedaniel.autoconfig.AutoConfig;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.luojiayuan.ineedpython.config.ConfigSupport;
import net.luojiayuan.ineedpython.config.INeedPythonConfig;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Fabric client entrypoint: Cloth Config screen via a key binding. */
public final class INeedPythonFabricClient implements ClientModInitializer {

    private static final Logger LOGGER = LoggerFactory.getLogger("ineedpython/client");
    private static KeyMapping openConfigKey;
    private static boolean autoOpened;

    @Override
    public void onInitializeClient() {
        LOGGER.info("[ineedpython] client initializing");
        ConfigSupport.load(FabricLoader.getInstance().getGameDir());
        openConfigKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.ineedpython.open_config",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_K,
                KeyMapping.Category.MISC));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openConfigKey.consumeClick()) {
                openConfigScreen(client);
            }
            // Headless/CI verification hook (same idea as jython-mod's openConfigOnStart).
            if (!autoOpened && Boolean.getBoolean("ineedpython.openConfigOnStart")
                    && client.screen instanceof net.minecraft.client.gui.screens.TitleScreen) {
                autoOpened = true;
                openConfigScreen(client);
            }
        });
    }

    private static void openConfigScreen(Minecraft client) {
        try {
            Screen parent = client.screen;
            Screen screen = AutoConfig.getConfigScreen(INeedPythonConfig.class, parent).get();
            client.setScreen(screen);
            LOGGER.info("[ineedpython] opened config screen: {}", screen == null ? "null" : screen.getClass().getName());
        } catch (Throwable t) {
            LOGGER.error("Failed to open the I need Python! config screen", t);
        }
    }
}
