package yukkuricraft.registry;

import yukkuricraft.Yukkuricraft;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import yukkuricraft.entity.YukkuriEntity;

public class ModEntities {
    public static final EntityType<YukkuriEntity> YUKKURI = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(Yukkuricraft.MOD_ID, "yukkuri"),
            EntityType.Builder.of(YukkuriEntity::new, MobCategory.CREATURE)
                    .sized(0.5f, 0.5f) // width, height in blocks: match your model
                    .build("yukkuri"));

    public static void register() {
        FabricDefaultAttributeRegistry.register(YUKKURI, YukkuriEntity.createAttributes());
    }
}
