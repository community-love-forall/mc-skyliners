package dev.skyliners.compat;

import com.mojang.logging.LogUtils;
import net.neoforged.fml.ModList;
import org.slf4j.Logger;

public final class Blockpilot {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String COMMANDS = "dev.skyliners.compat.blockpilot.BlockpilotCommands";

    private Blockpilot() {
    }

    public static void register() {
        if (!ModList.get().isLoaded("blockpilot")) {
            return;
        }
        try {
            Class.forName(COMMANDS).getMethod("register").invoke(null);
        } catch (ClassNotFoundException e) {
            LOGGER.info("Skyliners was built without Blockpilot's API, so it gives Blockpilot no commands of its own");
        } catch (ReflectiveOperationException | LinkageError e) {
            LOGGER.warn("Blockpilot did not take Skyliners' commands", e);
        }
    }
}
