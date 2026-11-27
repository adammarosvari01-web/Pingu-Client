package dev.pingu.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;

/**
 * A soft, round, slightly glowing snowflake that falls slowly and wobbles in the wind, then settles and melts away.
 * Not a vanilla particle type: it is created directly and handed to the particle engine.
 */
final class SoftSnowParticle extends SingleQuadParticle {
	private final float phase;
	private final float maxAlpha;
	private final double fall;
	private final double windX, windZ;
	private boolean settled;

	SoftSnowParticle(ClientLevel lv, double x, double y, double z, TextureAtlasSprite sprite, float size, double fall, double windX, double windZ, int life) {
		super(lv, x, y, z, sprite);
		this.hasPhysics = false;
		this.gravity = 0f;
		this.quadSize = size;
		this.lifetime = life;
		this.fall = fall;
		this.windX = windX;
		this.windZ = windZ;
		this.phase = random.nextFloat() * 6.2832f;
		this.maxAlpha = 0.55f + random.nextFloat() * 0.40f;
		this.alpha = 0f;
		this.rCol = 0.95f; this.gCol = 0.97f; this.bCol = 1.0f;
	}

	@Override
	public void tick() {
		xo = x; yo = y; zo = z;
		if (age++ >= lifetime) { remove(); return; }

		if (!settled) {
			float t = age * 0.07f + phase;
			double wx = windX + Math.sin(t) * 0.006 + Math.sin(t * 0.37f + phase * 2f) * 0.004;
			double wz = windZ + Math.cos(t * 0.9f) * 0.006 + Math.cos(t * 0.41f + phase) * 0.004;
			double wy = fall + Math.sin(t * 1.3f) * 0.004;
			x += wx; y += wy; z += wz;
			setPos(x, y, z);
			if (age % 3 == 0 && !level.getBlockState(BlockPos.containing(x, y - 0.04, z)).isAir()) {
				settled = true;
				lifetime = Math.min(lifetime, age + 14);
			}
		}
		float in = Math.min(1f, age / 14f);
		float out = Math.min(1f, (lifetime - age) / 18f);
		this.alpha = maxAlpha * in * out;
	}

	@Override
	public SingleQuadParticle.Layer getLayer() { return SingleQuadParticle.Layer.TRANSLUCENT; }

	/** Keep flakes visible at night. */
	@Override
	protected int getLightColor(float partialTick) {
		int l = super.getLightColor(partialTick);
		int sky = Math.max((l >> 20) & 15, 11), blk = Math.max((l >> 4) & 15, 9);
		return (sky << 20) | (blk << 4);
	}
}
