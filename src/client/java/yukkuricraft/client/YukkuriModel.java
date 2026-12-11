package yukkuricraft.client;

import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import yukkuricraft.Yukkuricraft;
import yukkuricraft.entity.YukkuriEntity;

// Picks model, texture and animation files for the mob's current life stage.
public class YukkuriModel extends GeoModel<YukkuriEntity> {
    private record StageFiles(ResourceLocation model, ResourceLocation texture, ResourceLocation animations) {
        static StageFiles of(String name) {
            return new StageFiles(
                    id("geo/entity/" + name + ".geo.json"),
                    id("textures/entity/" + name + ".png"),
                    id("animations/entity/" + name + ".animation.json"));
        }
    }

    private static final StageFiles PAKOKURI = StageFiles.of("pakokuri"); // newborn
    private static final StageFiles PKOKURI = StageFiles.of("pkokuri");   // baby
    private static final StageFiles YUKKURI = StageFiles.of("pkuri");   // adult

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(Yukkuricraft.MOD_ID, path);
    }

    private static StageFiles filesFor(YukkuriEntity entity) {
        if (entity.isNewborn()) return PAKOKURI;
        if (entity.isBaby()) return PKOKURI;
        return YUKKURI;
    }

    @Override
    public ResourceLocation getModelResource(YukkuriEntity entity) {
        return filesFor(entity).model();
    }

    @Override
    public ResourceLocation getTextureResource(YukkuriEntity entity) {
        return filesFor(entity).texture();
    }

    @Override
    public ResourceLocation getAnimationResource(YukkuriEntity entity) {
        return filesFor(entity).animations();
    }
}
