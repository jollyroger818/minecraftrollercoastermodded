package com.jollyroger.darkride.block;

import com.jollyroger.darkride.ModBlockEntities;
import com.jollyroger.darkride.ride.Cmd;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public class SpeakerBlockEntity extends BlockEntity {
	public String sound = "minecraft:ambient.cave";
	public double volume = 1.0;
	public double pitch = 1.0;
	/** Seconds between plays. 0 = only on redstone pulse. */
	public double intervalSeconds = 0;
	/** Only players this close hear it (and only then does the loop run). */
	public int range = 16;
	private int timer;

	public SpeakerBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.SPEAKER, pos, state);
	}

	public void serverTick(ServerLevel level) {
		if (intervalSeconds <= 0) {
			return;
		}
		if (--timer > 0) {
			return;
		}
		timer = Math.max(1, (int) Math.round(intervalSeconds * 20));
		BlockPos p = getBlockPos();
		if (level.getNearestPlayer(p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, range, false) != null) {
			play(level);
		}
	}

	public void play(ServerLevel level) {
		if (sound.isEmpty()) {
			return;
		}
		BlockPos p = getBlockPos();
		String at = (p.getX() + 0.5) + " " + (p.getY() + 0.5) + " " + (p.getZ() + 0.5);
		Cmd.run(level, null, net.minecraft.world.phys.Vec3.atCenterOf(p), "playsound " + sound + " record @a[x=" + p.getX() + ",y=" + p.getY() + ",z=" + p.getZ()
				+ ",distance=.." + range + "] " + at + " " + volume + " " + pitch);
	}

	public void changed() {
		setChanged();
	}

	public String describe() {
		return "Speaker: " + sound + " volume " + TrackBlockEntity.fmt(volume) + " pitch " + TrackBlockEntity.fmt(pitch)
				+ ", range " + range + ", " + (intervalSeconds > 0 ? "loops every " + TrackBlockEntity.fmt(intervalSeconds) + "s" : "plays on redstone pulse");
	}

	@Override
	protected void saveAdditional(ValueOutput out) {
		super.saveAdditional(out);
		out.putString("sound", sound);
		out.putDouble("volume", volume);
		out.putDouble("pitch", pitch);
		out.putDouble("interval", intervalSeconds);
		out.putInt("range", range);
	}

	@Override
	protected void loadAdditional(ValueInput in) {
		super.loadAdditional(in);
		sound = in.getStringOr("sound", sound);
		volume = in.getDoubleOr("volume", volume);
		pitch = in.getDoubleOr("pitch", pitch);
		intervalSeconds = in.getDoubleOr("interval", intervalSeconds);
		range = in.getIntOr("range", range);
	}
}
