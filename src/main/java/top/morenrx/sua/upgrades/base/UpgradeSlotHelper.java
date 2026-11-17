package top.morenrx.sua.upgrades.base;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.IBackpackWrapper;
import net.p3pp3rf1y.sophisticatedcore.upgrades.IUpgradeItem;
import top.morenrx.sua.mixin.common.sophisticatedcore.UpgradeHandlerAccessor;

public class UpgradeSlotHelper {

    public static boolean isItemValid(IItemHandler itemHandler, int slotIndex, ItemStack stack) {
        if (stack.isEmpty()) return false;
        Item item = stack.getItem();
        if (item instanceof ISUAItemConfig config) {
            if (!config.isEnable() || !(item instanceof IUpgradeItem<?>)) {
                return false;
            }
            if (itemHandler instanceof UpgradeHandlerAccessor accessor) {
                return accessor.sua$getStorageWrapper() instanceof IBackpackWrapper;
            }
            return itemHandler.isItemValid(slotIndex, stack);
        }
        return itemHandler.isItemValid(slotIndex, stack);
    }
}
