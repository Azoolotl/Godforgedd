package dev.azoolotl.godforged.item;

import dev.azoolotl.godforged.gem.Gem;
import net.minecraft.item.Item;

/** A unique gem item (not a renamed vanilla item). All logic lives server-side in the ability system. */
public class GemItem extends Item {
    public final Gem gem;

    public GemItem(Settings settings, Gem gem) {
        super(settings);
        this.gem = gem;
    }
}
