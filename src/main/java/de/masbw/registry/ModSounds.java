package de.masbw.registry;

import de.masbw.MaSbw;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;

/** Geräusche der Basis (aus Modern Arms). */
public final class ModSounds {
    private ModSounds() {}

    public static final DeferredRegister<SoundEvent> REGISTER = DeferredRegister.create(Registries.SOUND_EVENT, MaSbw.MODID);

    private static DeferredHolder<SoundEvent, SoundEvent> reg(String name) {
        return REGISTER.register(name, () -> SoundEvent.createVariableRangeEvent(MaSbw.id(name)));
    }

    public static final DeferredHolder<SoundEvent, SoundEvent> DISTANT_RIFLE = reg("distant_rifle");
    public static final DeferredHolder<SoundEvent, SoundEvent> RADIO_SHORT = reg("radio_short");
    public static final DeferredHolder<SoundEvent, SoundEvent> RADIO_ALERT = reg("radio_alert");
    public static final DeferredHolder<SoundEvent, SoundEvent> SIREN = reg("siren");
    /** Der Gong vor einer Durchsage über die Lautsprecher. */
    public static final DeferredHolder<SoundEvent, SoundEvent> PA_CHIME = reg("pa_chime");
    /** Musik der Basis, Stück für Stück (gestreamt). */
    public static final List<DeferredHolder<SoundEvent, SoundEvent>> BASE_MUSIC = List.of(reg("base_music_1"), reg("base_music_2"), reg("base_music_3"));
    public static final DeferredHolder<SoundEvent, SoundEvent> MORTAR_FIRE = reg("mortar_fire");
}
