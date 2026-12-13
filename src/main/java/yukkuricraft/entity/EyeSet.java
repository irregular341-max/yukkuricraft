package yukkuricraft.entity;

import net.minecraft.util.RandomSource;

// Every look the eyes can have. To add one: add a line here, then add three textures to
//   assets/yukkuricraft/textures/entity/eyes/<name>_yukuri.png
//   assets/yukkuricraft/textures/entity/eyes/<name>_kokuri.png
// (newborns have no eye styles, so no pakokuri texture is needed). No model edits are needed.
public enum EyeSet {
    BASIC_EYES("basic_eyes"),
    SHARP_EYES("sharp_eyes");

    private final String name;

    EyeSet(String name) {
        this.name = name;
    }

    public String getName() {
        return name;
    }

    public static EyeSet byId(int id) {
        EyeSet[] all = values();
        return id >= 0 && id < all.length ? all[id] : BASIC_EYES;
    }

    public static EyeSet byName(String name) {
        for (EyeSet set : values()) {
            if (set.name.equals(name)) return set;
        }
        return BASIC_EYES;
    }

    public static EyeSet random(RandomSource random) {
        EyeSet[] all = values();
        return all[random.nextInt(all.length)];
    }
}
