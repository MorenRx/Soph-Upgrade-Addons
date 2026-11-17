package top.morenrx.sua.upgrades.compat.network;

import com.refinedmods.refinedstorage.api.core.Action;
import com.refinedmods.refinedstorage.api.network.Network;
import com.refinedmods.refinedstorage.api.network.impl.node.AbstractNetworkNode;
import com.refinedmods.refinedstorage.api.network.node.NetworkNode;
import com.refinedmods.refinedstorage.api.network.storage.StorageNetworkComponent;
import com.refinedmods.refinedstorage.api.storage.Actor;
import com.refinedmods.refinedstorage.common.api.security.PlatformSecurityNetworkComponent;
import com.refinedmods.refinedstorage.common.api.support.network.AbstractNetworkNodeContainerBlockEntity;
import com.refinedmods.refinedstorage.common.api.support.network.NetworkNodeContainerProvider;
import com.refinedmods.refinedstorage.common.security.BuiltinPermission;
import com.refinedmods.refinedstorage.common.support.resource.ItemResource;
import com.refinedmods.refinedstorage.neoforge.api.RefinedStorageNeoForgeApi;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.p3pp3rf1y.sophisticatedcore.api.IStorageWrapper;
import org.jetbrains.annotations.Nullable;
import top.morenrx.sua.data.NetworkLocation;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

public class RSNetworkStorage implements INetworkStorage {

    @Override
    public String getName() {
        return NetworkStorageProvider.Data.RS;
    }

    @Nullable
    private static NetworkNodeContainerProvider getContainerProvider(@Nullable BlockEntity blockEntity) {
        if (blockEntity instanceof AbstractNetworkNodeContainerBlockEntity<?> nodeEntity) {
            return nodeEntity.getContainerProvider();
        }
        if (blockEntity != null && blockEntity.getLevel() != null) {
            Level level = blockEntity.getLevel();
            var cap = RefinedStorageNeoForgeApi.INSTANCE.getNetworkNodeContainerProviderCapability();
            NetworkNodeContainerProvider provider = level.getCapability(cap, blockEntity.getBlockPos(), blockEntity.getBlockState(), blockEntity, null);
            if (provider != null) return provider;
            for (Direction dir : Direction.values()) {
                provider = level.getCapability(cap, blockEntity.getBlockPos(), blockEntity.getBlockState(), blockEntity, dir);
                if (provider != null) return provider;
            }
        }
        return null;
    }

    @Override
    public boolean canBindBlock(BlockEntity blockEntity) {
        return getContainerProvider(blockEntity) != null;
    }

    @Nullable
    private static Network getActiveNetwork(@Nullable BlockEntity blockEntity) {
        NetworkNodeContainerProvider provider = getContainerProvider(blockEntity);
        if (provider == null) return null;
        for (var container : provider.getContainers()) {
            NetworkNode node = container.getNode();
            Network network = node.getNetwork();
            if (network == null) continue;
            if (node instanceof AbstractNetworkNode abstractNode && !abstractNode.isActive()) {
                continue;
            }
            return network;
        }
        return null;
    }

    @Nullable
    private static Network getAnyNetwork(@Nullable BlockEntity blockEntity) {
        NetworkNodeContainerProvider provider = getContainerProvider(blockEntity);
        if (provider == null) return null;
        for (var container : provider.getContainers()) {
            Network network = container.getNode().getNetwork();
            if (network != null) return network;
        }
        return null;
    }

    private static boolean hasPermission(Network network, BuiltinPermission permission, @Nullable Player player) {
        if (!(player instanceof ServerPlayer serverPlayer) || player instanceof FakePlayer) {
            return true;
        }
        PlatformSecurityNetworkComponent security = network.getComponent(PlatformSecurityNetworkComponent.class);
        return security == null || security.isAllowed(permission, serverPlayer);
    }

    @Override
    public InteractionResult onBindBlock(UseOnContext context, BlockEntity blockEntity, ItemStack upgradeStack) {
        if (!canBindBlock(blockEntity)) return InteractionResult.PASS;
        if (!context.getLevel().isClientSide()) {
            Network network = getAnyNetwork(blockEntity);
            Player player = context.getPlayer();
            if (network != null && !hasPermission(network, BuiltinPermission.INSERT, player) && !hasPermission(network, BuiltinPermission.EXTRACT, player)) {
                return InteractionResult.FAIL;
            }
        }
        return INetworkStorage.super.onBindBlock(context, blockEntity, upgradeStack);
    }

    @Override
    public ItemStack insert(IStorageWrapper storageWrapper, ItemStack upgradeStack, ServerLevel serverLevel, Player player, ItemStack toInsert, boolean simulate, @Nullable NetworkLocation location) {
        if (toInsert.isEmpty()) return ItemStack.EMPTY;
        BlockEntity blockEntity = location != null ? location.getBlockEntity(serverLevel) : getTargetBlockEntity(upgradeStack, serverLevel);
        Network network = getActiveNetwork(blockEntity);
        if (network == null || !hasPermission(network, BuiltinPermission.INSERT, player)) return toInsert;

        StorageNetworkComponent storage = network.getComponent(StorageNetworkComponent.class);
        if (storage == null) return toInsert;

        ItemResource itemResource = ItemResource.ofItemStack(toInsert);
        Action action = simulate ? Action.SIMULATE : Action.EXECUTE;
        Actor actor = player != null ? player::getScoreboardName : Actor.EMPTY;

        long inserted = storage.insert(itemResource, toInsert.getCount(), action, actor);
        if (inserted == toInsert.getCount()) return ItemStack.EMPTY;
        if (inserted <= 0) return toInsert;

        ItemStack copy = toInsert.copy();
        copy.setCount(copy.getCount() - (int) inserted);
        return copy;
    }

    @Override
    public NetworkInsertHandler getDepositInsertHandler(BlockEntity blockEntity) {
        Network network = getActiveNetwork(blockEntity);
        if (network == null) return null;
        StorageNetworkComponent storage = network.getComponent(StorageNetworkComponent.class);
        if (storage == null) return null;

        return (stack, player, simulate) -> {
            if (stack.isEmpty()) return ItemStack.EMPTY;
            Network currentNetwork = getActiveNetwork(blockEntity);
            if (currentNetwork == null || !hasPermission(currentNetwork, BuiltinPermission.INSERT, player)) return stack;
            ItemResource itemResource = ItemResource.ofItemStack(stack);
            Action action = simulate ? Action.SIMULATE : Action.EXECUTE;
            Actor actor = player != null ? player::getScoreboardName : Actor.EMPTY;

            long inserted = storage.insert(itemResource, stack.getCount(), action, actor);
            if (inserted == stack.getCount()) return ItemStack.EMPTY;
            if (inserted <= 0) return stack;

            ItemStack copy = stack.copy();
            copy.setCount(copy.getCount() - (int) inserted);
            return copy;
        };
    }

    @Override
    public NetworkExtractHandler getRestockExtractHandler(BlockEntity blockEntity) {
        Network network = getActiveNetwork(blockEntity);
        if (network == null) return null;
        StorageNetworkComponent storage = network.getComponent(StorageNetworkComponent.class);
        if (storage == null) return null;

        return (filterStack, maxAmount, player, simulate) -> {
            if (filterStack.isEmpty() || maxAmount <= 0) return ItemStack.EMPTY;
            Network currentNetwork = getActiveNetwork(blockEntity);
            if (currentNetwork == null || !hasPermission(currentNetwork, BuiltinPermission.EXTRACT, player)) return ItemStack.EMPTY;
            ItemResource itemResource = ItemResource.ofItemStack(filterStack);
            Action action = simulate ? Action.SIMULATE : Action.EXECUTE;
            Actor actor = player != null ? player::getScoreboardName : Actor.EMPTY;

            long extracted = storage.extract(itemResource, maxAmount, action, actor);
            if (extracted <= 0) return ItemStack.EMPTY;
            return itemResource.toItemStack(extracted);
        };
    }

    @Override
    public void forEachStoredItem(BlockEntity blockEntity, Predicate<ItemStack> consumer) {
        Network network = getActiveNetwork(blockEntity);
        if (network == null) return;
        StorageNetworkComponent storage = network.getComponent(StorageNetworkComponent.class);
        if (storage == null) return;

        List<ItemStack> snapshot = new ArrayList<>();
        for (var resourceAmount : storage.getAll()) {
            if (resourceAmount.amount() > 0 && resourceAmount.resource() instanceof ItemResource itemResource) {
                ItemStack stack = itemResource.toItemStack();
                if (!stack.isEmpty()) snapshot.add(stack);
            }
        }

        for (ItemStack stack : snapshot) {
            if (!consumer.test(stack)) break;
        }
    }
}
