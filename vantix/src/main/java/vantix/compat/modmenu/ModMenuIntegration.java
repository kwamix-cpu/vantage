package vantix.compat.modmenu;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import vantix.ui.MenuScreen;

/** Mod Menu's settings button opens Vantix's menu. Fabric only loads this when Mod Menu asks for it. */
public final class ModMenuIntegration implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() { return MenuScreen::new; }
}
