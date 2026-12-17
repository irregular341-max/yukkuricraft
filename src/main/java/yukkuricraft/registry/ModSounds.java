package yukkuricraft.registry;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import yukkuricraft.Yukkuricraft;

// The mod's own sound events. What each one actually plays is set in assets/yukkuricraft/sounds.json.
public final class ModSounds {
    // Left-clicking a Yukkuri with the gohei: it forgets what it knew
    public static final SoundEvent GOHEI_FORGET = register("gohei.forget");

    private ModSounds() {
    }

    @SuppressWarnings("SameParameterValue") // more sounds will use it
    private static SoundEvent register(String name) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(Yukkuricraft.MOD_ID, name);
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
    }

    // Calling this makes sure the class (and so the sounds above) loads at startup
    public static void register() {
    }
}
