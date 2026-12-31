package com.xtoxray;

import com.xtoxray.network.HandshakeNetworking;
import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class XtoXray implements ModInitializer {
    public static final String MOD_ID = "xtoxray";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    public static final String ISSUES_URL = "https://github.com/RandomPixelStudios/X-To-Xray/issues";

    @Override
    public void onInitialize() {
        // The config is loaded in the client entrypoint, after every mod has registered its blocks.
        HandshakeNetworking.registerServer();
        LOGGER.info("X To Xray initialized");
    }
}