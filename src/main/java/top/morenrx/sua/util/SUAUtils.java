package top.morenrx.sua.util;

import com.mojang.authlib.GameProfile;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.AccessLogRecord;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.BackpackStorage;
import net.p3pp3rf1y.sophisticatedcore.api.IStorageWrapper;
import net.p3pp3rf1y.sophisticatedcore.upgrades.voiding.VoidType;
import net.p3pp3rf1y.sophisticatedcore.upgrades.voiding.VoidUpgradeItem;
import net.p3pp3rf1y.sophisticatedcore.upgrades.voiding.VoidUpgradeWrapper;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

public class SUAUtils {

    public static class Backpack {
        private static final UUID FAKE_PLAYER_UUID = UUID.fromString("61664b79-57e6-4174-b4c1-7e1b8e4486da");
        private static final String FAKE_PLAYER_NAME = "精妙背包";
        private static final GameProfile FAKE_PLAYER_PROFILE = new GameProfile(FAKE_PLAYER_UUID, FAKE_PLAYER_NAME);

        public static @NotNull ServerPlayer getFakePlayer(@NotNull ServerLevel level) {
            return FakePlayerFactory.get(level, FAKE_PLAYER_PROFILE);
        }

        public static @NotNull ServerPlayer getBackpackOwner(@NotNull ServerLevel level, @Nullable UUID backpackUUID) {
            if (backpackUUID == null) return getFakePlayer(level);

            AccessLogRecord accessLogRecord = BackpackStorage.get().getAccessLogs().get(backpackUUID);
            if (accessLogRecord == null) return getFakePlayer(level);

            String playerName = accessLogRecord.getPlayerName();
            for (ServerPlayer serverplayer : level.getServer().getPlayerList().getPlayers()) {
                if (serverplayer.getGameProfile().getName().equalsIgnoreCase(playerName)
                        || serverplayer.getName().getString().equalsIgnoreCase(playerName)
                        || serverplayer.getDisplayName().getString().equalsIgnoreCase(playerName)) {
                    return serverplayer;
                }
            }
            return getFakePlayer(level);
        }

        public static boolean shouldDestroyAlways(IStorageWrapper storageWrapper, ItemStack stack) {
            List<VoidUpgradeWrapper> wrappers = storageWrapper.getUpgradeHandler().getTypeWrappers(VoidUpgradeItem.TYPE);
            for (VoidUpgradeWrapper voidUpgradeWrapper : wrappers) {
                if (voidUpgradeWrapper.getVoidType() == VoidType.ALWAYS && voidUpgradeWrapper.getFilterLogic().matchesFilter(stack)) {
                    return true;
                }
            }
            return false;
        }

        public static boolean shouldDestroyOverflow(IStorageWrapper storageWrapper, ItemStack stack) {
            List<VoidUpgradeWrapper> wrappers = storageWrapper.getUpgradeHandler().getTypeWrappers(VoidUpgradeItem.TYPE);
            for (VoidUpgradeWrapper voidUpgradeWrapper : wrappers) {
                if (voidUpgradeWrapper.getVoidType() != VoidType.ALWAYS && voidUpgradeWrapper.getFilterLogic().matchesFilter(stack)) {
                    return true;
                }
            }
            return false;
        }
    }
}
