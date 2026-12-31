package com.jheinz.tomyen.client.hogfire;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

import com.jheinz.tomyen.hogfire.AirForceRole;

/** Client render state for a Hogfire Air Force aircraft, capturing role, flight attitude, and weapon animations. */
public class AirForceRenderState extends LivingEntityRenderState {
	public AirForceRole role = AirForceRole.COW_BOMBER;
	public int gear;
	public boolean flying;
	public float pitch;
	public float bank;
	public boolean engineRunning;
	public boolean afterburner;
	public float throttle;
	public boolean gunMount;
	public boolean firing;
	public float gunSpin;
	public float barrelAngle;
	/** 0..1 fraction indicating how wide the Cow Bomber's belly bomb bay doors are currently swung open. */
	public float bombBayOpen;
}
