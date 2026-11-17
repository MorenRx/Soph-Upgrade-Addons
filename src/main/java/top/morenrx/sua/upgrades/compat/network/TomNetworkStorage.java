package top.morenrx.sua.upgrades.compat.network;

import com.tom.storagemod.tile.InventoryConnectorBlockEntity;
import com.tom.storagemod.tile.StorageTerminalBlockEntity;
import com.tom.storagemod.util.StoredItemStack;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;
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
        if (terminal.isRemoved() || terminal.getLevel() == null) return null;
        if (terminal instanceof IStorageTerminalBlockEntityAccess access) {
            IItemHandler handler = access.sua$getItemHandler();
            if (handler == null) {
                access.sua$setUpdateItems(true);
                terminal.updateServer();
                handler = access.sua$getItemHandler();
            }
            return handler;
        }
        return null;
    }

    public static @Nullable IItemHandler getStorageItemHandler(@Nullable BlockEntity blockEntity) {
        if (blockEntity == null || blockEntity.isRemoved() || blockEntity.getLevel() == null) return null;
        if (blockEntity instanceof StorageTerminalBlockEntity terminal) {
            return getTerminalItemHandler(terminal);
        }
        if (blockEntity instanceof InventoryConnectorBlockEntity connector) {
            return connector.getInventory().orElse(null);
        }
        return null;
    }

    public static ItemStack pushStack(BlockEntity blockEntity, ItemStack stack, boolean simulate) {
        if (stack.isEmpty()) return ItemStack.EMPTY;
        IItemHandler handler = getStorageItemHandler(blockEntity);
        if (handler != null) {
            ItemStack remaining = ItemHandlerHelper.insertItemStacked(handler, stack, simulate);
            if (!simulate && remaining.getCount() < stack.getCount() && blockEntity instanceof IStorageTerminalBlockEntityAccess access) {
                access.sua$setUpdateItems(true);
            }
            return remaining;
        }
        return stack;
    }

    public static ItemStack pullStack(BlockEntity blockEntity, ItemStack filterStack, int maxAmount, boolean simulate) {
        if (filterStack.isEmpty() || maxAmount <= 0) return ItemStack.EMPTY;
        IItemHandler handler = getStorageItemHandler(blockEntity);
        if (handler == null) return ItemStack.EMPTY;

        int remainingNeeded = maxAmount;
        ItemStack extracted = ItemStack.EMPTY;

        for (int i = 0; i < handler.getSlots(); i++) {
            ItemStack inSlot = handler.getStackInSlot(i);
            if (inSlot.isEmpty() || !ItemHandlerHelper.canItemStacksStack(inSlot, filterStack)) continue;

            ItemStack pulled = handler.extractItem(i, remainingNeeded, simulate);
            if (pulled.isEmpty()) continue;

            if (extracted.isEmpty()) {
                extracted = pulled.copy();
            } else {
                extracted.grow(pulled.getCount());
            }

            remainingNeeded -= pulled.getCount();
            if (remainingNeeded <= 0) break;
        }
        if (!simulate && !extracted.isEmpty() && blockEntity instanceof IStorageTerminalBlockEntityAccess access) {
            access.sua$setUpdateItems(true);
        }
        return extracted;
    }

    @Override
    public ItemStack insert(IStorageWrapper storageWrapper, ItemStack upgradeStack, ServerLevel serverLevel, Player player, ItemStack toInsert, boolean simulate, @Nullable NetworkLocation location) {
        BlockEntity blockEntity = location != null ? location.getBlockEntity(serverLevel) : getTargetBlockEntity(upgradeStack, serverLevel);
        if (!canBindBlock(blockEntity)) return toInsert;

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
            getTerminalItemHandler(terminal);
            Map<StoredItemStack, Long> stacks = terminal.getStacks();
            if (stacks != null && !stacks.isEmpty()) {
                for (Map.Entry<StoredItemStack, Long> entry : stacks.entrySet()) {
                    if (entry.getValue() == null || entry.getValue() <= 0) continue;
                    ItemStack stack = entry.getKey().getStack();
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
