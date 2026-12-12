package yukkuricraft.client;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import yukkuricraft.entity.YukkuriEntity;

public class YukkuriRenderer extends GeoEntityRenderer<YukkuriEntity> {
    // Shadow size per stage (in blocks)
    private static final float PAKOKURI_SHADOW = 0.12f;
    private static final float PKOKURI_SHADOW = 0.18f;
    private static final float YUKKURI_SHADOW = 0.3f;

    public YukkuriRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new YukkuriModel());
        this.shadowRadius = YUKKURI_SHADOW;
        addRenderLayer(new YukkuriAccessoryLayer(this));
        addRenderLayer(new YukkuriEyesLayer(this));
    }

    @Override
    protected float getShadowRadius(YukkuriEntity entity) {
        if (entity.isNewborn()) return PAKOKURI_SHADOW;
        if (entity.isBaby()) return PKOKURI_SHADOW;
        return YUKKURI_SHADOW;
    }
}
