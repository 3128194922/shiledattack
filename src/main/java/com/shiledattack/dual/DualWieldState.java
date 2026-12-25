package com.shiledattack.dual;

/**
 * 服务端瞬态状态：仅在副手追击执行期间生效。
 *
 * <p>{@code begin/end} 成对包裹一次 {@code Player#attack} 调用，
 * 副手追击会在这个窗口内真实交换主副手物品，让原版和模组武器都拿到
 * 正确的“当前主手”上下文；{@code PlayerMixin} 同时固定本次攻击的冷却比例。</p>
 */
public final class DualWieldState {

    private static boolean inProgress = false;
    private static float attackStrengthScale = 1.0F;

    private DualWieldState() {
    }

    public static boolean isOffhandAttackInProgress() {
        return inProgress;
    }

    /**
     * 副手追击沿用主手那一击的攻击冷却倍率。
     *
     * <p>延迟若干 tick 后冷却已经推进，直接让原版重新取比例会把伤害压到两成多；
     * 但若一律按满蓄力，快速连点又会变成无代价的双倍伤害。
     * 因此在主手命中时记录比例，副手这一击复用同一比例。</p>
     */
    public static float getAttackStrengthScale() {
        return attackStrengthScale;
    }

    public static void begin(float strengthScale) {
        attackStrengthScale = strengthScale;
        inProgress = true;
    }

    public static void end() {
        attackStrengthScale = 1.0F;
        inProgress = false;
    }
}
