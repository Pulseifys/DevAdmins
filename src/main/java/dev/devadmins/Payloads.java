package dev.devadmins;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public final class Payloads {
	/** Nightmare state: mode 0 = off, 1 = on. ticks = planned length of the nightmare. */
	public record NightmareState(int mode, int ticks) implements CustomPayload {
		public static final Id<NightmareState> ID = new Id<>(Identifier.of(DevAdmins.MOD_ID, "nightmare_state"));
		public static final PacketCodec<RegistryByteBuf, NightmareState> CODEC = PacketCodec.tuple(
			PacketCodecs.INTEGER, NightmareState::mode,
			PacketCodecs.INTEGER, NightmareState::ticks,
			NightmareState::new);

		@Override
		public Id<? extends CustomPayload> getId() {
			return ID;
		}
	}

	/** kind 0 = short glitch, 1 = texture wipe (missing-texture look), 2 = hard flash/jumpscare. */
	public record Glitch(int kind, int ticks) implements CustomPayload {
		public static final Id<Glitch> ID = new Id<>(Identifier.of(DevAdmins.MOD_ID, "glitch"));
		public static final PacketCodec<RegistryByteBuf, Glitch> CODEC = PacketCodec.tuple(
			PacketCodecs.INTEGER, Glitch::kind,
			PacketCodecs.INTEGER, Glitch::ticks,
			Glitch::new);

		@Override
		public Id<? extends CustomPayload> getId() {
			return ID;
		}
	}

	/** kind 0 = loud spike, 1 = scream phase begins, 2 = whispers, 3 = knocks. */
	public record Scare(int kind) implements CustomPayload {
		public static final Id<Scare> ID = new Id<>(Identifier.of(DevAdmins.MOD_ID, "scare"));
		public static final PacketCodec<RegistryByteBuf, Scare> CODEC = PacketCodec.tuple(
			PacketCodecs.INTEGER, Scare::kind,
			Scare::new);

		@Override
		public Id<? extends CustomPayload> getId() {
			return ID;
		}
	}

	public static void register() {
		PayloadTypeRegistry.playS2C().register(NightmareState.ID, NightmareState.CODEC);
		PayloadTypeRegistry.playS2C().register(Glitch.ID, Glitch.CODEC);
		PayloadTypeRegistry.playS2C().register(Scare.ID, Scare.CODEC);
	}

	private Payloads() {
	}
}
