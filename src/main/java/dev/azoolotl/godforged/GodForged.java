package dev.azoolotl.godforged;

import dev.azoolotl.godforged.command.GodForgedCommand;
import dev.azoolotl.godforged.data.Config;
import dev.azoolotl.godforged.data.ModData;
import dev.azoolotl.godforged.event.ModEvents;
import dev.azoolotl.godforged.gem.Gems;
import dev.azoolotl.godforged.entity.ModEntities;
import dev.azoolotl.godforged.item.ModComponents;
import dev.azoolotl.godforged.item.ModItems;
import dev.azoolotl.godforged.network.ServerNetworking;
import net.fabricmc.api.ModInitializer;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** GODFORGED main entrypoint (server + client common initialisation). */
public class GodForged implements ModInitializer {
    public static final String MOD_ID = "godforged";
    public static final Logger LOG = LoggerFactory.getLogger("GODFORGED");

    public static Identifier id(String path) {
        return Identifier.of(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        Config.load();
        ModData.init();
        ModComponents.init();
        ModEntities.register();
        ModItems.register();
        ServerNetworking.register();
        GodForgedCommand.register();
        ModEvents.register();
        LOG.info("GODFORGED initialised with {} gems", Gems.ALL.size());
    }
}
