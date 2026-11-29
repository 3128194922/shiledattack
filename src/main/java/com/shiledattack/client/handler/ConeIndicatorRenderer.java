package com.shiledattack.client.handler;

import com.mojang.blaze3d.systems.RenderSystem;
import com.shiledattack.Config;
import com.shiledattack.ShiledAttackMod;
import com.shiledattack.combat.ReachProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import com.shiledattack.combat.WeaponEligibility;

/**
 * 准星处的锥形范围指示器，样式移植自 {@code cortes-combat-rainbow}。
 *
 * <p>由两部分组成：</p>
 * <ul>
 *   <li><b>括号</b>：落在锥体水平半角投影出的屏幕边缘，直观显示攻击宽度；</li>
 *   <li><b>渐变条</b>：从准星向括号延伸，表示当前蓄力进度；攻击间隔仍由原版准星指示条显示。</li>
 * </ul>
 *
 * <p>只在主手持有带攻击力的物品且锥形攻击开启时显示，避免空手或持方块时也画。</p>
 */
@Mod.EventBusSubscriber(modid = ShiledAttackMod.MODID, value = Dist.CLIENT)
public final class ConeIndicatorRenderer {

    private ConeIndicatorRenderer() {
    }

    @SubscribeEvent
    public static void onRenderOverlay(RenderGuiOverlayEvent.Post event) {
        if (!event.getOverlay().id().equals(VanillaGuiOverlay.CROSSHAIR.id())) return;
        if (!Config.coneAttackEnabled) return;

        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || player.isSpectator()) return;
        if (!holdsWeapon(player)) return;

        ReachProfile reach = Config.coneProfile(player);
        if (reach.isNone()) return;

        GuiGraphics graphics = event.getGuiGraphics();
        int centreX = graphics.guiWidth() / 2;
        int centreY = graphics.guiHeight() / 2;
        double fov = minecraft.options.fov().get();

        ConeGauge.Geometry geometry = ConeGauge.geometry(
                reach.horizontalAngle(), graphics.guiWidth(), graphics.guiHeight(),
                fov, ChargeBarRenderer.CROSSHAIR_REACH);

        // 两侧进度条显示蓄力进度；攻击间隔仍由原版准星指示条负责。
        // 未蓄力时长度为 0，只保留括号显示锥形范围。
        float ratio = ChargeInputHandler.isCharging()
                ? Math.max(0.0F, Math.min(1.0F, ChargeInputHandler.chargeRatio()))
                : 0.0F;

        RenderSystem.enableBlend();
        ChargeBarRenderer.drawBar(graphics, centreX, centreY, geometry, ratio, -1);
        ChargeBarRenderer.drawBar(graphics, centreX, centreY, geometry, ratio, 1);
        ChargeBarRenderer.drawBrackets(graphics, centreX, centreY, geometry.halfSpan());
        RenderSystem.disableBlend();
    }

    /** 主手是否是一件有攻击力的武器。 */
    private static boolean holdsWeapon(LocalPlayer player) {
        ItemStack stack = player.getMainHandItem();
        // 只看物品自身的主手攻击力修正，避免饰品/套装把火把、方块也点亮。
        return WeaponEligibility.isWeapon(stack);
    }

}
