package com.shiledattack.combat;

import com.mojang.logging.LogUtils;
import com.shiledattack.ShiledAttackMod;
import com.shiledattack.network.ParryNetwork;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.server.ServerLifecycleHooks;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.event.OnDatapackSyncEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

/** 注册弓箭数据包监听器。 */
public final class BowChargeProfileEvents {

    private static final Logger LOGGER = LogUtils.getLogger();

    private BowChargeProfileEvents() {
    }

    /** 服务端数据包：进入世界与 {@code /reload} 时加载。 */
    @Mod.EventBusSubscriber(modid = ShiledAttackMod.MODID)
    public static final class Server {
        private Server() {
        }

        @SubscribeEvent
        public static void onAddReloadListener(AddReloadListenerEvent event) {
            LOGGER.info("[shiledattack] Registering bow profile reload listener");
            event.addListener(new BowChargeProfileReloadListener());
        }

        /** 登录与 {@code /reload} 后把服务端解析结果同步给客户端 HUD。 */
        @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.LOWEST)
        public static void onDatapackSync(OnDatapackSyncEvent event) {
            MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
            if (server == null && event.getPlayer() != null) {
                server = event.getPlayer().server;
            }
            if (server == null) {
                server = event.getPlayers().stream().findFirst().map(player -> player.server).orElse(null);
            }
            if (server != null) {
                BowChargeProfileReloadListener.reload(server.getResourceManager());
            } else {
                LOGGER.warn("[shiledattack] Bow profile sync had no server instance");
            }
            if (event.getPlayer() != null) {
                ParryNetwork.sendBowProfiles(event.getPlayer());
                return;
            }
            for (ServerPlayer player : event.getPlayers()) {
                ParryNetwork.sendBowProfiles(player);
            }
        }

        /** 单机登录路径不保证触发 OnDatapackSyncEvent，登录时直接扫描并发送。 */
        @SubscribeEvent
        public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
            if (!(event.getEntity() instanceof ServerPlayer player)) {
                return;
            }
            LOGGER.info("[shiledattack] Player logged in, loading and syncing bow profiles");
            BowChargeProfileReloadListener.reload(player.server.getResourceManager());
            ParryNetwork.sendBowProfiles(player);
        }
    }
}
