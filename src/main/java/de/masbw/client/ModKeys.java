package de.masbw.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import org.lwjgl.glfw.GLFW;

/** Tasten des Addons. M ist bei SBW die taktische Karte, darum liegt die Militärkarte auf B. */
public final class ModKeys {
    private ModKeys() {}

    public static final String CATEGORY = "key.categories.masbw";
    public static final KeyMapping MAP = new KeyMapping("key.masbw.map", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B, CATEGORY);
    /** Einstellungen und Schwierigkeit (ohne Taste: im Pausenmenü oder in der Mod-Liste). */
    public static final KeyMapping SETTINGS = new KeyMapping("key.masbw.settings", KeyConflictContext.IN_GAME,
            InputConstants.UNKNOWN, CATEGORY);
}
