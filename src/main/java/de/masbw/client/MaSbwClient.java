package de.masbw.client;

import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.fml.ModLoadingContext;

/** Nur auf dem Client: das Einstellungsmenü hinter dem Knopf "Konfiguration" in der Mod-Liste. */
public final class MaSbwClient {
    private MaSbwClient() {}

    public static void init() {
        ModLoadingContext.get().registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new ConfigScreenHandler.ConfigScreenFactory((mc, parent) -> SettingsScreen.open(parent)));
    }
}
