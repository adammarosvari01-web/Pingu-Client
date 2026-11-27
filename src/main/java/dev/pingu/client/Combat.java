package dev.pingu.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Combat helpers, written from scratch. By default they only run in a private singleplayer world;
 * confirming the HvH warning on the Multiplayer screen opts in for servers that permit cheating.
 */
public final class Combat {
	private static int clickTimer, totemTimer;

	private Combat() {}

	/** Set when you confirm the HvH warning shown when the Multiplayer screen opens (once per game launch). */
	static boolean mpAck = false;

	/**
	 * True in a private singleplayer world. On multiplayer it stays off until you confirm the HvH
	 * warning that appears when you open the Multiplayer screen.
	 */
	public static boolean allowed(Minecraft mc) {
		if (Config.ejected || mc.level == null) return false;
		if (mpAck) return true;
		if (!mc.hasSingleplayerServer()) return false;
		IntegratedServer s = mc.getSingleplayerServer();
		return s != null && !s.isPublished();
	}

	public static boolean on(Minecraft mc, String name) { return allowed(mc) && Modules.isOn(name); }

	/** Extra hit box size in blocks (used by the Entity mixin). */
	public static float hitBoxGrow() {
		Minecraft mc = Minecraft.getInstance();
		return on(mc, "Hit Boxes") ? Modules.slider("Hit Boxes", 0) : 0f;
	}

	private static boolean valid(Entity e, Player self) {
		return e != self && e instanceof LivingEntity le && le.isAlive() && !e.isSpectator() && (e instanceof Enemy || e instanceof Player);
	}

	static void tick(Minecraft mc) {
		LocalPlayer p = mc.player;
		if (p == null || mc.level == null || mc.gameMode == null || mc.screen != null || !allowed(mc)) return;
		if (clickTimer > 0) clickTimer--;
		if (totemTimer > 0) totemTimer--;

		boolean holding = mc.options.keyAttack.isDown();

		if (Modules.isOn("Aim Assist") && holding) aimAssist(mc, p);
		if (Modules.isOn("Trigger Bot")) triggerBot(mc, p);
		if (Modules.isOn("AutoClicker") && holding) autoClick(mc, p);
		if (Modules.isOn("Auto Totem")) autoTotem(mc, p);
	}

	// ---------------------------------------------------------------- modules

	private static void attack(Minecraft mc, LocalPlayer p, Entity e) {
		MultiPlayerGameMode gm = mc.gameMode;
		gm.attack(p, e);
		p.swing(InteractionHand.MAIN_HAND);
	}

	private static void triggerBot(Minecraft mc, LocalPlayer p) {
		if (mc.hitResult instanceof EntityHitResult hit && valid(hit.getEntity(), p) && p.getAttackStrengthScale(0.5f) >= 0.93f) {
			attack(mc, p, hit.getEntity());
		}
	}

	private static void autoClick(Minecraft mc, LocalPlayer p) {
		if (clickTimer > 0) return;
		if (mc.hitResult instanceof EntityHitResult hit && valid(hit.getEntity(), p)) {
			float cps = Math.max(1f, Modules.slider("AutoClicker", 0));
			clickTimer = Math.max(1, Math.round(20f / cps));
			attack(mc, p, hit.getEntity());
		}
	}

	/** Nudges the camera toward the closest valid target while the attack button is held. */
	private static void aimAssist(Minecraft mc, LocalPlayer p) {
		float range = Modules.slider("Aim Assist", 0);
		float smooth = Modules.slider("Aim Assist", 1);
		Vec3 eye = p.getEyePosition();
		List<Entity> list = mc.level.getEntities(p, p.getBoundingBox().inflate(range), e -> valid(e, p));
		Entity best = null;
		double bestAng = 55.0;
		for (Entity e : list) {
			Vec3 t = e.getBoundingBox().getCenter();
			double d = eye.distanceTo(t);
			if (d > range) continue;
			double dy = Mth.wrapDegrees(yawTo(eye, t) - p.getYRot());
			double dp = Mth.wrapDegrees(pitchTo(eye, t) - p.getXRot());
			double ang = Math.hypot(dy, dp);
			if (ang < bestAng) { bestAng = ang; best = e; }
		}
		if (best == null) return;
		Vec3 t = best.getBoundingBox().getCenter();
		float k = 1f / (1f + smooth);
		float ny = p.getYRot() + Mth.wrapDegrees(yawTo(eye, t) - p.getYRot()) * k;
		float np = Mth.clamp(p.getXRot() + Mth.wrapDegrees(pitchTo(eye, t) - p.getXRot()) * k, -90f, 90f);
		p.setYRot(ny);
		p.setXRot(np);
		p.yRotO = ny;
		p.xRotO = np;
	}

	private static float yawTo(Vec3 from, Vec3 to) {
		return (float) (Math.toDegrees(Math.atan2(to.z - from.z, to.x - from.x)) - 90.0);
	}

	private static float pitchTo(Vec3 from, Vec3 to) {
		double dx = to.x - from.x, dz = to.z - from.z;
		return (float) -Math.toDegrees(Math.atan2(to.y - from.y, Math.sqrt(dx * dx + dz * dz)));
	}

	/** Keeps a totem of undying in the off hand. */
	private static void autoTotem(Minecraft mc, LocalPlayer p) {
		if (totemTimer > 0 || p.getOffhandItem().is(Items.TOTEM_OF_UNDYING)) return;
		AbstractContainerMenu menu = p.inventoryMenu;
		for (int i = 9; i <= 44; i++) {
			if (menu.getSlot(i).getItem().is(Items.TOTEM_OF_UNDYING)) {
				mc.gameMode.handleInventoryMouseClick(menu.containerId, i, 40, ClickType.SWAP, p);
				totemTimer = Math.max(1, Math.round(Modules.slider("Auto Totem", 0)));
				return;
			}
		}
	}
}
