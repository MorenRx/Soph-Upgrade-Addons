package top.morenrx.sua.helper;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.p3pp3rf1y.sophisticatedbackpacks.Config;
import net.p3pp3rf1y.sophisticatedcore.util.WorldHelper;
import top.morenrx.sua.upgrades.network_deposit.NetworkDepositUpgradeHandler;
import top.morenrx.sua.upgrades.network_restock.NetworkRestockUpgradeHandler;

public class NetworkInteractionHelper {

    private static final boolean HAS_CORE_INTERACT_CHECK = hasCoreInteractCheck();

    private NetworkInteractionHelper() {
    }

    private static boolean hasCoreInteractCheck() {
        try {
            WorldHelper.class.getMethod("playerMayInteract", Player.class, BlockPos.class);
            return true;
        } catch (NoSuchMethodException | LinkageError e) {
            return false;
        }
    }

    public static boolean canInteract(BlockPos pos, Level level, Player player) {
        if (player == null || level != player.level() || !level.isLoaded(pos) || !player.canInteractWithBlock(pos, 0)) {
            return false;
        }
        if (!playerMayInteract(player, level, pos)) {
            return false;
        }
        return !Config.SERVER.noInteractionBlocks.isBlockInteractionDisallowed(level.getBlockState(pos).getBlock());
    }

    public static boolean tryNetworkInteraction(BlockPos pos, Level level, ItemStack backpack, Direction face, Player player) {
        BlockEntity te = level.getBlockEntity(pos);
        if (te == null) {
            return false;
        }
        boolean deposited = NetworkDepositUpgradeHandler.tryDeposit(face, player, backpack, te);
        boolean restocked = NetworkRestockUpgradeHandler.tryRestock(face, player, backpack, te);
        return deposited || restocked;
    }

    private static boolean playerMayInteract(Player player, Level level, BlockPos pos) {
        if (HAS_CORE_INTERACT_CHECK) {
            return SophCoreInteractionCompat.playerMayInteract(player, pos);
        }
        return player.mayInteract(level, pos);
    }
}
