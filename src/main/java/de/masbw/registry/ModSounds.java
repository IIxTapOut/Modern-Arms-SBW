package de.masbw.registry;

import net.minecraftforge.registries.RegistryObject;
import de.masbw.MaSbw;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;

import java.util.List;

/** Geräusche der Basis (aus Modern Arms). */
public final class ModSounds {
    private ModSounds() {}

    public static final DeferredRegister<SoundEvent> REGISTER = DeferredRegister.create(Registries.SOUND_EVENT, MaSbw.MODID);

    private static RegistryObject<SoundEvent> reg(String name) {
        return REGISTER.register(name, () -> SoundEvent.createVariableRangeEvent(MaSbw.id(name)));
    }

    public static final RegistryObject<SoundEvent> DISTANT_RIFLE = reg("distant_rifle");
    public static final RegistryObject<SoundEvent> RADIO_SHORT = reg("radio_short");
    public static final RegistryObject<SoundEvent> RADIO_ALERT = reg("radio_alert");
    public static final RegistryObject<SoundEvent> SIREN = reg("siren");
    /** Der Gong vor einer Durchsage über die Lautsprecher. */
    public static final RegistryObject<SoundEvent> PA_CHIME = reg("pa_chime");
    /** Musik der Basis, Stück für Stück (gestreamt). */
    public static final List<RegistryObject<SoundEvent>> BASE_MUSIC = List.of(reg("base_music_1"), reg("base_music_2"), reg("base_music_3"));
    public static final RegistryObject<SoundEvent> MORTAR_FIRE = reg("mortar_fire");
    public static final RegistryObject<SoundEvent> MORTAR_WHISTLE = reg("mortar_whistle");
    public static final RegistryObject<SoundEvent> CRUISE_ENGINE = reg("cruise_engine");
    public static final RegistryObject<SoundEvent> CRUISE_IMPACT = reg("cruise_impact");
    public static final RegistryObject<SoundEvent> CRUISE_FAR = reg("cruise_far");
    public static final RegistryObject<SoundEvent> SILO_HATCH = reg("silo_hatch");
    public static final RegistryObject<SoundEvent> SILO_KLAXON = reg("silo_klaxon");
    public static final RegistryObject<SoundEvent> SILO_LAUNCH = reg("silo_launch");
    public static final RegistryObject<SoundEvent> GRENADE_EXPLOSION = reg("grenade_explosion");
}
