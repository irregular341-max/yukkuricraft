package yukkuricraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;
import software.bernie.geckolib.util.RenderUtil;
import yukkuricraft.Yukkuricraft;
import yukkuricraft.entity.YukkuriEntity;

// Draws each Yukkuri's hair (by type) and its worn accessory (by item) as separate GeckoLib models.
//   Hair:      geo/entity/<type>_hair.geo.json  +  textures/entity/<type>_hair.png   at the "Hair" group
//   Accessory: geo/entity/<item id>.geo.json    +  textures/entity/<item id>.png     at the "Accessory" group
// Missing files are skipped, so a type with no hair model simply shows no hair.
public class YukkuriAccessoryLayer extends GeoRenderLayer<YukkuriEntity> {
    private static final String HAIR_BONE = "Hair";
    private static final String ACCESSORY_BONE = "Accessory";

    // Size of hair and accessories per stage
    private static final float PAKOKURI_SCALE = 0.25f;
    private static final float PKOKURI_SCALE = 0.5f;
    private static final float YUKKURI_SCALE = 1.0f;

    public YukkuriAccessoryLayer(GeoRenderer<YukkuriEntity> renderer) {
        super(renderer);
    }

    @Override
    public void renderForBone(PoseStack poseStack, YukkuriEntity animatable, GeoBone bone,
                              RenderType renderType, MultiBufferSource bufferSource, VertexConsumer buffer,
                              float partialTick, int packedLight, int packedOverlay) {
        String partName = null;

        if (bone.getName().equals(HAIR_BONE)) {
            partName = animatable.getYukkuriType().getName() + "_hair";
        } else if (bone.getName().equals(ACCESSORY_BONE)) {
            ItemStack worn = animatable.getItemBySlot(EquipmentSlot.HEAD);
            ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(worn.getItem());
            if (!worn.isEmpty() && itemId.getNamespace().equals(Yukkuricraft.MOD_ID)) {
                partName = itemId.getPath();
            }
        }

        if (partName != null) {
            renderPart(partName, poseStack, animatable, bone, bufferSource, packedLight, packedOverlay);
        }
    }

    private void renderPart(String name, PoseStack poseStack, YukkuriEntity animatable, GeoBone attachBone,
                            MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        BakedGeoModel model = GeckoLibCache.getBakedModels().get(id("geo/entity/" + name + ".geo.json"));
        if (model == null) {
            return;
        }

        float scale = animatable.isNewborn() ? PAKOKURI_SCALE
                : animatable.isBaby() ? PKOKURI_SCALE
                : YUKKURI_SCALE;

        VertexConsumer partBuffer = bufferSource.getBuffer(
                RenderType.entityCutoutNoCull(id("textures/entity/" + name + ".png")));

        poseStack.pushPose();
        RenderUtil.translateToPivotPoint(poseStack, attachBone);
        poseStack.scale(scale, scale, scale);
        for (GeoBone partBone : model.topLevelBones()) {
            renderBone(poseStack, partBone, partBuffer, packedLight, packedOverlay);
        }
        poseStack.popPose();
    }

    private void renderBone(PoseStack poseStack, GeoBone bone, VertexConsumer buffer,
                            int packedLight, int packedOverlay) {
        poseStack.pushPose();
        RenderUtil.prepMatrixForBone(poseStack, bone);
        getRenderer().renderCubesOfBone(poseStack, bone, buffer, packedLight, packedOverlay, 0xFFFFFFFF);
        for (GeoBone child : bone.getChildBones()) {
            renderBone(poseStack, child, buffer, packedLight, packedOverlay);
        }
        poseStack.popPose();
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(Yukkuricraft.MOD_ID, path);
    }
}
