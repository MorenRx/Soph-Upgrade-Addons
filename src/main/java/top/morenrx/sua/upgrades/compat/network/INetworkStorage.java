package top.morenrx.sua.upgrades.compat.network;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.p3pp3rf1y.sophisticatedcore.api.IStorageWrapper;
import org.jetbrains.annotations.Nullable;
import top.morenrx.sua.data.NetworkLocation;
import top.morenrx.sua.helper.NetworkStorageHelper;

import java.util.List;
import java.util.function.Predicate;

public interface INetworkStorage {
    class Data {
        public static final String KEY_POS = "pos";
        public static final String KEY_DIM = "dim";
    }

    String getName();

    boolean canBindBlock(BlockEntity blockEntity);

    default InteractionResult onBindBlock(UseOnContext context, BlockEntity blockEntity, ItemStack upgradeStack) {
        if (!canBindBlock(blockEntity)) return InteractionResult.PASS;
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (!level.isClientSide() && player != null) {
            long pos = blockEntity.getBlockPos().asLong();
            String dimensionKey = blockEntity.getLevel().dimension().location().toString();
            NetworkStorageHelper.modifyStorageTag(upgradeStack, getName(), tag -> {
                tag.putString(Data.KEY_DIM, dimensionKey);
                tag.putLong(Data.KEY_POS, pos);
            });
            player.sendSystemMessage(Component.translatable("message.soph_upgrade_addons.network." + getName() + ".linker"));
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    default InteractionResultHolder<ItemStack> onBindAir(Level level, Player player, InteractionHand hand, ItemStack upgradeStack) {
        return InteractionResultHolder.pass(upgradeStack);
    }

    default void clearBinding(ItemStack upgradeStack) {
        NetworkStorageHelper.clearStorageTag(upgradeStack, getName());
    }

    private static ResourceLocation getBoundDimension(CompoundTag tag) {
        if (tag == null || !tag.contains(Data.KEY_POS, Tag.TAG_ANY_NUMERIC) || !tag.contains(Data.KEY_DIM, Tag.TAG_STRING)) {
            return null;
        }
        String dim = tag.getString(Data.KEY_DIM);
        if (dim.isEmpty() || dim.startsWith(":")) {
            return null;
        }
        ResourceLocation dimLocation = ResourceLocation.tryParse(dim);
        if (dimLocation == null || dimLocation.getNamespace().isEmpty() || dimLocation.getPath().isEmpty()) {
            return null;
        }
        return dimLocation;
    }

    default boolean hasBinding(ItemStack upgradeStack) {
        return getBoundDimension(NetworkStorageHelper.getStorageTag(upgradeStack, getName())) != null;
    }

    default NetworkLocation resolveLocation(String type, ItemStack upgradeStack) {
        CompoundTag tag = NetworkStorageHelper.getStorageTag(upgradeStack, getName());
        ResourceLocation dimLocation = getBoundDimension(tag);
        if (dimLocation == null) {
            return new NetworkLocation(type, this, false, null, null, -1);
        }
        ResourceKey<Level> dimKey = ResourceKey.create(Registries.DIMENSION, dimLocation);
        BlockPos blockPos = BlockPos.of(tag.getLong(Data.KEY_POS));
        return new NetworkLocation(type, this, true, dimKey, blockPos, -1);
    }

    default void appendTooltip(ItemStack upgradeStack, List<Component> tooltip) {
        CompoundTag tag = NetworkStorageHelper.getStorageTag(upgradeStack, getName());
        ResourceLocation dimLocation = getBoundDimension(tag);
        if (dimLocation != null) {
            BlockPos blockPos = BlockPos.of(tag.getLong(Data.KEY_POS));
            String dimKey = "dimension." + dimLocation.getNamespace() + "." + dimLocation.getPath();
            MutableComponent linkedComponent = Component
                    .translatable(upgradeStack.getDescriptionId() + ".tooltip.linked." + getName())
                    .withStyle(ChatFormatting.AQUA);
            linkedComponent.append(Component.translatableWithFallback(dimKey, dimLocation.getPath()))
                    .append(String.format(" %d, %d, %d", blockPos.getX(), blockPos.getY(), blockPos.getZ()));
            tooltip.add(linkedComponent);
        }
    }

    default ItemStack insert(IStorageWrapper storageWrapper, ItemStack upgradeStack, ServerLevel serverLevel, Player player, ItemStack toInsert, boolean simulate) {
        return insert(storageWrapper, upgradeStack, serverLevel, player, toInsert, simulate, null);
    }

    default ItemStack insert(IStorageWrapper storageWrapper, ItemStack upgradeStack, ServerLevel serverLevel, Player player, ItemStack toInsert, boolean simulate, @Nullable NetworkLocation location) {
        return toInsert;
    }

    default boolean isValidDepositBlock(BlockEntity blockEntity) {
        return canBindBlock(blockEntity);
    }

    default NetworkInsertHandler getDepositInsertHandler(BlockEntity blockEntity) {
        return null;
    }

    default boolean isValidRestockBlock(BlockEntity blockEntity) {
        return canBindBlock(blockEntity);
    }

    default NetworkExtractHandler getRestockExtractHandler(BlockEntity blockEntity) {
        return null;
    }

    default void forEachStoredItem(BlockEntity blockEntity, Predicate<ItemStack> consumer) {
    }

    default @Nullable BlockEntity getTargetBlockEntity(ItemStack upgradeStack, ServerLevel currentLevel) {
        CompoundTag tag = NetworkStorageHelper.getStorageTag(upgradeStack, getName());
        ResourceLocation dimLocation = getBoundDimension(tag);
        if (dimLocation == null)
            return null;

        ResourceKey<Level> dimKey = ResourceKey.create(Registries.DIMENSION, dimLocation);

        ServerLevel targetLevel = currentLevel.getServer().getLevel(dimKey);
        BlockPos blockPos = BlockPos.of(tag.getLong(Data.KEY_POS));
        if (targetLevel == null || !targetLevel.isLoaded(blockPos)) return null;

        return targetLevel.getBlockEntity(blockPos);
    }

    @FunctionalInterface
    interface NetworkInsertHandler {
        ItemStack insert(ItemStack stack, Player player, boolean simulate);
    }

    @FunctionalInterface
    interface NetworkExtractHandler {
        ItemStack extract(ItemStack filterStack, int maxAmount, Player player, boolean simulate);
    }
}

