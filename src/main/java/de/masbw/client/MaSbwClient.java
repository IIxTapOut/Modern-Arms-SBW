package de.masbw.client;

import de.masbw.MaSbw;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

/** Nur auf dem Client: das Einstellungsmenü hinter dem Knopf "Konfiguration" in der Mod-Liste. */
@Mod(value = MaSbw.MODID, dist = Dist.CLIENT)
public final class MaSbwClient {
    public MaSbwClient(ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, (mod, parent) -> SettingsScreen.open(parent));
    }
}
