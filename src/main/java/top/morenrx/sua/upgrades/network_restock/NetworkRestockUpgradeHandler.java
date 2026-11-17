package top.morenrx.sua.upgrades.network_restock;

import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.items.ItemHandlerHelper;
import net.p3pp3rf1y.sophisticatedbackpacks.api.CapabilityBackpackWrapper;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.IBackpackWrapper;
import net.p3pp3rf1y.sophisticatedbackpacks.upgrades.restock.RestockUpgradeWrapper;
import net.p3pp3rf1y.sophisticatedcore.inventory.ITrackedContentsItemHandler;
import net.p3pp3rf1y.sophisticatedcore.inventory.InventoryHandler;
import net.p3pp3rf1y.sophisticatedcore.inventory.ItemStackKey;
import net.p3pp3rf1y.sophisticatedcore.settings.memory.MemorySettingsCategory;
import net.p3pp3rf1y.sophisticatedcore.upgrades.ContentsFilterLogic;
import net.p3pp3rf1y.sophisticatedcore.upgrades.ContentsFilterType;
import net.p3pp3rf1y.sophisticatedcore.upgrades.PrimaryMatch;
import net.p3pp3rf1y.sophisticatedcore.upgrades.voiding.VoidType;
import net.p3pp3rf1y.sophisticatedcore.upgrades.voiding.VoidUpgradeItem;
import net.p3pp3rf1y.sophisticatedcore.upgrades.voiding.VoidUpgradeWrapper;
import org.jetbrains.annotations.Nullable;
import top.morenrx.sua.helper.SalvagingHelper;
import top.morenrx.sua.upgrades.base.ISUAItemConfig;
import top.morenrx.sua.upgrades.compat.network.INetworkStorage;
import top.morenrx.sua.upgrades.compat.network.NetworkStorageProvider;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class NetworkRestockUpgradeHandler {

    public static boolean tryRestock(Direction face, Player player, ItemStack backpack, BlockEntity te) {
        INetworkStorage storage = findRestockStorage(te);
        if (storage == null)
            return false;

        if (player.level().isClientSide())
            return true;

        return backpack.getCapability(CapabilityBackpackWrapper.getCapabilityInstance())
                .map(wrapper -> {
                    List<RestockUpgradeWrapper> upgradeWrappers = wrapper.getUpgradeHandler().getTypeWrappers(NetworkRestockUpgrade.TYPE)
                            .stream()
                            .filter(w -> !(w.getUpgradeStack().getItem() instanceof ISUAItemConfig config) || config.isEnable())
                            .toList();
                    if (upgradeWrappers.isEmpty()) return false;

                    INetworkStorage.NetworkExtractHandler extractHandler = storage.getRestockExtractHandler(te);
                    if (extractHandler == null) return false;

                    ITrackedContentsItemHandler inventoryHandler = wrapper.getInventoryForUpgradeProcessing();
                    wrapper.getInventoryHandler().getSlotTracker();

                    RestockContext ctx = new RestockContext(player, wrapper, inventoryHandler, storage, te, extractHandler);

                    return processBackpackRestock(ctx, upgradeWrappers);
                })
                .orElse(false);
    }

    private static @Nullable INetworkStorage findRestockStorage(BlockEntity te) {
        for (INetworkStorage storage : NetworkStorageProvider.get().getStorages().values()) {
            if (storage.isValidRestockBlock(te)) return storage;
        }
        return null;
    }

    private static boolean processBackpackRestock(RestockContext ctx, List<RestockUpgradeWrapper> upgradeWrappers) {
        int totalRestocked = 0;
        for (RestockUpgradeWrapper upgradeWrapper : upgradeWrappers) {
            totalRestocked += processRestockUpgrade(ctx, upgradeWrapper);
        }
        notifyRestockResult(ctx.player(), totalRestocked);
        return true;
    }

    private static int processRestockUpgrade(RestockContext ctx, RestockUpgradeWrapper upgradeWrapper) {
        if (!hasAnySpace(ctx.inventoryHandler())) {
            return 0;
        }

        ContentsFilterLogic filterLogic = upgradeWrapper.getFilterLogic();
        List<ItemStack> exactCandidates = collectExactCandidates(ctx, filterLogic);
        if (exactCandidates != null) {
            int restockedCount = 0;
            for (ItemStack candidate : exactCandidates) {
                if (!hasAnySpace(ctx.inventoryHandler())) break;
                if (!hasAcceptingSlot(ctx.inventoryHandler(), candidate)) continue;
                if (filterLogic.matchesFilter(candidate) && restockItem(ctx, candidate) > 0) {
                    restockedCount++;
                }
            }
            return restockedCount;
        }

        int[] restockedCount = new int[1];

        ctx.storage().forEachStoredItem(ctx.targetBlockEntity(), sampleStack -> {
            if (!hasAcceptingSlot(ctx.inventoryHandler(), sampleStack))
                return hasAnySpace(ctx.inventoryHandler());

            if (filterLogic.matchesFilter(sampleStack))
                if (restockItem(ctx, sampleStack) > 0)
                    restockedCount[0]++;

            return hasAnySpace(ctx.inventoryHandler());
        });

        return restockedCount[0];
    }

    private static @Nullable List<ItemStack> collectExactCandidates(RestockContext ctx, ContentsFilterLogic filterLogic) {
        if (filterLogic.getPrimaryMatch() != PrimaryMatch.ITEM || !filterLogic.shouldMatchDurability() || !filterLogic.shouldMatchNbt()) {
            return null;
        }

        ContentsFilterType filterType = filterLogic.getFilterType();
        if (filterType == ContentsFilterType.BLOCK) {
            return null;
        }

        List<ItemStack> candidates = new ArrayList<>();
        Set<ItemStackKey> seen = new HashSet<>();

        if (filterType == ContentsFilterType.ALLOW) {
            var filterHandler = filterLogic.getFilterHandler();
            for (int i = 0; i < filterHandler.getSlots(); i++) {
                ItemStack stack = filterHandler.getStackInSlot(i);
                if (!stack.isEmpty() && seen.add(ItemStackKey.of(stack))) {
                    candidates.add(stack.copyWithCount(1));
                }
            }
            return candidates;
        }

        if (filterType == ContentsFilterType.STORAGE) {
            ITrackedContentsItemHandler handler = ctx.inventoryHandler();
            for (int i = 0; i < handler.getSlots(); i++) {
                ItemStack stack = handler.getStackInSlot(i);
                if (!stack.isEmpty() && seen.add(ItemStackKey.of(stack))) {
                    candidates.add(stack.copyWithCount(1));
                }
            }
            MemorySettingsCategory memorySettings = ctx.wrapper().getSettingsHandler().getTypeCategory(MemorySettingsCategory.class);
            int mainSlots = ctx.wrapper().getInventoryHandler().getSlots();
            for (int slot = 0; slot < mainSlots; slot++) {
                memorySettings.getSlotFilterStack(slot, true).ifPresent(stack -> {
                    if (!stack.isEmpty() && seen.add(ItemStackKey.of(stack))) {
                        candidates.add(stack.copyWithCount(1));
                    }
                });
            }
            return candidates;
        }

        return null;
    }

    private static int restockItem(RestockContext ctx, ItemStack targetStack) {
        if (wouldBeVoidedOrSalvaged(ctx.wrapper(), targetStack, false)) {
            return 0;
        }

        ITrackedContentsItemHandler handler = ctx.inventoryHandler();
        int totalExtracted = 0;

        // Phase A: 优先填满已存在相同物品的未满槽位
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            ItemStack inSlot = handler.getStackInSlot(slot);
            if (inSlot.isEmpty() || !ItemHandlerHelper.canItemStacksStack(inSlot, targetStack)) {
                continue;
            }
            int limit = getSlotStackLimit(handler, slot, targetStack);
            int needed = limit - inSlot.getCount();
            if (needed <= 0) continue;

            int moved = fillSlot(ctx, slot, targetStack, needed);
            totalExtracted += moved;
            if (moved < needed) {
                return totalExtracted;
            }
        }

        // Phase B: 填充合法空槽位（逐槽校验 SLOT_OVERFLOW 避免触发虚空销毁）
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            if (!handler.getStackInSlot(slot).isEmpty() || !handler.isItemValid(slot, targetStack)) {
                continue;
            }
            if (wouldBeVoidedOrSalvaged(ctx.wrapper(), targetStack, true)) {
                break;
            }
            int limit = getSlotStackLimit(handler, slot, targetStack);
            if (limit <= 0) continue;

            int moved = fillSlot(ctx, slot, targetStack, limit);
            totalExtracted += moved;
            if (moved < limit) {
                break;
            }
        }

        return totalExtracted;
    }

    private static int fillSlot(RestockContext ctx, int slot, ItemStack targetStack, int needed) {
        ITrackedContentsItemHandler handler = ctx.inventoryHandler();
        int totalMoved = 0;
        int remainingNeeded = needed;
        int maxBatch = Math.max(1, targetStack.getMaxStackSize());

        while (remainingNeeded > 0) {
            int batch = Math.min(remainingNeeded, maxBatch);
            int beforeCount = handler.getStackInSlot(slot).getCount();
            int moved = transferBatchToSlot(ctx, slot, targetStack, batch);
            if (moved <= 0) break;

            int afterCount = handler.getStackInSlot(slot).getCount();
            int storedDelta = afterCount - beforeCount;
            totalMoved += moved;
            if (storedDelta <= 0) break;

            remainingNeeded -= storedDelta;
            if (moved < batch) break;
        }

        return totalMoved;
    }

    private static int transferBatchToSlot(RestockContext ctx, int slot, ItemStack targetStack, int requestedAmount) {
        ITrackedContentsItemHandler handler = ctx.inventoryHandler();
        ItemStack testStack = targetStack.copyWithCount(requestedAmount);
        ItemStack simRemainder = handler.insertItem(slot, testStack, true);
        int canAccept = requestedAmount - simRemainder.getCount();
        if (canAccept <= 0) return 0;

        ItemStack extracted = ctx.extractHandler().extract(targetStack, canAccept, ctx.player(), false);
        if (extracted.isEmpty()) return 0;

        ItemStack realRemainder = handler.insertItem(slot, extracted, false);
        int accepted = extracted.getCount() - realRemainder.getCount();

        if (!realRemainder.isEmpty()) {
            INetworkStorage.NetworkInsertHandler insertHandler = ctx.storage().getDepositInsertHandler(ctx.targetBlockEntity());
            if (insertHandler != null) {
                realRemainder = insertHandler.insert(realRemainder, ctx.player(), false);
            }
            if (!realRemainder.isEmpty()) {
                ItemHandlerHelper.giveItemToPlayer(ctx.player(), realRemainder);
            }
        }

        return accepted;
    }

    private static boolean wouldBeVoidedOrSalvaged(IBackpackWrapper wrapper, ItemStack stack, boolean fillingEmptySlot) {
        List<VoidUpgradeWrapper> voidWrappers = wrapper.getUpgradeHandler().getTypeWrappers(VoidUpgradeItem.TYPE);
        for (VoidUpgradeWrapper voidWrapper : voidWrappers) {
            VoidType voidType = voidWrapper.getVoidType();
            if (voidType == VoidType.ALWAYS && voidWrapper.getFilterLogic().matchesFilter(stack)) {
                return true;
            }
            if (fillingEmptySlot && voidType == VoidType.SLOT_OVERFLOW
                    && voidWrapper.getFilterLogic().matchesFilter(stack)
                    && voidWrapper.hasSlotOverflowMatch(wrapper.getInventoryHandler(), stack)) {
                return true;
            }
        }
        return SalvagingHelper.shouldSalvaging(wrapper, stack) != null;
    }

    private static int getSlotStackLimit(ITrackedContentsItemHandler handler, int slot, ItemStack stack) {
        if (handler instanceof InventoryHandler inventoryHandler) {
            return inventoryHandler.getStackLimit(slot, stack);
        }
        int slotLimit = handler.getSlotLimit(slot);
        int stackMax = Math.max(1, stack.getMaxStackSize());
        if (stackMax >= 64) {
            return slotLimit;
        }
        int scaled = (int) Math.min(Integer.MAX_VALUE, ((long) slotLimit * stackMax) / 64L);
        return Math.max(stackMax, scaled);
    }

    private static boolean hasAcceptingSlot(ITrackedContentsItemHandler handler, ItemStack stack) {
        for (int i = 0; i < handler.getSlots(); i++) {
            ItemStack inSlot = handler.getStackInSlot(i);
            if (inSlot.isEmpty()) {
                if (handler.isItemValid(i, stack)) return true;
                continue;
            }
            if (ItemHandlerHelper.canItemStacksStack(inSlot, stack) && inSlot.getCount() < getSlotStackLimit(handler, i, inSlot)) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasAnySpace(ITrackedContentsItemHandler handler) {
        for (int i = 0; i < handler.getSlots(); i++) {
            ItemStack stack = handler.getStackInSlot(i);
            if (stack.isEmpty() || stack.getCount() < getSlotStackLimit(handler, i, stack)) {
                return true;
            }
        }
        return false;
    }

    private static void notifyRestockResult(Player player, int restockedCount) {
        String translKey = restockedCount > 0
                ? "gui.sophisticatedbackpacks.status.stacks_restocked"
                : "gui.sophisticatedbackpacks.status.nothing_to_restock";
        player.displayClientMessage(Component.translatable(translKey, restockedCount), true);
    }

    public record RestockContext(Player player, IBackpackWrapper wrapper, ITrackedContentsItemHandler inventoryHandler,
                                 INetworkStorage storage, BlockEntity targetBlockEntity,
                                 INetworkStorage.NetworkExtractHandler extractHandler) {
    }
}
