package dev.stormheart;

import java.util.function.Consumer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** A single visual cue per strike or wave. Clients generate the geometry locally. */
public record StormSignal(Kind kind, int owner, Vec3 from, Vec3 to, int phase, int seed)
        implements CustomPacketPayload {
    public enum Kind { ARC, ECHO, LAUNCH, VORTEX }
    public static final Type<StormSignal> TYPE = new Type<>(Stormheart.id("effect"));
    public static final StreamCodec<FriendlyByteBuf, StormSignal> CODEC =
            CustomPacketPayload.codec(StormSignal::write, StormSignal::new);
    public static Consumer<StormSignal> receive = cue -> {};

    private StormSignal(FriendlyByteBuf buf) {
        this(buf.readEnum(Kind.class), buf.readVarInt(), buf.readVec3(), buf.readVec3(),
                buf.readVarInt(), buf.readInt());
    }

    private void write(FriendlyByteBuf buf) {
        buf.writeEnum(kind);
        buf.writeVarInt(owner);
        buf.writeVec3(from);
        buf.writeVec3(to);
        buf.writeVarInt(phase);
        buf.writeInt(seed);
    }

    @Override
    public Type<StormSignal> type() { return TYPE; }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, CODEC, (cue, context) -> receive.accept(cue));
    }

    static void send(ServerPlayer caster, Kind kind, Vec3 from, Vec3 to, int phase) {
        StormSignal cue = new StormSignal(kind, caster.getId(), from, to, phase, caster.getRandom().nextInt());
        for (ServerPlayer viewer : caster.serverLevel().players()) {
            if (viewer.distanceToSqr(caster) < 72 * 72 && viewer.connection != null
                    && viewer.connection.hasChannel(TYPE)) PacketDistributor.sendToPlayer(viewer, cue);
        }
    }
}
