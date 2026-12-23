package com.epicstudios.epiclauncher.client.rewind;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;

/** What the recording player did in one tick. The server never sends this back, so it is stored. */
public final class Sample {
	public static final int SPRINT = 1 << 7, GROUND = 1 << 8, FLYING = 1 << 9, USING = 1 << 10, USING_OFFHAND = 1 << 11,
		SWING = 1 << 12, SWING_OFFHAND = 1 << 13, ATTACK = 1 << 14, VEHICLE = 1 << 15;

	public double x, y, z;
	public float yaw, pitch, head, body;
	/** Bits 0 to 6: forward, back, left, right, jump, sneak, sprint keys. The rest are the constants above. */
	public int flags;
	public int slot, pose;
	/** Only with VEHICLE: where the vehicle the player steers is. */
	public int vehicle;
	public double vx, vy, vz;
	public float vyaw, vpitch;

	public boolean has(int flag) {
		return (flags & flag) != 0;
	}

	public void write(DataOutput o) throws IOException {
		o.writeShort(flags);
		o.writeByte(slot);
		o.writeByte(pose);
		o.writeDouble(x);
		o.writeDouble(y);
		o.writeDouble(z);
		o.writeFloat(yaw);
		o.writeFloat(pitch);
		o.writeFloat(head);
		o.writeFloat(body);
		if (has(VEHICLE)) {
			o.writeInt(vehicle);
			o.writeDouble(vx);
			o.writeDouble(vy);
			o.writeDouble(vz);
			o.writeFloat(vyaw);
			o.writeFloat(vpitch);
		}
	}

	static Sample read(DataInput in) throws IOException {
		Sample s = new Sample();
		s.flags = in.readUnsignedShort();
		s.slot = in.readUnsignedByte();
		s.pose = in.readUnsignedByte();
		s.x = in.readDouble();
		s.y = in.readDouble();
		s.z = in.readDouble();
		s.yaw = in.readFloat();
		s.pitch = in.readFloat();
		s.head = in.readFloat();
		s.body = in.readFloat();
		if (s.has(VEHICLE)) {
			s.vehicle = in.readInt();
			s.vx = in.readDouble();
			s.vy = in.readDouble();
			s.vz = in.readDouble();
			s.vyaw = in.readFloat();
			s.vpitch = in.readFloat();
		}
		return s;
	}
}
