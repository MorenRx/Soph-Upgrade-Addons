package top.morenrx.sua.upgrades.compat.network;

import com.wintercogs.beyonddimensions.api.dimensionnet.DimensionsNet;
import com.wintercogs.beyonddimensions.api.storage.key.KeyAmount;
import com.wintercogs.beyonddimensions.api.storage.key.impl.ItemStackKey;
import com.wintercogs.beyonddimensions.common.block.entity.NetedBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.util.FakePlayer;
import net.p3pp3rf1y.sophisticatedcore.api.IStorageWrapper;
import org.jetbrains.annotations.Nullable;
import top.morenrx.sua.data.NetworkLocation;
import top.morenrx.sua.helper.NetworkStorageHelper;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

public class BDNetworkStorage implements INetworkStorage {

    public static class Data {
        public static final String KEY_ID = "id";
    }

    @Override
    public String getName() {
        return NetworkStorageProvider.Data.BD;
    }

    @Override
    public boolean canBindBlock(BlockEntity blockEntity) {
        return blockEntity instanceof NetedBlockEntity;
    }

    private static boolean hasPermission(DimensionsNet net, @Nullable Player player) {
        if (player == null || player instanceof FakePlayer) {
            return true;
        }
        return net.isOwner(player) || net.isManager(player) || net.getPlayers().contains(player.getUUID());
    }

    private static int getBoundNetId(CompoundTag tag) {
        if (tag == null || !tag.contains(Data.KEY_ID, Tag.TAG_ANY_NUMERIC)) {
            return DimensionsNet.NO_PRIMARY_NET_ID;
        }
        int netId = tag.getInt(Data.KEY_ID);
        return netId >= 0 ? netId : DimensionsNet.NO_PRIMARY_NET_ID;
    }

    @Override
    public InteractionResult onBindBlock(UseOnContext context, BlockEntity blockEntity, ItemStack upgradeStack) {
        if (!(blockEntity instanceof NetedBlockEntity netedBlockEntity)) {
            return InteractionResult.PASS;
        }
        int netId = netedBlockEntity.getNetId();
        if (netId < 0 || netId == DimensionsNet.NO_PRIMARY_NET_ID) {
            return InteractionResult.FAIL;
        }
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (!level.isClientSide() && player != null) {
            DimensionsNet net = netedBlockEntity.getNet();
            if (net == null || net.deleted || !hasPermission(net, player)) {
                return InteractionResult.FAIL;
            }
            CompoundTag tag = NetworkStorageHelper.getOrCreateStorageTag(upgradeStack, getName());
            tag.putInt(Data.KEY_ID, netId);
            Component netName = net.getNetworkName();
            player.sendSystemMessage(Component.translatable("message.soph_upgrade_addons.network.bd.linker", netName, netId));
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    public InteractionResultHolder<ItemStack> onBindAir(Level level, Player player, InteractionHand hand, ItemStack upgradeStack) {
        if (level.isClientSide()) return InteractionResultHolder.sidedSuccess(upgradeStack, true);

        DimensionsNet primaryNet = DimensionsNet.getPrimaryNetFromPlayer(player);
        if (primaryNet == null || primaryNet.deleted) {
            player.sendSystemMessage(Component.translatable("message.soph_upgrade_addons.network.bd.linker_fail").withStyle(ChatFormatting.RED));
            return InteractionResultHolder.fail(upgradeStack);
        }
        int netId = primaryNet.getId();
        CompoundTag tag = NetworkStorageHelper.getOrCreateStorageTag(upgradeStack, getName());
        tag.putInt(Data.KEY_ID, netId);
        Component netName = primaryNet.getNetworkName();
        player.sendSystemMessage(Component.translatable("message.soph_upgrade_addons.network.bd.linker", netName, netId));
        return InteractionResultHolder.sidedSuccess(upgradeStack, false);
    }

    @Override
    public boolean hasBinding(ItemStack upgradeStack) {
        return getBoundNetId(NetworkStorageHelper.getStorageTag(upgradeStack, getName())) != DimensionsNet.NO_PRIMARY_NET_ID;
    }

    @Override
    public void appendTooltip(ItemStack upgradeStack, List<Component> tooltip) {
        int netId = getBoundNetId(NetworkStorageHelper.getStorageTag(upgradeStack, getName()));
        if (netId != DimensionsNet.NO_PRIMARY_NET_ID) {
            MutableComponent linkedComponent = Component
                    .translatable(upgradeStack.getDescriptionId() + ".tooltip.linked.bd")
                    .withStyle(ChatFormatting.AQUA)
                    .append(Component.literal(" #" + netId));
            tooltip.add(linkedComponent);
        }
    }

    @Override
    public NetworkLocation resolveLocation(String type, ItemStack upgradeStack) {
        int id = getBoundNetId(NetworkStorageHelper.getStorageTag(upgradeStack, getName()));
        boolean bound = id != DimensionsNet.NO_PRIMARY_NET_ID;
        return new NetworkLocation(type, this, bound, null, null, id);
    }

    @Override
    public ItemStack insert(IStorageWrapper storageWrapper, ItemStack upgradeStack, ServerLevel serverLevel, Player player, ItemStack toInsert, boolean simulate, @Nullable NetworkLocation location) {
        if (toInsert.isEmpty()) return ItemStack.EMPTY;
        int netId = (location != null && location.hasBinding())
                ? location.netId()
                : getBoundNetId(NetworkStorageHelper.getStorageTag(upgradeStack, getName()));
        if (netId < 0 || netId == DimensionsNet.NO_PRIMARY_NET_ID)
            return toInsert;

        DimensionsNet net = DimensionsNet.getNetFromId(netId);
        if (net == null || net.deleted || !hasPermission(net, player))
            return toInsert;

        KeyAmount remaining = net.getUnifiedStorage().insert(new ItemStackKey(toInsert), toInsert.getCount(), simulate);
        if (remaining.isEmpty()) return ItemStack.EMPTY;
        ItemStack copy = toInsert.copy();
        copy.setCount((int) remaining.amount());
        return copy;
    }

    @Override
    public NetworkInsertHandler getDepositInsertHandler(BlockEntity blockEntity) {
        if (!(blockEntity instanceof NetedBlockEntity netedBlockEntity)) return null;
        DimensionsNet net = netedBlockEntity.getNet();
        if (net == null || net.deleted) return null;
        return (stack, player, simulate) -> {
            if (stack.isEmpty()) return ItemStack.EMPTY;
            if (net.deleted || !hasPermission(net, player)) return stack;
            KeyAmount remaining = net.getUnifiedStorage().insert(new ItemStackKey(stack), stack.getCount(), simulate);
            if (remaining.isEmpty()) return ItemStack.EMPTY;
            ItemStack copy = stack.copy();
            copy.setCount((int) remaining.amount());
            return copy;
        };
    }

    @Override
    public NetworkExtractHandler getRestockExtractHandler(BlockEntity blockEntity) {
        if (!(blockEntity instanceof NetedBlockEntity netedBlockEntity)) return null;
        DimensionsNet net = netedBlockEntity.getNet();
        if (net == null || net.deleted) return null;

        return (filterStack, maxAmount, player, simulate) -> {
            if (filterStack.isEmpty() || maxAmount <= 0 || net.deleted || !hasPermission(net, player)) return ItemStack.EMPTY;
            KeyAmount extracted = net.getUnifiedStorage().extract(new ItemStackKey(filterStack), maxAmount, simulate, true);
            if (extracted.isEmpty() || extracted.amount() <= 0) return ItemStack.EMPTY;
            ItemStack copy = filterStack.copy();
            copy.setCount((int) extracted.amount());
            return copy;
        };
    }

    @Override
    public void forEachStoredItem(BlockEntity blockEntity, Predicate<ItemStack> consumer) {
        if (!(blockEntity instanceof NetedBlockEntity netedBlockEntity)) return;
        DimensionsNet net = netedBlockEntity.getNet();
        if (net == null || net.deleted) return;

        List<ItemStack> snapshot = new ArrayList<>();
        for (KeyAmount keyAmount : net.getUnifiedStorage().getStorage()) {
            if (keyAmount.amount() > 0 && keyAmount.key() instanceof ItemStackKey itemKey) {
                ItemStack stack = itemKey.copyStack();
                if (!stack.isEmpty())
                    snapshot.add(stack);
            }
        }

        for (ItemStack stack : snapshot) {
            if (!consumer.test(stack)) break;
        }
    }
}
