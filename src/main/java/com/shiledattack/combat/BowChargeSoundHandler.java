package com.shiledattack.combat;

import com.mojang.logging.LogUtils;
import com.shiledattack.ShiledAttackMod;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 服务端满弓提示音。
 *
 * <p>只在服务端计时，客户端无法通过伪造进度提前触发；声音只发给拉弓的玩家，
 * 与旧 KubeJS 的 {@code minecraft:ui.button.click} 一致。</p>
 */
@Mod.EventBusSubscriber(modid = ShiledAttackMod.MODID)
public final class BowChargeSoundHandler {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Set<UUID> FULLY_DRAWN = ConcurrentHashMap.newKeySet();

    private BowChargeSoundHandler() {
    }

    @SubscribeEvent
    public static void onStart(LivingEntityUseItemEvent.Start event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            FULLY_DRAWN.remove(player.getUUID());
        }
    }

    /**
     * LOWEST：等其它模组的拉弓速度修正（例如 attributeslib / moreattribute）先改完 duration，
     * 再用最终的剩余时长判断是否满弓。
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onTick(LivingEntityUseItemEvent.Tick event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }

        ItemStack stack = event.getItem();
        int fullTicks = BowChargeProfiles.fullDrawTicks(stack, false);
        if (fullTicks <= 0) {
            FULLY_DRAWN.remove(player.getUUID());
            return;
        }

        // Tick 事件发生在本次 useItemRemaining 自减之前；+1 与客户端 getTicksUsingItem 对齐。
        int effectiveTicks = BowChargeProfiles.effectiveTicks(stack, event.getDuration()) + 1;
        if (effectiveTicks < fullTicks) {
            return;
        }

        if (FULLY_DRAWN.add(player.getUUID())) {
            LOGGER.info("[shiledattack] Full draw sound for {} using {}",
                    player.getGameProfile().getName(),
                    net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()));
            player.playNotifySound(SoundEvents.UI_BUTTON_CLICK.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
        }
    }

    @SubscribeEvent
    public static void onStop(LivingEntityUseItemEvent.Stop event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            FULLY_DRAWN.remove(player.getUUID());
        }
    }

    @SubscribeEvent
    public static void onFinish(LivingEntityUseItemEvent.Finish event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            FULLY_DRAWN.remove(player.getUUID());
        }
    }

    @SubscribeEvent
    public static void onLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        FULLY_DRAWN.remove(event.getEntity().getUUID());
    }
}
