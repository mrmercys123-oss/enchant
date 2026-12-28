package com.example.gojo.net;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Клиент -> сервер: 0 переключить, 1 использовать, 2 Infinity, 3 Six Eyes */
public record ActionPayload(int action) implements CustomPayload {
    public static final Id<ActionPayload> ID = new Id<>(Identifier.of("gojo", "action"));
    public static final PacketCodec<RegistryByteBuf, ActionPayload> CODEC =
            PacketCodec.tuple(PacketCodecs.VAR_INT, ActionPayload::action, ActionPayload::new);

    @Override
    public Id<? extends CustomPayload> getId() { return ID; }
}
