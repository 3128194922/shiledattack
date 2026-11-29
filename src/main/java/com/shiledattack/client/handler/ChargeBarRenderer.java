package com.shiledattack.client.handler;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;

import java.util.List;

/**
 * 蓄力武器与弓箭共用的准星两侧进度条绘制。
 *
 * <p>进度条从准星向外延伸，靠近准星一端透明，靠近外端逐渐显现；
 * 填充比例只由传入的 0..1 决定，不关心当前是近战蓄力还是拉弓。</p>
 */
public final class ChargeBarRenderer {

    /** 指示器颜色（24 位 RGB）。 */
    public static final int RGB = 0xFFFFFF;
    /** 准星静止时的半高，用于让进度条从准星外开始。 */
    public static final int CROSSHAIR_REACH = 7;
    /** 弓箭没有锥形范围时使用的固定半跨度。 */
    public static final int BOW_HALF_SPAN = 52;

    private ChargeBarRenderer() {
    }

    /** 在准星左右各画一条相同的进度条。 */
    public static void drawSymmetric(GuiGraphics graphics, int centreX, int centreY,
                                     ConeGauge.Geometry geometry, float ratio) {
        RenderSystem.enableBlend();
        drawBar(graphics, centreX, centreY, geometry, ratio, -1);
        drawBar(graphics, centreX, centreY, geometry, ratio, 1);
        RenderSystem.disableBlend();
    }

    /**
     * 画单侧进度条。
     *
     * @param side -1 表示左侧，1 表示右侧
     */
    public static void drawBar(GuiGraphics graphics, int centreX, int centreY,
                               ConeGauge.Geometry geometry, float ratio, int side) {
        int length = geometry.barLength();
        if (length <= 0) {
            return;
        }
        int filled = Math.round(length * ratio);
        int y = centreY - ConeGauge.BAR_THICKNESS / 2;
        int originX = centreX + side * (geometry.barOuter() + 1);

        for (int i = 0; i < length; i++) {
            int alpha = ConeGauge.barAlpha(i, length, filled);
            if (alpha <= 0) {
                continue;
            }
            int x = originX + side * i;
            graphics.fill(x, y, x + 1, y + ConeGauge.BAR_THICKNESS, (alpha << 24) | RGB);
        }
    }

    /** 绘制与锥形指示器相同的左右括号，用作进度条外框。 */
    public static void drawBrackets(GuiGraphics graphics, int centreX, int centreY, int halfSpan) {
        List<ConeBracketMask.Run> runs = ConeBracketMask.runs();
        ConeBracketMask.Anchors anchors = ConeBracketMask.anchors();
        if (runs.isEmpty() || anchors.left() == ConeBracketMask.NO_INK) {
            return;
        }

        int spriteHeight = ConeBracketMask.height();
        int y0 = centreY - spriteHeight / 2;
        int leftBase = centreX - halfSpan - anchors.left();
        int rightBase = centreX + halfSpan - anchors.right();
        float presence = ConeGauge.BRACKET_ALPHA;

        for (ConeBracketMask.Run run : runs) {
            int y = y0 + run.y();
            int leftX = leftBase + run.leftX();
            int rightX = rightBase + run.rightX();
            float shape = ConeBracketMask.normalised(run.alpha());
            int colour = pack(shape, presence);
            graphics.fill(leftX, y, leftX + run.width(), y + 1, colour);
            graphics.fill(rightX, y, rightX + run.width(), y + 1, colour);
        }
    }

    private static int pack(float normalisedAlpha, float presence) {
        int a = Math.round(normalisedAlpha * presence * 255.0F);
        a = Math.max(0, Math.min(255, a));
        return (a << 24) | RGB;
    }
}
