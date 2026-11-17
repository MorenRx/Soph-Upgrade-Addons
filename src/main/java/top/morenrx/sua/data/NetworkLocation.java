package top.morenrx.sua.data;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;
import top.morenrx.sua.init.SUADataComponents;
import top.morenrx.sua.upgrades.compat.network.INetworkStorage;
import top.morenrx.sua.upgrades.compat.network.NetworkStorageProvider;

public record NetworkLocation(
        String storageType,
        @Nullable INetworkStorage storage,
        boolean hasBinding,
        @Nullable ResourceKey<Level> dimension,
        @Nullable BlockPos pos,
        int netId
) {

    public static NetworkLocation fromUpgrade(ItemStack upgrade) {
        String type = upgrade.getOrDefault(SUADataComponents.NETWORK_TYPE, NetworkStorageProvider.Data.BACKPACK);

        if (type.isEmpty())
            type = NetworkStorageProvider.Data.BACKPACK;

        if (!NetworkStorageProvider.get().hasStorage(type))
            type = NetworkStorageProvider.get().getDefaultStorageType();

        INetworkStorage storage = NetworkStorageProvider.get().getStorage(type);
        if (storage == null) {
            return new NetworkLocation(type, null, false, null, null, -1);
        }

        return storage.resolveLocation(type, upgrade);
    }

    public @Nullable BlockEntity getBlockEntity(ServerLevel currentLevel) {
        if (dimension == null || pos == null) return null;
        ServerLevel targetLevel = currentLevel.getServer().getLevel(dimension);
        if (targetLevel == null || !targetLevel.isLoaded(pos)) return null;
        return targetLevel.getBlockEntity(pos);
    }
}
