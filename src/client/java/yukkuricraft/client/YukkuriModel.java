package yukkuricraft.client;

import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import yukkuricraft.Yukkuricraft;
import yukkuricraft.entity.YukkuriEntity;

// Picks model, texture and animation files for the mob's current life stage.
public class YukkuriModel extends GeoModel<YukkuriEntity> {
    private record StageFiles(ResourceLocation model, ResourceLocation texture, ResourceLocation animations) {
        // modelName/textureName/animationFile are file names in geo/entity, textures/entity, animations/entity
        static StageFiles of(String modelName, String textureName, String animationFile) {
            return new StageFiles(
                    id("geo/entity/" + modelName + ".geo.json"),
                    id("textures/entity/" + textureName + ".png"),
                    id("animations/entity/" + animationFile));
        }
    }

    // One line per life stage: model, texture, animation file. Change a name here if you rename a file.
    private static final StageFiles PAKOKURI = StageFiles.of("akokuri_base", "akokuri_base", "akokuri.animation.json"); // newborn
    private static final StageFiles PKOKURI = StageFiles.of("kokuri_base", "kokuri_base", "kokuri.animation.json");     // baby
    private static final StageFiles YUKKURI = StageFiles.of("yukuri_base", "yukuri_base", "yukuri.animation.json");     // adult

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
