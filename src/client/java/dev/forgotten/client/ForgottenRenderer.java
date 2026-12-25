package dev.forgotten.client;

import dev.forgotten.TheForgottenMod;
import dev.forgotten.entity.ForgottenEntity;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.MobEntityRenderer;
import net.minecraft.client.render.entity.feature.EyesFeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;

/** Uses only vanilla render layers, which is what keeps it working with Iris shader packs. */
public class ForgottenRenderer extends MobEntityRenderer<ForgottenEntity, ForgottenRenderState, ForgottenModel> {
    private static final Identifier TEXTURE = TheForgottenMod.id("textures/entity/forgotten.png");
    private static final RenderLayer EYES = RenderLayers.eyes(TheForgottenMod.id("textures/entity/forgotten_eyes.png"));

    public ForgottenRenderer(EntityRendererFactory.Context context) {
        super(context, new ForgottenModel(context.getPart(TheForgottenClient.LAYER)), 0.3f);
        addFeature(new Eyes(this));
    }

    private static class Eyes extends EyesFeatureRenderer<ForgottenRenderState, ForgottenModel> {
        Eyes(FeatureRendererContext<ForgottenRenderState, ForgottenModel> context) { super(context); }

        @Override
        public RenderLayer getEyesTexture() { return EYES; }
    }

    @Override
    public ForgottenRenderState createRenderState() { return new ForgottenRenderState(); }

    @Override
    public void updateRenderState(ForgottenEntity entity, ForgottenRenderState state, float delta) {
        super.updateRenderState(entity, state, delta);
        state.walk = MathHelper.lerp(delta, entity.walkPrev, entity.walk);
        state.sprint = MathHelper.lerp(delta, entity.sprintPrev, entity.sprint);
        state.strike = MathHelper.lerp(delta, entity.strikePrev, entity.strike);
        state.fade = MathHelper.lerp(delta, entity.fadePrev, entity.fade);
        state.attackAge = entity.attackTicks + delta;
        state.stare = MathHelper.lerp(delta, entity.starePrev, entity.stare);
        float rearing = entity.huntTicks + delta;
        state.rear = entity.huntTicks > 0 && rearing < 18 ? MathHelper.sin(MathHelper.PI * rearing / 18) : 0;
    }

    @Override
    public Identifier getTexture(ForgottenRenderState state) { return TEXTURE; }
}
