package top.morenrx.sua.mixin.client.sophisticatedbackpacks;

import net.minecraft.world.level.block.entity.BlockEntity;
import net.p3pp3rf1y.sophisticatedbackpacks.client.KeybindHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import top.morenrx.sua.helper.client.NetworkKeybindHelper;

import java.util.Optional;
import java.util.function.Function;

@Mixin(value = KeybindHandler.class, remap = false)
public class MixinKeybindHandler {

    @Redirect(
            method = "sendInteractWithInventoryMessage",
            at = @At(value = "INVOKE", target = "Ljava/util/Optional;map(Ljava/util/function/Function;)Ljava/util/Optional;"),
            require = 0,
            expect = 0
    )
    private static Optional<?> onCheckItemHandlerCapability(Optional<?> instance, Function<Object, Object> mapper) {
        return instance.map(obj -> {
            Object result = mapper.apply(obj);
            if (obj instanceof BlockEntity te) {
                return Boolean.TRUE.equals(result) || NetworkKeybindHelper.isNetworkStorageBlock(te);
            }
            return result;
        });
    }
}
