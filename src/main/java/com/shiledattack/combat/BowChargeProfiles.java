package com.shiledattack.combat;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 弓箭满蓄力阈值的数据包入口。
 *
 * <p>文件路径必须是 {@code data/<物品命名空间>/bow_profiles/<物品路径>.json}，
 * 这样监听器读出的 key 就恰好是物品 ID。例如：</p>
 *
 * <pre>data/minecraft/bow_profiles/bow.json</pre>
 *
 * <p>内容只描述满弓所需的有效 tick；拉弓速度属性通过改变有效 tick 的累计速度生效，
 * 不需要在这里重复乘速度倍率。</p>
 */
public final class BowChargeProfiles {

    private static final Logger LOGGER = LogUtils.getLogger();
    public static final String DIRECTORY = "bow_profiles";
    public static final int MIN_FULL_DRAW_TICKS = 1;
    public static final int MAX_FULL_DRAW_TICKS = 1200;

    private static final Map<ResourceLocation, Integer> SERVER_JSON = new ConcurrentHashMap<>();
    /** 服务端同步给客户端的权威配置。 */
    private static final Map<ResourceLocation, Integer> CLIENT_SYNCED = new ConcurrentHashMap<>();

    private BowChargeProfiles() {
    }

    /** 服务端数据包重载：整体替换当前配置。 */
    public static void acceptJson(Map<ResourceLocation, JsonElement> data) {
        Map<ResourceLocation, Integer> parsed = new HashMap<>();
        for (Map.Entry<ResourceLocation, JsonElement> entry : data.entrySet()) {
            if (!entry.getValue().isJsonObject()) {
                continue;
            }
            try {
                JsonObject json = entry.getValue().getAsJsonObject();
                if (!json.has("full_draw_ticks")) {
                    continue;
                }
                int ticks = json.get("full_draw_ticks").getAsInt();
                if (ticks < MIN_FULL_DRAW_TICKS || ticks > MAX_FULL_DRAW_TICKS) {
                    continue;
                }
                parsed.put(stripDirectory(entry.getKey()), ticks);
            } catch (RuntimeException ignored) {
                // 单个损坏的配置不应让整个数据包重载失败。
            }
        }
        SERVER_JSON.clear();
        SERVER_JSON.putAll(parsed);
        LOGGER.info("[shiledattack] Loaded {} bow profiles: {}", SERVER_JSON.size(), SERVER_JSON.keySet());
    }

    /** 客户端接收服务端同步：整体替换权威配置。 */
    public static void acceptSynced(Map<ResourceLocation, Integer> data) {
        CLIENT_SYNCED.clear();
        if (data != null) {
            CLIENT_SYNCED.putAll(data);
        }
        LOGGER.info("[shiledattack] Client received {} bow profiles: {}",
                CLIENT_SYNCED.size(), CLIENT_SYNCED.keySet());
    }

    /** 当前服务端配置，供登录与 {@code /reload} 后同步给客户端。 */
    public static Map<ResourceLocation, Integer> exportConfigured() {
        return new HashMap<>(SERVER_JSON);
    }

    /** 监听器给的 key 可能带 {@code bow_profiles/} 前缀，统一去掉。 */
    private static ResourceLocation stripDirectory(ResourceLocation id) {
        String path = id.getPath();
        String prefix = DIRECTORY + "/";
        if (path.startsWith(prefix)) {
            return ResourceLocation.fromNamespaceAndPath(id.getNamespace(),
                    path.substring(prefix.length()));
        }
        return id;
    }

    /**
     * 已配置的满弓有效 tick。
     *
     * @return 没有配置时返回 {@code 0}，调用方应视为“不处理该物品”
     */
    public static int fullDrawTicks(ItemStack stack, boolean clientSide) {
        if (stack == null || stack.isEmpty()) {
            return 0;
        }
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        Map<ResourceLocation, Integer> source = clientSide ? CLIENT_SYNCED : SERVER_JSON;
        Integer ticks = source.get(id);
        return ticks == null ? 0 : ticks;
    }

    public static boolean isConfigured(ItemStack stack, boolean clientSide) {
        return fullDrawTicks(stack, clientSide) > 0;
    }

    /** 0..1 的线性蓄力进度；未配置物品返回 0。 */
    public static float progress(ItemStack stack, int effectiveTicks, boolean clientSide) {
        int fullTicks = fullDrawTicks(stack, clientSide);
        if (fullTicks <= 0) {
            return 0.0F;
        }
        return Math.max(0.0F, Math.min(1.0F, (float) effectiveTicks / (float) fullTicks));
    }

    /** 有效 tick 是“总使用时长 - 当前剩余时长”。 */
    public static int effectiveTicks(ItemStack stack, int remainingTicks) {
        if (stack == null || stack.isEmpty()) {
            return 0;
        }
        return Math.max(0, stack.getUseDuration() - remainingTicks);
    }
}
