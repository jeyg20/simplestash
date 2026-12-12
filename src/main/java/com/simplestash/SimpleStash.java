package com.simplestash;

import com.mojang.logging.LogUtils;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import org.slf4j.Logger;

/** Server-side quick stack. Clients do not need this mod. */
@Mod(SimpleStash.MODID)
public final class SimpleStash {
    public static final String MODID = "simplestash";
    public static final Logger LOG = LogUtils.getLogger();

    public SimpleStash() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, StashConfig.SPEC);
        MinecraftForge.EVENT_BUS.register(new StashEvents());
    }
}
