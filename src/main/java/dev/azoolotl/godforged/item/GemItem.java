package dev.azoolotl.godforged.item;

import dev.azoolotl.godforged.data.ModData;
import dev.azoolotl.godforged.effect.Fx;
import dev.azoolotl.godforged.gem.Gem;
import dev.azoolotl.godforged.effect.GemFx;
import dev.azoolotl.godforged.util.Compat;
import dev.azoolotl.godforged.util.Msg;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.world.World;

/**
 * A unique gem item (not a renamed vanilla item). All ability logic lives server-side. A gem crafted from a
 * Forgemaster's Core carries the UNATTUNED component; right-clicking it binds the gem to the player once.
 */
public class GemItem extends Item {
    public final Gem gem;

    public GemItem(Settings settings, Gem gem) {
        super(settings);
        this.gem = gem;
    }

    @Override
    public ActionResult use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        if (!stack.contains(ModComponents.UNATTUNED)) return ActionResult.PASS;
        if (user instanceof ServerPlayerEntity sp) {
            stack.remove(ModComponents.UNATTUNED);
            ModData.of(sp).owned.add(gem.id);
            var w = Compat.world(sp);
            GemFx.activation(sp, gem, 1);
            Fx.sphere(w, GemFx.palette(gem.id).main(), sp.getPos().add(0, 1, 0), 1.2, 50);
            Compat.sound(w, sp.getPos(), SoundEvents.BLOCK_BEACON_ACTIVATE, 1.4f, 1.3f);
            Msg.chat(sp, "The " + gem.displayName() + " gem binds itself to you.");
        }
        return ActionResult.SUCCESS;
    }
}
