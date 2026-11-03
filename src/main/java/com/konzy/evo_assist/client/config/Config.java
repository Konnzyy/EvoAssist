package com.konzy.evo_assist.client.config;

import com.konzy.evo_assist.client.EvoAssistClient;
import com.teamresourceful.resourcefulconfig.api.annotations.ConfigInfo;

@com.teamresourceful.resourcefulconfig.api.annotations.Config(value = EvoAssistClient.MODID,
        categories = {ConfigMining.class, ConfigFishing.class, ConfigBosses.class, ConfigClan.class, ConfigVisual.class, ConfigChat.class, ConfigHunting.class})
@ConfigInfo(icon = "fish", title = "EvoAssist", descriptionTranslation = "evoassist.config.info")
public final class Config {}
