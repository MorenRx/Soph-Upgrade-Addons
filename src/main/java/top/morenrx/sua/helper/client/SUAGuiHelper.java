package top.morenrx.sua.helper.client;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.p3pp3rf1y.sophisticatedcore.client.gui.controls.ToggleButton;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.Dimension;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.Position;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.TextureBlitData;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.UV;
import top.morenrx.sua.SophUpgradeAddons;

public class SUAGuiHelper {
    private static final ResourceLocation ICONS = SophUpgradeAddons.id("textures/gui/icons.png");

    private SUAGuiHelper() {
    }

    public static ToggleButton.StateData getButtonStateData(UV uv, String tooltip, Dimension dimension, Position offset) {
        return getButtonStateData(uv, Component.translatable(tooltip), dimension, offset);
    }

    public static ToggleButton.StateData getButtonStateData(UV uv, Component tooltip, Dimension dimension, Position offset) {
        return new ToggleButton.StateData(getTextureBlitData(uv, dimension, offset), tooltip);
    }

    public static TextureBlitData getTextureBlitData(UV uv, Dimension dimension, Position offset) {
        return new TextureBlitData(ICONS, offset, Dimension.SQUARE_256, uv, dimension);
    }
}
