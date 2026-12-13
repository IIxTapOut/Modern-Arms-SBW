package de.masbw.net;

import net.minecraft.resources.ResourceLocation;

/**
 * Eine Netzwerknachricht des Addons. (Auf Forge 1.20.1 nachgebaut nach dem Vorbild der Nachrichten von NeoForge 1.21,
 * damit die Nachrichten selbst gleich geschrieben bleiben; {@link Net} trägt sie über einen Forge-Kanal.)
 */
public interface CustomPacketPayload {
    Type<? extends CustomPacketPayload> type();

    record Type<T extends CustomPacketPayload>(ResourceLocation id) {}
}
