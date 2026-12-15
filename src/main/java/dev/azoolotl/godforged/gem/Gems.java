package dev.azoolotl.godforged.gem;

import dev.azoolotl.godforged.data.Config;
import dev.azoolotl.godforged.data.ModData;
import dev.azoolotl.godforged.item.GemItem;
import dev.azoolotl.godforged.item.ModItems;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.LinkedHashMap;
import java.util.Map;

public final class Gems {
    public static final Map<String, Gem> ALL = new LinkedHashMap<>();

    static {
        reg(new GodforgedGem());
        reg(new CrimsonGem());
        reg(new AzureVoidGem());
        reg(new VitalisGem());
        reg(new DominionGem());
        reg(new CataclysmGem());
        reg(new TempestGem());
        reg(new ChronosGem());
    }

    private Gems() {}

    private static void reg(Gem g) {
        ALL.put(g.id, g);
    }

    public static Gem get(String id) {
        return ALL.get(id);
    }

    /** Gem in the main hand, then off hand, then the first gem found in the inventory. Works client + server. */
    public static Gem activeGem(PlayerEntity p) {
        Gem g = of(p.getMainHandStack());
        if (g != null) return g;
        g = of(p.getOffHandStack());
        if (g != null) return g;
        PlayerInventory inv = p.getInventory();
        for (int i = 0; i < inv.size(); i++) {
            g = of(inv.getStack(i));
            if (g != null) return g;
        }
        return null;
    }

    public static boolean carries(PlayerEntity p, String id) {
        PlayerInventory inv = p.getInventory();
        for (int i = 0; i < inv.size(); i++) {
            Gem g = of(inv.getStack(i));
            if (g != null && g.id.equals(id)) return true;
        }
        return false;
    }

    public static Gem of(ItemStack s) {
        return s.getItem() instanceof GemItem gi ? gi.gem : null;
    }

    public static void issue(ServerPlayerEntity p, Gem g) {
        ItemStack stack = new ItemStack(ModItems.GEMS.get(g.id));
        if (!p.getInventory().insertStack(stack)) p.dropItem(stack, false);
    }

    /** Gives back any owned gem the player is not carrying (after respawn / admin fixes). */
    public static void reissue(ServerPlayerEntity p) {
        if (!Config.reissueGemsOnRespawn) return;
        for (String id : ModData.of(p).owned) {
            Gem g = ALL.get(id);
            if (g != null && !carries(p, id)) issue(p, g);
        }
    }

    public static void removeItems(ServerPlayerEntity p, String id) {
        PlayerInventory inv = p.getInventory();
        for (int i = 0; i < inv.size(); i++) {
            Gem g = of(inv.getStack(i));
            if (g != null && g.id.equals(id)) inv.setStack(i, ItemStack.EMPTY);
        }
    }

    /** Gems are bound to their owner and never drop on death; they are re-issued on respawn. */
    public static void stripAll(ServerPlayerEntity p) {
        PlayerInventory inv = p.getInventory();
        for (int i = 0; i < inv.size(); i++) {
            if (of(inv.getStack(i)) != null && !inv.getStack(i).contains(dev.azoolotl.godforged.item.ModComponents.UNATTUNED)) inv.setStack(i, ItemStack.EMPTY);
        }
    }
}
