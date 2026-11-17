package top.morenrx.sua.helper;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.p3pp3rf1y.sophisticatedcore.util.WorldHelper;

final class SophCoreInteractionCompat {

    private SophCoreInteractionCompat() {
    }

    static boolean playerMayInteract(Player player, BlockPos pos) {
        return WorldHelper.playerMayInteract(player, pos);
    }
}
