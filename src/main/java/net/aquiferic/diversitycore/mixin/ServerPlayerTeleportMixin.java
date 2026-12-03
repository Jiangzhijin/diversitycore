package net.aquiferic.diversitycore.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.aquiferic.diversitycore.command.UtilityCommands;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.portal.TeleportTransition;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ServerPlayer.class)
abstract class ServerPlayerTeleportMixin {
    @WrapMethod(method = "teleport(Lnet/minecraft/world/level/portal/TeleportTransition;)Lnet/minecraft/server/level/ServerPlayer;")
    private ServerPlayer diversitycore$trackTeleport(TeleportTransition transition, Operation<ServerPlayer> original) {
        var player = (ServerPlayer) (Object) this;
        var dimension = player.level().dimension().identifier();
        var position = player.position();
        float yaw = player.getYRot();
        float pitch = player.getXRot();
        var result = original.call(transition);
        if (result != null) UtilityCommands.recordTeleport(result, dimension, position, yaw, pitch);
        return result;
    }
}
