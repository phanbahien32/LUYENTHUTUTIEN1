package vn.luyenthu.mixin;

import net.minecraft.entity.mob.CreeperEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vn.luyenthu.PetLogic;

/** Creeper đã thu phục thì không nổ. */
@Mixin(CreeperEntity.class)
public class CreeperEntityMixin {
    @Inject(method = "explode", at = @At("HEAD"), cancellable = true)
    private void luyenthu$explode(CallbackInfo ci) {
        if (PetLogic.isPet((CreeperEntity) (Object) this)) ci.cancel();
    }
}
