package com.shiledattack.client.handler;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.logging.LogUtils;
import com.shiledattack.ShiledAttackMod;
import com.shiledattack.combat.BowChargeProfiles;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 弓箭蓄力 HUD：与蓄力武器共用同一套准星两侧进度条。
 *
 * <p>不按物品类名硬编码，只有 {@code bow_profiles} 中配置过的物品才显示。
 * 进度使用 {@code getTicksUsingItem()}（有效累计 tick），拉弓速度属性已经反映在其中。</p>
 */
@Mod.EventBusSubscriber(modid = ShiledAttackMod.MODID, value = Dist.CLIENT)
public final class BowChargeHudRenderer {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Set<ResourceLocation> LOGGED_ACTIVE = ConcurrentHashMap.newKeySet();
    private static final Set<ResourceLocation> LOGGED_MISSING = ConcurrentHashMap.newKeySet();

    private BowChargeHudRenderer() {
    }

    @SubscribeEvent
    public static void onRenderOverlay(RenderGuiOverlayEvent.Post event) {
        if (!event.getOverlay().id().equals(VanillaGuiOverlay.CROSSHAIR.id())) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || player.isSpectator() || !player.isUsingItem()) {
            return;
        }

        ItemStack stack = player.getUseItem();
        ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
        boolean configured = BowChargeProfiles.isConfigured(stack, true);
        boolean longUseWeapon = isLongUseWeapon(stack);
        if (!configured && !longUseWeapon) {
            if (stack.getUseAnimation() == UseAnim.BOW && LOGGED_MISSING.add(itemId)) {
                LOGGER.warn("[shiledattack] Bow HUD has no profile for {}", itemId);
            }
            return;
        }

        float ratio;
        if (configured) {
            ratio = BowChargeProfiles.progress(stack, player.getTicksUsingItem(), true);
        } else {
            // 长按右键的特殊武器没有 bow_profiles：用物品自身的使用时长作为满蓄力阈值。
            int fullTicks = Math.max(1, Math.min(1200, stack.getUseDuration()));
            ratio = Math.max(0.0F, Math.min(1.0F,
                    (float) player.getTicksUsingItem() / (float) fullTicks));
        }
        if (configured && LOGGED_ACTIVE.add(itemId)) {
            LOGGER.info("[shiledattack] Bow HUD active for {} (full={})",
                    itemId, BowChargeProfiles.fullDrawTicks(stack, true));
        }
        GuiGraphics graphics = event.getGuiGraphics();
        int centreX = graphics.guiWidth() / 2;
        int centreY = graphics.guiHeight() / 2;
        ConeGauge.Geometry geometry = ConeGauge.fixedGeometry(
                ChargeBarRenderer.BOW_HALF_SPAN, ChargeBarRenderer.CROSSHAIR_REACH);

        RenderSystem.enableBlend();
        ChargeBarRenderer.drawBar(graphics, centreX, centreY, geometry, ratio, -1);
        ChargeBarRenderer.drawBar(graphics, centreX, centreY, geometry, ratio, 1);
        ChargeBarRenderer.drawBrackets(graphics, centreX, centreY, geometry.halfSpan());
        RenderSystem.disableBlend();
    }

    /**
     * 长按右键、且自身带攻击力的武器也显示同一套拉弓指示器。
     *
     * <p>排除食物、药水、盾牌、望远镜等与“蓄力攻击”无关的使用动作；
     * 弓/弩/长枪以及模组自定义的 BOW/SPEAR 动作都会显示。</p>
     */
    private static boolean isLongUseWeapon(ItemStack stack) {
        if (stack == null || stack.isEmpty() || stack.getUseDuration() <= 1) {
            return false;
        }
        if (!com.shiledattack.combat.WeaponEligibility.isWeapon(stack)) {
            return false;
        }
        UseAnim animation = stack.getUseAnimation();
        return animation != UseAnim.EAT
                && animation != UseAnim.DRINK
                && animation != UseAnim.BLOCK
                && animation != UseAnim.SPYGLASS;
    }
}
