package com.lvntix.donutprofit;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/** Optional Mod Menu bridge to the existing screen and live client tracker. */
public final class DonutModMenuIntegration implements ModMenuApi {
    @Override
    public ConfigScreenFactory<ConfigScreen> getModConfigScreenFactory() {
        return DonutProfitClient::createConfigScreen;
    }
}
