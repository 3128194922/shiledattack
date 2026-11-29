package com.shiledattack.combat;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.slf4j.Logger;

import java.util.HashMap;
import java.util.Map;

/**
 * 数据包监听：读取 {@code bow_profiles/<item>.json}。
 *
 * <p>客户端也注册一次，保证多人游戏时即使只安装了本 mod 的默认数据包，
 * 也能在本地计算 HUD 进度。</p>
 */
public class BowChargeProfileReloadListener extends SimpleJsonResourceReloadListener {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    public BowChargeProfileReloadListener() {
        super(GSON, BowChargeProfiles.DIRECTORY);
        LOGGER.info("[shiledattack] Bow profile reload listener constructed");
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> data, ResourceManager resourceManager,
                         ProfilerFiller profiler) {
        LOGGER.info("[shiledattack] Bow profile listener applying {} entries", data.size());
        BowChargeProfiles.acceptJson(data);
    }

    /**
     * 直接从服务端资源管理器扫描一次。
     *
     * <p>登录与 {@code /reload} 的同步点调用，避免依赖监听器执行时机。</p>
     */
    public static void reload(ResourceManager resourceManager) {
        Map<ResourceLocation, JsonElement> data = new HashMap<>();
        SimpleJsonResourceReloadListener.scanDirectory(
                resourceManager, BowChargeProfiles.DIRECTORY, GSON, data);
        LOGGER.info("[shiledattack] Bow profile manual scan found {} entries", data.size());
        BowChargeProfiles.acceptJson(data);
    }
}
