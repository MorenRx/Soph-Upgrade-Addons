package top.morenrx.sua.upgrades.compat.network;

import com.tom.storagemod.block.entity.InventoryConnectorBlockEntity;
import com.tom.storagemod.block.entity.StorageTerminalBlockEntity;
import com.tom.storagemod.inventory.IInventoryAccess;
import com.tom.storagemod.inventory.NetworkInventory;
import com.tom.storagemod.inventory.StoredItemStack;
import com.tom.storagemod.inventory.TerminalItemStack;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.wrapper.EmptyItemHandler;
import net.p3pp3rf1y.sophisticatedcore.api.IStorageWrapper;
import net.p3pp3rf1y.sophisticatedcore.inventory.ItemStackKey;
import org.jetbrains.annotations.Nullable;
import top.morenrx.sua.access.tomstorage.IStorageTerminalBlockEntityAccess;
import top.morenrx.sua.data.NetworkLocation;

import java.util.*;
import java.util.function.Predicate;

public class TomNetworkStorage implements INetworkStorage {

    @Override
    public String getName() {
        return NetworkStorageProvider.Data.TOM;
    }

    @Override
    public boolean canBindBlock(BlockEntity blockEntity) {
        return blockEntity instanceof StorageTerminalBlockEntity || blockEntity instanceof InventoryConnectorBlockEntity;
    }

    public static @Nullable IItemHandler getTerminalItemHandler(StorageTerminalBlockEntity terminal) {
        if (terminal.isRemoved() || terminal.getLevel() == null || !(terminal instanceof IStorageTerminalBlockEntityAccess access))
            return null;

        NetworkInventory netInv = access.sua$getItemCache();
        if (netInv == null) return null;

        IInventoryAccess invAccess = netInv.getAccess(terminal.getLevel(), terminal.getBlockPos());
        if (invAccess == null) return null;

        IItemHandler handler = invAccess.getPlatformHandler();
        if (handler == null || handler == EmptyItemHandler.INSTANCE || handler.getSlots() <= 0)
            return null;

        return handler;
    }

    public static @Nullable IItemHandler getStorageItemHandler(@Nullable BlockEntity blockEntity) {
        if (blockEntity == null || blockEntity.isRemoved() || blockEntity.getLevel() == null) return null;
        if (blockEntity instanceof StorageTerminalBlockEntity terminal) {
            return getTerminalItemHandler(terminal);
        }
        if (blockEntity instanceof InventoryConnectorBlockEntity connector) {
            IInventoryAccess invAccess = connector.getMergedHandler();
            if (invAccess == null) return null;
            IItemHandler handler = invAccess.getPlatformHandler();
            if (handler == null || handler == EmptyItemHandler.INSTANCE || handler.getSlots() <= 0)
                return null;
            return handler;
        }
        return null;
    }

    public static ItemStack pushStack(BlockEntity blockEntity, ItemStack stack, boolean simulate) {
        if (stack.isEmpty()) return ItemStack.EMPTY;

        IItemHandler handler = getStorageItemHandler(blockEntity);
        if (handler == null) return stack;

        return ItemHandlerHelper.insertItemStacked(handler, stack, simulate);
    }

    public static ItemStack pullStack(BlockEntity blockEntity, ItemStack filterStack, int maxAmount, boolean simulate) {
        if (filterStack.isEmpty() || maxAmount <= 0) return ItemStack.EMPTY;

        IItemHandler handler = getStorageItemHandler(blockEntity);
        if (handler == null) return ItemStack.EMPTY;

        int remainingNeeded = maxAmount;
        ItemStack result = ItemStack.EMPTY;

        for (int i = 0; i < handler.getSlots() && remainingNeeded > 0; i++) {
            ItemStack inSlot = handler.getStackInSlot(i);
            if (inSlot.isEmpty() || !ItemStack.isSameItemSameComponents(inSlot, filterStack))
                continue;

            ItemStack extracted = handler.extractItem(i, remainingNeeded, simulate);
            if (extracted.isEmpty()) continue;

            if (result.isEmpty()) {
                result = extracted.copy();
            } else {
                result.grow(extracted.getCount());
            }
            remainingNeeded -= extracted.getCount();
        }

        return result;
    }

    @Override
    public ItemStack insert(IStorageWrapper storageWrapper, ItemStack upgradeStack, ServerLevel serverLevel, Player player, ItemStack toInsert, boolean simulate, @Nullable NetworkLocation location) {
        BlockEntity blockEntity = location != null ? location.getBlockEntity(serverLevel) : getTargetBlockEntity(upgradeStack, serverLevel);
        if (!canBindBlock(blockEntity))
            return toInsert;

        return pushStack(blockEntity, toInsert, simulate);
    }

    @Override
    public NetworkInsertHandler getDepositInsertHandler(BlockEntity blockEntity) {
        if (!canBindBlock(blockEntity)) return null;

        return (stack, player, simulate) -> pushStack(blockEntity, stack, simulate);
    }

    @Override
    public NetworkExtractHandler getRestockExtractHandler(BlockEntity blockEntity) {
        if (!canBindBlock(blockEntity)) return null;

        return (filterStack, maxAmount, player, simulate) -> pullStack(blockEntity, filterStack, maxAmount, simulate);
    }

    @Override
    public void forEachStoredItem(BlockEntity blockEntity, Predicate<ItemStack> consumer) {
        if (!canBindBlock(blockEntity)) return;

        List<ItemStack> snapshot = new ArrayList<>();
        Set<ItemStackKey> seen = new HashSet<>();

        if (blockEntity instanceof StorageTerminalBlockEntity terminal) {
            Map<StoredItemStack, TerminalItemStack> stacks = terminal.getStacks();
            if (stacks != null && !stacks.isEmpty()) {
                for (TerminalItemStack terminalStack : stacks.values()) {
                    if (terminalStack == null || terminalStack.getQuantity() <= 0) continue;
                    ItemStack stack = terminalStack.getStack();
                    if (!stack.isEmpty() && seen.add(ItemStackKey.of(stack))) {
                        snapshot.add(stack.copyWithCount(1));
                    }
                }
            }
        }

        if (snapshot.isEmpty()) {
            IItemHandler handler = getStorageItemHandler(blockEntity);
            if (handler == null) return;
            for (int i = 0; i < handler.getSlots(); i++) {
                ItemStack stack = handler.getStackInSlot(i);
                if (!stack.isEmpty() && seen.add(ItemStackKey.of(stack))) {
                    snapshot.add(stack.copyWithCount(1));
                }
            }
        }

        for (ItemStack stack : snapshot) {
            if (!consumer.test(stack)) break;
        }
    }
}
