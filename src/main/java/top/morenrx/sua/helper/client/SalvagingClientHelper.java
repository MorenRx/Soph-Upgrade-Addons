package top.morenrx.sua.helper.client;

import dev.shadowsoffire.apotheosis.adventure.loot.LootRarity;
import dev.shadowsoffire.apotheosis.adventure.loot.RarityRegistry;
import dev.shadowsoffire.placebo.reload.DynamicHolder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.p3pp3rf1y.sophisticatedbackpacks.client.gui.SBPTranslationHelper;
import net.p3pp3rf1y.sophisticatedcore.client.gui.controls.ButtonDefinition;
import net.p3pp3rf1y.sophisticatedcore.client.gui.controls.ButtonDefinitions;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.Dimension;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.Position;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.UV;
import top.morenrx.sua.init.SUACompat;
import top.morenrx.sua.upgrades.salvaging.gui.OverlayToggleButton;

import java.util.ArrayList;
import java.util.List;

public class SalvagingClientHelper {
    public static final List<OverlayToggleButton.StateData<Boolean>> EQUIPMENT_RARITY = new ArrayList<>();
    public static final List<OverlayToggleButton.StateData<Boolean>> GEM_RARITY = new ArrayList<>();
    public static final ButtonDefinition.Toggle<Boolean> SALVAGING_EQUIPMENT = ButtonDefinitions.createToggleButtonDefinition(
            ButtonDefinitions.getBooleanStateData(
                    SUAGuiHelper.getButtonStateData(new UV(48, 16), SBPTranslationHelper.INSTANCE.translUpgradeButton("salvaging_equipment_enable"), Dimension.SQUARE_16, new Position(1, 1)),
                    SUAGuiHelper.getButtonStateData(new UV(64, 16), SBPTranslationHelper.INSTANCE.translUpgradeButton("salvaging_equipment_disable"), Dimension.SQUARE_16, new Position(1, 1))
            ));
    public static final ButtonDefinition.Toggle<Boolean> SALVAGING_GEM = ButtonDefinitions.createToggleButtonDefinition(
            ButtonDefinitions.getBooleanStateData(
                    SUAGuiHelper.getButtonStateData(new UV(0, 16), SBPTranslationHelper.INSTANCE.translUpgradeButton("salvaging_gem_enable"), Dimension.SQUARE_16, new Position(1, 1)),
                    SUAGuiHelper.getButtonStateData(new UV(16, 16), SBPTranslationHelper.INSTANCE.translUpgradeButton("salvaging_gem_disable"), Dimension.SQUARE_16, new Position(1, 1))
            ));
    public static final ButtonDefinition.Toggle<Boolean> SALVAGING_OTHER = ButtonDefinitions.createToggleButtonDefinition(
            ButtonDefinitions.getBooleanStateData(
                    SUAGuiHelper.getButtonStateData(new UV(96, 16), SBPTranslationHelper.INSTANCE.translUpgradeButton("salvaging_other_enable"), Dimension.SQUARE_16, new Position(1, 1)),
                    SUAGuiHelper.getButtonStateData(new UV(112, 16), SBPTranslationHelper.INSTANCE.translUpgradeButton("salvaging_other_disable"), Dimension.SQUARE_16, new Position(1, 1))
            ));

    static {
        refreshRarities();
    }

    public static void refreshRarities() {
        if (!SUACompat.APOTHEOSIS.getAsBoolean()) return;
        ApotheosisRarities.refresh();
    }

    private static final class ApotheosisRarities {
        private static List<DynamicHolder<LootRarity>> cachedRarities = List.of();

        private static void refresh() {
            List<DynamicHolder<LootRarity>> currentRarities = RarityRegistry.INSTANCE.getOrderedRarities();
            if (currentRarities.equals(cachedRarities) && !EQUIPMENT_RARITY.isEmpty()) return;
            for (DynamicHolder<LootRarity> holder : currentRarities) {
                if (!holder.isBound()) return;
            }

            cachedRarities = List.copyOf(currentRarities);
            EQUIPMENT_RARITY.clear();
            GEM_RARITY.clear();
            for (DynamicHolder<LootRarity> orderedRarity : currentRarities) {
                LootRarity lootRarity = orderedRarity.get();
                EQUIPMENT_RARITY.add(new OverlayToggleButton.StateData<>(
                        ButtonDefinitions.createToggleButtonDefinition(ButtonDefinitions.getBooleanStateData(
                                SUAGuiHelper.getButtonStateData(new UV(48, 16),
                                        Component.translatable(SBPTranslationHelper.INSTANCE.translUpgradeButton("equipment_rarity_enable")).append(Component.translatable(SBPTranslationHelper.INSTANCE.translUpgradeButton("equipment"), Component.translatable("rarity." + RarityRegistry.INSTANCE.getKey(lootRarity)))).withStyle(Style.EMPTY.withColor(lootRarity.getColor())),
                                        Dimension.SQUARE_16, new Position(1, 1)),
                                SUAGuiHelper.getButtonStateData(new UV(64, 16),
                                        Component.translatable(SBPTranslationHelper.INSTANCE.translUpgradeButton("equipment_rarity_disable")).append(Component.translatable(SBPTranslationHelper.INSTANCE.translUpgradeButton("equipment"), Component.translatable("rarity." + RarityRegistry.INSTANCE.getKey(lootRarity)))).withStyle(Style.EMPTY.withColor(lootRarity.getColor())),
                                        Dimension.SQUARE_16, new Position(1, 1))
                        )),
                        SUAGuiHelper.getTextureBlitData(new UV(80, 16), Dimension.SQUARE_16, new Position(1, 1)),
                        lootRarity.getColor()::getValue
                ));
                GEM_RARITY.add(new OverlayToggleButton.StateData<>(
                        ButtonDefinitions.createToggleButtonDefinition(ButtonDefinitions.getBooleanStateData(
                                SUAGuiHelper.getButtonStateData(new UV(0, 16),
                                        Component.translatable(SBPTranslationHelper.INSTANCE.translUpgradeButton("gem_rarity_enable")).append(Component.translatable("item.apotheosis.gem." + RarityRegistry.INSTANCE.getKey(lootRarity), Component.translatable(SBPTranslationHelper.INSTANCE.translUpgradeButton("gem")))).withStyle(Style.EMPTY.withColor(lootRarity.getColor())),
                                        Dimension.SQUARE_16, new Position(1, 1)),
                                SUAGuiHelper.getButtonStateData(new UV(16, 16),
                                        Component.translatable(SBPTranslationHelper.INSTANCE.translUpgradeButton("gem_rarity_disable")).append(Component.translatable("item.apotheosis.gem." + RarityRegistry.INSTANCE.getKey(lootRarity), Component.translatable(SBPTranslationHelper.INSTANCE.translUpgradeButton("gem")))).withStyle(Style.EMPTY.withColor(lootRarity.getColor())),
                                        Dimension.SQUARE_16, new Position(1, 1))
                        )),
                        SUAGuiHelper.getTextureBlitData(new UV(32, 16), Dimension.SQUARE_16, new Position(1, 1)),
                        lootRarity.getColor()::getValue
                ));
            }
        }
    }
}
