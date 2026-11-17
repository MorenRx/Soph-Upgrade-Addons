package top.morenrx.sua.upgrades.network_magnet;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.p3pp3rf1y.sophisticatedbackpacks.client.gui.SBPTranslationHelper;
import net.p3pp3rf1y.sophisticatedcore.client.gui.StorageScreenBase;
import net.p3pp3rf1y.sophisticatedcore.client.gui.UpgradeSettingsTab;
import net.p3pp3rf1y.sophisticatedcore.client.gui.controls.ButtonDefinition;
import net.p3pp3rf1y.sophisticatedcore.client.gui.controls.ButtonDefinitions;
import net.p3pp3rf1y.sophisticatedcore.client.gui.controls.ToggleButton;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.*;
import net.p3pp3rf1y.sophisticatedcore.upgrades.ContentsFilterControl;
import net.p3pp3rf1y.sophisticatedcore.upgrades.ContentsFilterType;
import top.morenrx.sua.helper.client.NetworkStorageClientHelper;
import top.morenrx.sua.upgrades.compat.network.NetworkStorageProvider;
import top.morenrx.sua.helper.client.SUAGuiHelper;

public class NetworkMagnetUpgradeTab extends UpgradeSettingsTab<NetworkMagnetUpgradeContainer> {
    private static final ButtonDefinition.Toggle<Boolean> PICKUP_ITEMS = ButtonDefinitions.createToggleButtonDefinition(
            ButtonDefinitions.getBooleanStateData(
                    GuiHelper.getButtonStateData(new UV(128, 48), TranslationHelper.INSTANCE.translUpgradeButton("pickup_items"), Dimension.SQUARE_16, new Position(1, 1)),
                    GuiHelper.getButtonStateData(new UV(144, 48), TranslationHelper.INSTANCE.translUpgradeButton("do_not_pickup_items"), Dimension.SQUARE_16, new Position(1, 1))
            ));

    private static final ButtonDefinition.Toggle<Boolean> PICKUP_XP = ButtonDefinitions.createToggleButtonDefinition(
            ButtonDefinitions.getBooleanStateData(
                    GuiHelper.getButtonStateData(new UV(96, 48), Dimension.SQUARE_16, new Position(1, 1), Component.translatable(TranslationHelper.INSTANCE.translUpgradeButton("pickup_xp")), Component.translatable(TranslationHelper.INSTANCE.translUpgradeButton("pickup_xp.detail")).withStyle(ChatFormatting.DARK_GRAY).withStyle(ChatFormatting.ITALIC)),
                    GuiHelper.getButtonStateData(new UV(112, 48), TranslationHelper.INSTANCE.translUpgradeButton("do_not_pickup_xp"), Dimension.SQUARE_16, new Position(1, 1))
            ));

    private static final ButtonDefinition.Toggle<Boolean> ENABLE_VOID = ButtonDefinitions.createToggleButtonDefinition(
            ButtonDefinitions.getBooleanStateData(
                    SUAGuiHelper.getButtonStateData(new UV(0, 0), SBPTranslationHelper.INSTANCE.translUpgradeButton("enable_void"), Dimension.SQUARE_16, new Position(1, 1)),
                    SUAGuiHelper.getButtonStateData(new UV(16, 0), SBPTranslationHelper.INSTANCE.translUpgradeButton("do_not_enable_void"), Dimension.SQUARE_16, new Position(1, 1))
            ));

    protected ContentsFilterControl filterLogicControl;

    protected NetworkMagnetUpgradeTab(NetworkMagnetUpgradeContainer upgradeContainer, Position position, StorageScreenBase<?> screen, Component tabLabel, Component closedTooltip) {
        super(upgradeContainer, position, screen, tabLabel, closedTooltip);

        addHideableChild(new ToggleButton<>(new Position(x + 3, y + 24), PICKUP_ITEMS,
                button -> getContainer().setPickupItems(!getContainer().shouldPickupItems()),
                () -> getContainer().shouldPickupItems()));
        addHideableChild(new ToggleButton<>(new Position(x + 21, y + 24), PICKUP_XP,
                button -> getContainer().setPickupXp(!getContainer().shouldPickupXp()),
                () -> getContainer().shouldPickupXp()));
        addHideableChild(new ToggleButton<>(new Position(x + 39, y + 24), ENABLE_VOID,
                button -> getContainer().setEnableVoid(!getContainer().shouldEnableVoid()),
                () -> getContainer().shouldEnableVoid()));
        if (NetworkStorageClientHelper.getButtonStates().size() > 1) {
            addHideableChild(new ToggleButton<>(new Position(x + 57, y + 24), NetworkStorageClientHelper.getNetworkTypeButtonDefinition(),
                    button -> getContainer().setNetworkType(NetworkStorageProvider.get().nextNetworkType(getContainer().shouldNetworkType())),
                    () -> getContainer().shouldNetworkType()));
        }
    }

    @Override
    protected void moveSlotsToTab() {
        filterLogicControl.moveSlotsToView();
    }

    public static class Basic extends NetworkMagnetUpgradeTab {
        public Basic(NetworkMagnetUpgradeContainer upgradeContainer, Position position, StorageScreenBase<?> screen, int slotsPerRow, ButtonDefinition.Toggle<ContentsFilterType> contentsFilterButton) {
            super(upgradeContainer, position, screen, SBPTranslationHelper.INSTANCE.translUpgrade("network_magnet"), SBPTranslationHelper.INSTANCE.translUpgradeTooltip("network_magnet"));
            filterLogicControl = addHideableChild(new ContentsFilterControl.Advanced(screen, new Position(x + 3, y + 44), getContainer().getFilterLogicContainer(),
                    slotsPerRow, contentsFilterButton));
        }
    }
}