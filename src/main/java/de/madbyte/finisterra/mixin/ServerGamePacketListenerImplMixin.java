package de.madbyte.finisterra.mixin;

import de.madbyte.finisterra.wrap.WorldWrap;

import net.minecraft.network.protocol.game.ClientboundMoveVehiclePacket;
import net.minecraft.network.protocol.game.ServerboundMoveVehiclePacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Rejects a client's vehicle move across the seam, which can still arrive from the old side right after a wrap. */
@Mixin(ServerGamePacketListenerImpl.class)
abstract class ServerGamePacketListenerImplMixin {
	@Shadow
	public ServerPlayer player;

	@Inject(method = "handleMoveVehicle", at = @At(value = "INVOKE", target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/server/level/ServerLevel;)V", shift = At.Shift.AFTER), cancellable = true)
	private void finisterra$rejectMoveAcrossSeam(ServerboundMoveVehiclePacket packet, CallbackInfo ci) {
		Entity vehicle = player.getRootVehicle();
		//? if >=26.1 {
		Vec3 target = packet.movingTo().position();
		//?} else
		/*Vec3 target = new Vec3(packet.getX(), packet.getY(), packet.getZ());*/
		if (vehicle != player && WorldWrap.isMoveAcrossSeam((ServerLevel) player.level(), vehicle.getX(), vehicle.getZ(), target.x, target.z)) {
			//? if >=26.1 {
			player.connection.send(ClientboundMoveVehiclePacket.fromEntity(vehicle));
			//?} else
			/*player.connection.send(new ClientboundMoveVehiclePacket(vehicle));*/
			ci.cancel();
		}
	}
}
