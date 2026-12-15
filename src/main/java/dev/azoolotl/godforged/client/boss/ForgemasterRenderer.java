package dev.azoolotl.godforged.client.boss;

import dev.azoolotl.godforged.GodForged;
import dev.azoolotl.godforged.entity.boss.ForgemasterEntity;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.util.Identifier;

public class ForgemasterRenderer extends LivingEntityRenderer<ForgemasterEntity, ForgemasterRenderState, ForgemasterModel> {
    private static final Identifier[] TEXTURES = {
            GodForged.id("textures/entity/forgemaster_1.png"),
            GodForged.id("textures/entity/forgemaster_2.png"),
            GodForged.id("textures/entity/forgemaster_3.png")};

    public ForgemasterRenderer(EntityRendererFactory.Context ctx) {
        super(ctx, new ForgemasterModel(ctx.getPart(ForgemasterModel.LAYER)), 1.6f);
    }

    @Override
    public ForgemasterRenderState createRenderState() {
        return new ForgemasterRenderState();
    }

    @Override
    public void updateRenderState(ForgemasterEntity entity, ForgemasterRenderState state, float tickDelta) {
        super.updateRenderState(entity, state, tickDelta);
        state.phase = entity.getPhase();
        state.action = entity.getAction();
        state.flags = entity.flagsValue();
        state.actionTicks = entity.actionTicks();
    }

    @Override
    public Identifier getTexture(ForgemasterRenderState state) {
        return TEXTURES[Math.max(0, Math.min(2, state.phase - 1))];
    }
}
