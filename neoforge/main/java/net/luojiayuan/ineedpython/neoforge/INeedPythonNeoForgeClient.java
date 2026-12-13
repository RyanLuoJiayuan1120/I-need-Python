package net.luojiayuan.ineedpython.neoforge;

import java.lang.reflect.Method;
import java.util.function.Supplier;
import net.luojiayuan.ineedpython.INeedPythonRuntime;
import net.luojiayuan.ineedpython.config.ConfigSupport;
import net.luojiayuan.ineedpython.config.INeedPythonConfig;
import net.minecraft.client.gui.screens.Screen;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLLoader;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

/** NeoForge client-only hook: registers the Cloth Config screen (loaded reflectively on clients). */
public final class INeedPythonNeoForgeClient {

    private INeedPythonNeoForgeClient() {
    }

    public static void register() {
        ConfigSupport.load(FMLLoader.getCurrent().getGameDir());
        ModList.get().getModContainerById(INeedPythonRuntime.MOD_ID).ifPresent(container ->
                container.registerExtensionPoint(IConfigScreenFactory.class,
                        (modContainer, parent) -> createConfigScreen(parent)));
    }

    private static Screen createConfigScreen(Screen parent) {
        try {
            Class<?> autoConfig = Class.forName("me.shedaniel.autoconfig.AutoConfig");
            Method method = autoConfig.getMethod("getConfigScreen", Class.class, Screen.class);
            Object supplier = method.invoke(null, INeedPythonConfig.class, parent);
            if (supplier instanceof Supplier<?> factory) {
                Object screen = factory.get();
                if (screen instanceof Screen value) {
                    return value;
                }
            }
        } catch (Throwable ignored) {
            // fall back to the parent screen
        }
        return parent;
    }
}
