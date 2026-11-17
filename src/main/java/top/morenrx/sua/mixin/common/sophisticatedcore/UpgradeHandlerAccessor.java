package top.morenrx.sua.mixin.common.sophisticatedcore;

import net.p3pp3rf1y.sophisticatedcore.api.IStorageWrapper;
import net.p3pp3rf1y.sophisticatedcore.upgrades.UpgradeHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = UpgradeHandler.class, remap = false)
public interface UpgradeHandlerAccessor {
    @Accessor("storageWrapper")
    IStorageWrapper sua$getStorageWrapper();
}
