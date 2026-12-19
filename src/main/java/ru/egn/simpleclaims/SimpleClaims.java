package ru.egn.simpleclaims;

import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;

@Mod(SimpleClaims.MOD_ID)
public class SimpleClaims {
    public static final String MOD_ID = "simpleclaims";

    public SimpleClaims() {
        NeoForge.EVENT_BUS.register(ClaimCommands.class);
        NeoForge.EVENT_BUS.register(ClaimProtection.class);
        NeoForge.EVENT_BUS.register(ClaimLifecycle.class);
    }
}
