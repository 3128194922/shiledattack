package com.shiledattack.network;

import com.shiledattack.ShiledAttackMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public class ParryNetwork {
    /** 新增弓蓄力配置同步包后提升协议版本，避免旧客户端静默丢包。 */
    private static final String VERSION = "3";

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            ResourceLocation.fromNamespaceAndPath(ShiledAttackMod.MODID, "parry"),
            () -> VERSION, VERSION::equals, VERSION::equals);

    public static void register() {
        CHANNEL.registerMessage(0, ParryCooldownMessage.class,
                ParryCooldownMessage::encode,
                ParryCooldownMessage::new,
                ParryCooldownMessage::handle);
        CHANNEL.registerMessage(1, CameraShakeMessage.class,
                CameraShakeMessage::encode,
                CameraShakeMessage::new,
                CameraShakeMessage::handle);
        CHANNEL.registerMessage(2, ChargeStartMessage.class,
                ChargeStartMessage::encode,
                ChargeStartMessage::new,
                ChargeStartMessage::handle);
        CHANNEL.registerMessage(3, ChargeReleaseMessage.class,
                ChargeReleaseMessage::encode,
                ChargeReleaseMessage::new,
                ChargeReleaseMessage::handle);
        CHANNEL.registerMessage(4, ChargeCancelMessage.class,
                ChargeCancelMessage::encode,
                ChargeCancelMessage::new,
                ChargeCancelMessage::handle);
        CHANNEL.registerMessage(5, ChargeProfileSyncMessage.class,
                ChargeProfileSyncMessage::encode,
                ChargeProfileSyncMessage::new,
                ChargeProfileSyncMessage::handle);
        CHANNEL.registerMessage(6, OffhandSwingMessage.class,
                OffhandSwingMessage::encode,
                OffhandSwingMessage::new,
                OffhandSwingMessage::handle);
        CHANNEL.registerMessage(7, BowProfileSyncMessage.class,
                BowProfileSyncMessage::encode,
                BowProfileSyncMessage::new,
                BowProfileSyncMessage::handle);
    }

    public static void sendCooldown(ServerPlayer player, int remainingTicks) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new ParryCooldownMessage(remainingTicks));
    }

    public static void sendShake(ServerPlayer player, CameraShakeMessage message) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), message);
    }

    public static void sendChargeStart() {
        CHANNEL.sendToServer(new ChargeStartMessage());
    }

    public static void sendChargeRelease(int targetId, int heldTicks) {
        CHANNEL.sendToServer(new ChargeReleaseMessage(targetId, heldTicks));
    }

    public static void sendChargeCancel() {
        CHANNEL.sendToServer(new ChargeCancelMessage());
    }

    /** 把服务端解析出的逐武器档案推送给单个玩家。 */
    public static void sendProfiles(ServerPlayer player) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new ChargeProfileSyncMessage(
                        com.shiledattack.combat.ChargeProfiles.exportConfigured()));
    }

    /** 把服务端解析出的弓箭满蓄力阈值推送给单个玩家。 */
    public static void sendBowProfiles(ServerPlayer player) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new BowProfileSyncMessage(
                        com.shiledattack.combat.BowChargeProfiles.exportConfigured()));
    }

    @Mod.EventBusSubscriber(modid = ShiledAttackMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static class Register {
        @SubscribeEvent
        public static void onCommonSetup(FMLCommonSetupEvent event) {
            event.enqueueWork(ParryNetwork::register);
        }
    }
}
