package com.example.gojo.net;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Сервер -> клиент. flags: 1 силы, 2 Infinity, 4 Six Eyes */
public record StatePayload(int flags, int selected, int cooldown) implements CustomPayload {
    public static final Id<StatePayload> ID = new Id<>(Identifier.of("gojo", "state"));
    public static final PacketCodec<RegistryByteBuf, StatePayload> CODEC = PacketCodec.tuple(
            PacketCodecs.VAR_INT, StatePayload::flags,
            PacketCodecs.VAR_INT, StatePayload::selected,
            PacketCodecs.VAR_INT, StatePayload::cooldown,
            StatePayload::new);

    @Override
    public Id<? extends CustomPayload> getId() { return ID; }
}
