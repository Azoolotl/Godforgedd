package dev.azoolotl.godforged.item;

import dev.azoolotl.godforged.GodForged;
import dev.azoolotl.godforged.gem.Gem;
import dev.azoolotl.godforged.gem.Gems;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;
import net.minecraft.util.Rarity;

import java.util.LinkedHashMap;
import java.util.Map;

public final class ModItems {
    public static final Map<String, GemItem> GEMS = new LinkedHashMap<>();
    public static Item FORGEMASTERS_CORE;

    private ModItems() {}

    public static void register() {
        for (Gem g : Gems.ALL.values()) {
            Identifier id = GodForged.id(g.id);
            RegistryKey<Item> key = RegistryKey.of(RegistryKeys.ITEM, id);
            Item.Settings settings = new Item.Settings()
                    .registryKey(key)
                    .maxCount(1)
                    .rarity(Rarity.EPIC)
                    .component(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
            GemItem item = new GemItem(settings, g);
            Registry.register(Registries.ITEM, key, item);
            GEMS.put(g.id, item);
        }
        RegistryKey<Item> coreKey = RegistryKey.of(RegistryKeys.ITEM, GodForged.id("forgemasters_core"));
        FORGEMASTERS_CORE = Registry.register(Registries.ITEM, coreKey, new Item(new Item.Settings()
                .registryKey(coreKey).maxCount(16).rarity(Rarity.EPIC)
                .component(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true)));
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.COMBAT).register(entries -> {
            GEMS.values().forEach(entries::add);
            entries.add(FORGEMASTERS_CORE);
        });
    }
}
