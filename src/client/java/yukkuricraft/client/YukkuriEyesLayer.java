package yukkuricraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;
import software.bernie.geckolib.util.RenderUtil;
import yukkuricraft.Yukkuricraft;
import yukkuricraft.entity.YukkuriEntity;

import java.util.HashMap;
import java.util.Map;

// Draws the eyes. The model's eye cubes (any bone whose name starts with "eyes") are drawn a second
// time using the eye texture for this Yukkuri's eye set and life stage (adult and baby only;
// newborns never use an eye set):
//   textures/entity/eyes/<set>_<stage>.png    e.g. basic_eyes_yukuri.png, basic_eyes_kokuri.png
// Each eye texture must be the same size and layout as that stage's base texture, and transparent
// everywhere except the eye cubes.
public class YukkuriEyesLayer extends GeoRenderLayer<YukkuriEntity> {
    private static final String EYES_BONE_PREFIX = "eyes";

    // Texture existence is checked once per file, not every frame
    private static final Map<ResourceLocation, Boolean> EXISTS = new HashMap<>();

    public YukkuriEyesLayer(GeoRenderer<YukkuriEntity> renderer) {
        super(renderer);
    }

    @Override
    public void renderForBone(PoseStack poseStack, YukkuriEntity animatable, GeoBone bone,
                              RenderType renderType, MultiBufferSource bufferSource, VertexConsumer buffer,
                              float partialTick, int packedLight, int packedOverlay) {
        if (!bone.getName().startsWith(EYES_BONE_PREFIX)) {
            return;
        }
        // Only start from the top bone of an eyes group; its children are drawn below
        GeoBone parent = bone.getParent();
        if (parent != null && parent.getName().startsWith(EYES_BONE_PREFIX)) {
            return;
        }
        // Newborns are too small to show an eye style: their eyes stay as painted on the base texture
        if (animatable.isNewborn()) {
            return;
        }

        String stage = animatable.isBaby() ? "kokuri" : "yukuri";
        ResourceLocation texture = ResourceLocation.fromNamespaceAndPath(Yukkuricraft.MOD_ID,
                "textures/entity/eyes/" + animatable.getEyeSet().getName() + "_" + stage + ".png");
        if (!exists(texture)) {
            return; // missing file: skip rather than draw purple and black
        }

        VertexConsumer eyeBuffer = bufferSource.getBuffer(RenderType.entityCutoutNoCull(texture));
        // The pose stack is already at this bone's position. Draw its cubes, then those of every
        // bone inside it (the eye cubes may sit in child bones of "eyes").
        getRenderer().renderCubesOfBone(poseStack, bone, eyeBuffer, packedLight, packedOverlay, 0xFFFFFFFF);
        for (GeoBone child : bone.getChildBones()) {
            renderChild(poseStack, child, eyeBuffer, packedLight, packedOverlay);
        }
    }

    private void renderChild(PoseStack poseStack, GeoBone bone, VertexConsumer buffer,
                             int packedLight, int packedOverlay) {
        poseStack.pushPose();
        RenderUtil.prepMatrixForBone(poseStack, bone);
        getRenderer().renderCubesOfBone(poseStack, bone, buffer, packedLight, packedOverlay, 0xFFFFFFFF);
        for (GeoBone child : bone.getChildBones()) {
            renderChild(poseStack, child, buffer, packedLight, packedOverlay);
        }
        poseStack.popPose();
    }

    private static boolean exists(ResourceLocation texture) {
        return EXISTS.computeIfAbsent(texture,
                t -> Minecraft.getInstance().getResourceManager().getResource(t).isPresent());
    }
}
