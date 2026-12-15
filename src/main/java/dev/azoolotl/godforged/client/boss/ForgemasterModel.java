package dev.azoolotl.godforged.client.boss;

import dev.azoolotl.godforged.GodForged;
import dev.azoolotl.godforged.entity.boss.ForgemasterEntity;
import net.minecraft.client.model.*;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.render.entity.model.EntityModelLayer;

/**
 * Procedural model: armoured torso, helm, shoulder plates, floating arms, a chest core, a halo, two rotating
 * rings, six orbiting crystals and six armour fragments. Phase 1 wears the armour, phase 2 loses it (the shards
 * float free), phase 3 is the radiant bare form. Everything animates from the synced phase/action/flags.
 */
public class ForgemasterModel extends EntityModel<ForgemasterRenderState> {
    public static final EntityModelLayer LAYER = new EntityModelLayer(GodForged.id("forgemaster"), "main");

    private final ModelPart body, head, armL, armR, core, helm, shoulderL, shoulderR, belt, halo, ringA, ringB;
    private final ModelPart[] crystals = new ModelPart[6];
    private final ModelPart[] fragments = new ModelPart[6];
    private final ModelPart[] skirt = new ModelPart[3];

    public ForgemasterModel(ModelPart root) {
        super(root);
        body = root.getChild("body");
        head = root.getChild("head");
        armL = root.getChild("armL");
        armR = root.getChild("armR");
        core = root.getChild("core");
        helm = root.getChild("helm");
        shoulderL = root.getChild("shoulderL");
        shoulderR = root.getChild("shoulderR");
        belt = root.getChild("belt");
        halo = root.getChild("halo");
        ringA = root.getChild("ringA");
        ringB = root.getChild("ringB");
        for (int i = 0; i < 6; i++) {
            crystals[i] = root.getChild("crystal" + i);
            fragments[i] = root.getChild("frag" + i);
        }
        for (int i = 0; i < 3; i++) skirt[i] = root.getChild("skirt" + i);
    }

    private static void ring(ModelPartData root, String name, float radius, int u, int v, float pitch) {
        ModelPartData ring = root.addChild(name, ModelPartBuilder.create(), ModelTransform.of(0, 8, 0, pitch, 0, 0));
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4;
            ring.addChild(name + i, ModelPartBuilder.create().uv(u, v).cuboid(-3.4f, -0.6f, -0.6f, 6.8f, 1.2f, 1.2f),
                    ModelTransform.of((float) (Math.cos(a) * radius), 0, (float) (Math.sin(a) * radius), 0, (float) (-(a + Math.PI / 2)), 0));
        }
    }

    public static TexturedModelData getTexturedModelData() {
        ModelData md = new ModelData();
        ModelPartData root = md.getRoot();
        // texture quadrants (128x128): white armour (0,0), dark metal (64,0), gold (0,64), violet energy (64,64)
        root.addChild("body", ModelPartBuilder.create().uv(0, 0).cuboid(-6, -8, -3.5f, 12, 16, 7), ModelTransform.pivot(0, 8, 0));
        root.addChild("head", ModelPartBuilder.create().uv(0, 24).cuboid(-4, -8, -4, 8, 8, 8), ModelTransform.pivot(0, 0, 0));
        root.addChild("helm", ModelPartBuilder.create().uv(28, 42).cuboid(-4.6f, -8.6f, -4.6f, 9.2f, 4.2f, 9.2f), ModelTransform.pivot(0, 0, 0));
        root.addChild("shoulderL", ModelPartBuilder.create().uv(0, 42).cuboid(-3, -2, -4, 6, 4, 8), ModelTransform.pivot(-9, 0, 0));
        root.addChild("shoulderR", ModelPartBuilder.create().uv(0, 42).mirrored().cuboid(-3, -2, -4, 6, 4, 8), ModelTransform.pivot(9, 0, 0));
        root.addChild("belt", ModelPartBuilder.create().uv(0, 64).cuboid(-6.6f, -1, -4.1f, 13.2f, 2, 8.2f), ModelTransform.pivot(0, 14, 0));
        root.addChild("armL", ModelPartBuilder.create().uv(64, 0).cuboid(-2, 0, -2, 4, 14, 4), ModelTransform.pivot(-8, 2, 0));
        root.addChild("armR", ModelPartBuilder.create().uv(64, 0).mirrored().cuboid(-2, 0, -2, 4, 14, 4), ModelTransform.pivot(8, 2, 0));
        root.addChild("core", ModelPartBuilder.create().uv(64, 64).cuboid(-2.5f, -2.5f, -1, 5, 5, 2), ModelTransform.pivot(0, 6, -4.2f));
        for (int i = 0; i < 3; i++) { // the lower body is a ring of hanging tassets: it floats, it has no legs
            root.addChild("skirt" + i, ModelPartBuilder.create().uv(64, 20).cuboid(-1.5f, 0, -1.5f, 3, 10, 3), ModelTransform.pivot(-4 + 4 * i, 16, 0));
        }
        ring(root, "halo", 6.5f, 0, 70, 0f);
        ring(root, "ringA", 13f, 0, 76, 0.35f);
        ring(root, "ringB", 17f, 0, 82, -0.5f);
        for (int i = 0; i < 6; i++) {
            root.addChild("crystal" + i, ModelPartBuilder.create().uv(64, 80).cuboid(-1.5f, -3, -1.5f, 3, 6, 3), ModelTransform.pivot(0, 8, 0));
            root.addChild("frag" + i, ModelPartBuilder.create().uv(64, 96).cuboid(-2, -1, -1, 4, 2, 2), ModelTransform.pivot(0, 8, 0));
        }
        return TexturedModelData.of(md, 128, 128);
    }

    private static float ease(float x) {
        return Math.max(0f, Math.min(1f, x));
    }

    @Override
    public void setAngles(ForgemasterRenderState s) {
        super.setAngles(s);
        float t = s.age;
        int phase = Math.max(1, Math.min(3, s.phase));
        boolean unstable = (s.flags & (ForgemasterEntity.F_TRANSITION | ForgemasterEntity.F_DYING)) != 0;
        boolean exposed = (s.flags & ForgemasterEntity.F_VULNERABLE) != 0;
        float bob = (float) Math.sin(t * 0.08) * 1.2f;

        // armour exists only in phase 1; in phase 2 the pieces float free as fragments
        helm.visible = shoulderL.visible = shoulderR.visible = belt.visible = phase == 1;
        for (ModelPart f : fragments) f.visible = phase >= 2;

        body.setPivot(0, 8 + bob, 0);
        head.setPivot(0, bob, 0);
        helm.setPivot(0, bob, 0);
        shoulderL.setPivot(-9, bob, 0);
        shoulderR.setPivot(9, bob, 0);
        belt.setPivot(0, 14 + bob, 0);
        core.setPivot(0, 6 + bob, -4.2f);
        for (int i = 0; i < 3; i++) skirt[i].setPivot(-4 + 4 * i, 16 + bob, 0);
        for (ModelPart sk : skirt) sk.pitch = (float) Math.sin(t * 0.07) * 0.06f;

        head.yaw = s.relativeHeadYaw * ((float) Math.PI / 180f);
        head.pitch = s.pitch * ((float) Math.PI / 180f);
        helm.yaw = head.yaw;
        helm.pitch = head.pitch;

        armL.setPivot(-8, 2 + bob, 0);
        armR.setPivot(8, 2 + bob, 0);
        armL.pitch = (float) Math.sin(t * 0.05) * 0.08f;
        armR.pitch = (float) Math.sin(t * 0.05 + 1f) * 0.08f;
        armL.roll = 0.08f;
        armR.roll = -0.08f;

        float p = s.actionTicks;
        switch (s.action) {
            case 1 -> { // Forge Strike: wind up, then a fast overhead swing
                armR.pitch = p < 12 ? -2.4f * ease(p / 12f) : -2.4f + 3.2f * ease((p - 12f) / 5f);
                body.yaw = p < 12 ? 0.25f * ease(p / 12f) : 0.25f - 0.5f * ease((p - 12f) / 5f);
            }
            case 2, 8, 10, 13 -> { // big area attacks: both arms thrown up while energy gathers
                armL.pitch = armR.pitch = -2.7f * ease(p / 24f);
                armL.roll = 0.5f * ease(p / 24f);
                armR.roll = -0.5f * ease(p / 24f);
            }
            case 3 -> { // orbs: arms spread, palms out
                armL.roll = 1.2f * ease(p / 10f);
                armR.roll = -1.2f * ease(p / 10f);
                armL.pitch = armR.pitch = -0.4f;
            }
            case 4, 6, 12 -> { // seals / fractures / judgment: both hands point forward
                armL.pitch = armR.pitch = -1.5f * ease(p / 8f);
            }
            case 5 -> { // protection: arms crossed over the core
                armL.pitch = armR.pitch = -0.9f;
                armL.yaw = 0.7f;
                armR.yaw = -0.7f;
            }
            case 7 -> { // echoes: alternating raised arms
                armL.pitch = -1.8f * ease((float) Math.sin(p * 0.25) * 0.5f + 0.5f);
                armR.pitch = -1.8f * ease((float) Math.cos(p * 0.25) * 0.5f + 0.5f);
            }
            case 9 -> { // exposed core: head back, arms down and open
                head.pitch = -0.5f;
                armL.roll = 0.7f;
                armR.roll = -0.7f;
            }
            case 11 -> { // reforging: both hands slam down
                armL.pitch = armR.pitch = 0.9f - 0.4f * (float) Math.sin(p * 0.3);
                body.pitch = 0.15f;
            }
            default -> { }
        }
        if (unstable) {
            body.roll = (float) Math.sin(t * 1.7) * 0.09f;
            head.roll = (float) Math.sin(t * 2.1) * 0.12f;
        }

        // the core pulses faster each phase and blazes while exposed
        float pulse = 1f + (0.12f + 0.06f * phase) * (float) Math.sin(t * (0.15f + 0.07f * phase)) + (exposed ? 0.45f : 0f);
        core.xScale = core.yScale = core.zScale = pulse;

        // halo and rings: slow and steady, unstable in the transitions, faster in later phases
        float spin = 0.02f * (1 + 0.7f * (phase - 1)) * (unstable ? 3.2f : 1f);
        halo.setPivot(0, -13 + bob, 0);
        halo.yaw = t * 0.04f;
        ringA.setPivot(0, 8 + bob, 0);
        ringB.setPivot(0, 8 + bob, 0);
        ringA.yaw = t * spin * 1.5f;
        ringB.yaw = -t * spin;
        ringA.roll = unstable ? (float) Math.sin(t * 0.9) * 0.4f : 0f;

        for (int i = 0; i < 6; i++) { // crystals orbit at ring radius, fragments a little tighter
            float a = t * 0.03f * (1 + 0.5f * phase) + i * (float) Math.PI / 3f;
            crystals[i].setPivot((float) Math.cos(a) * 21f, 8 + bob + (float) Math.sin(t * 0.07 + i) * 3f, (float) Math.sin(a) * 21f);
            crystals[i].yaw = -a;
            float b2 = -t * 0.045f + i * (float) Math.PI / 3f;
            fragments[i].setPivot((float) Math.cos(b2) * 10f, 4 + bob + (float) Math.sin(t * 0.09 + i * 2) * 4f, (float) Math.sin(b2) * 10f);
            fragments[i].yaw = b2;
            fragments[i].pitch = t * 0.05f + i;
        }
    }
}
