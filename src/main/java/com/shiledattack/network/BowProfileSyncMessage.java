package com.shiledattack.network;

import com.shiledattack.combat.BowChargeProfiles;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * 服务端 -> 客户端：同步弓箭满蓄力阈值。
 *
 * <p>{@code bow_profiles} 位于 {@code data/}，客户端资源管理器读不到；
 * 由服务端在登录与 {@code /reload} 后推送权威结果。</p>
 */
public class BowProfileSyncMessage {

    private final Map<ResourceLocation, Integer> profiles;

    public BowProfileSyncMessage(Map<ResourceLocation, Integer> profiles) {
        this.profiles = profiles;
    }

    public BowProfileSyncMessage(FriendlyByteBuf buf) {
        int size = buf.readVarInt();
        Map<ResourceLocation, Integer> map = new HashMap<>();
        for (int i = 0; i < size; i++) {
            ResourceLocation id = buf.readResourceLocation();
            int fullDrawTicks = buf.readVarInt();
            map.put(id, fullDrawTicks);
        }
        this.profiles = map;
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(profiles.size());
        for (Map.Entry<ResourceLocation, Integer> entry : profiles.entrySet()) {
            buf.writeResourceLocation(entry.getKey());
            buf.writeVarInt(entry.getValue());
        }
    }

    public static void handle(BowProfileSyncMessage msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> BowChargeProfiles.acceptSynced(msg.profiles));
        ctx.get().setPacketHandled(true);
    }
}
