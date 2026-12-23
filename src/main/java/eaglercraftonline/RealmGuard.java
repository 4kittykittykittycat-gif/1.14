package eaglercraftonline;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.lax1dude.eaglercraft.EaglercraftUUID;

import net.lax1dude.eaglercraft.crypto.SHA256Digest;
import net.lax1dude.eaglercraft.sp.SingleplayerServerController;
import net.lax1dude.eaglercraft.sp.server.socket.IntegratedServerPlayerNetworkManager;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.network.play.ServerPlayNetHandler;
import net.minecraft.network.play.server.STitlePacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.dimension.DimensionType;
import net.minecraft.world.server.ServerWorld;
import net.minecraft.world.storage.WorldSavedData;

/**
 * Eaglercraft Online Realms secure mode (runs in the integrated server). Guests must /register once and
 * /login every time they join. Only salted, stretched hashes are kept, inside the world's own save, so
 * accounts survive closing and reopening the realm. Login commands are handled here and never reach chat,
 * command handling or logs. The host plays from this browser and never needs (or can be targeted by) a login.
 */
public final class RealmGuard {
	private RealmGuard() {
	}

	private static final String DATA = "eaglercraftonline_realm_accounts";
	private static final int ITERATIONS = 20000;
	private static final int LOGIN_SECONDS = 90;
	private static final int MAX_TRIES = 3;

	private static boolean secure = false;
	private static final Set<EaglercraftUUID> authed = new HashSet<>();
	private static final Map<EaglercraftUUID, Waiting> waiting = new HashMap<>();
	private static final java.util.Random random = new java.util.Random();

	private static final class Waiting {
		final double x, y, z;
		final float yaw, pitch;
		int ticks = 0, tries = 0, lastHold = -100;

		Waiting(ServerPlayerEntity p) {
			x = p.posX;
			y = p.posY;
			z = p.posZ;
			yaw = p.rotationYaw;
			pitch = p.rotationPitch;
		}
	}

	/** Saved with the world: lower-case name -> "salt:hash" (hex). */
	public static final class Accounts extends WorldSavedData {
		final Map<String, String> entries = new HashMap<>();
		final Set<String> banned = new java.util.TreeSet<>();

		public Accounts() {
			super(DATA);
		}

		public void read(CompoundNBT nbt) {
			entries.clear();
			CompoundNBT a = nbt.getCompound("accounts");
			for (String k : a.keySet()) entries.put(k, a.getString(k));
			banned.clear();
			CompoundNBT b = nbt.getCompound("banned");
			for (String k : b.keySet()) banned.add(k);
		}

		public CompoundNBT write(CompoundNBT nbt) {
			CompoundNBT a = new CompoundNBT();
			for (Map.Entry<String, String> e : entries.entrySet()) a.putString(e.getKey(), e.getValue());
			nbt.put("accounts", a);
			CompoundNBT b = new CompoundNBT();
			for (String k : banned) b.putBoolean(k, true);
			nbt.put("banned", b);
			return nbt;
		}
	}

	/** The text the host's game reads (and hides) to fill its Banned list. */
	public static final String BAN_LIST_MARKER = "\u00a7r\u00a70\u00a7r[eo-realm-bans]";
	private static boolean open = false;

	public static void setSecure(boolean on) {
		setOpen(true, on);
	}

	public static void setOpen(boolean isOpen, boolean on) {
		open = isOpen;
		secure = isOpen && on;
		if (!on) {
			authed.clear();
			waiting.clear();
		}
	}

	private static Accounts accounts(MinecraftServer server) {
		ServerWorld w = server.getWorld(DimensionType.OVERWORLD);
		return w.getSavedData().getOrCreate(Accounts::new, DATA);
	}

	/** Refusal message for a banned name joining from outside, or null. */
	public static String banMessage(MinecraftServer server, String name) {
		if (name == null) return null;
		try {
			if (accounts(server).banned.contains(name.toLowerCase())) return "You're banned from this realm.";
		} catch (Throwable t) {
		}
		return null;
	}

	/** A player who joined from somewhere else (Realms or LAN), not the host playing in this browser. */
	public static boolean isGuest(ServerPlayerEntity p) {
		if (p == null || p.connection == null) return false;
		if (!(p.connection.netManager instanceof IntegratedServerPlayerNetworkManager)) return false;
		return !SingleplayerServerController.PLAYER_CHANNEL.equals(((IntegratedServerPlayerNetworkManager) p.connection.netManager).playerChannel);
	}

	public static boolean blocked(ServerPlayerEntity p) {
		return secure && isGuest(p) && !authed.contains(p.getUniqueID());
	}

	private static void say(ServerPlayerEntity p, String msg, TextFormatting color) {
		p.sendMessage(new StringTextComponent(msg).applyTextStyle(color));
	}

	private static boolean registered(ServerPlayerEntity p) {
		return accounts(p.server).entries.containsKey(p.getGameProfile().getName().toLowerCase());
	}

	private static void prompt(ServerPlayerEntity p) {
		if (registered(p)) {
			say(p, "This realm is in secure mode. Log in with /login <password>", TextFormatting.GOLD);
		} else {
			say(p, "This realm is in secure mode. Make an account with /register <password> <password>", TextFormatting.GOLD);
		}
	}

	public static void joined(ServerPlayerEntity p) {
		if (!blocked(p)) return;
		waiting.put(p.getUniqueID(), new Waiting(p));
		p.setInvulnerable(true);
		p.connection.sendPacket(new STitlePacket(STitlePacket.Type.TIMES, null, 10, 70, 20));
		p.connection.sendPacket(new STitlePacket(STitlePacket.Type.TITLE, new StringTextComponent("Secure realm").applyTextStyle(TextFormatting.GOLD)));
		p.connection.sendPacket(new STitlePacket(STitlePacket.Type.SUBTITLE,
				new StringTextComponent(registered(p) ? "/login <password>" : "/register <password> <password>")));
		prompt(p);
	}

	public static void left(ServerPlayerEntity p) {
		if (p == null) return;
		if (waiting.remove(p.getUniqueID()) != null) p.setInvulnerable(false); // never saved invulnerable
		authed.remove(p.getUniqueID());
	}

	/** Every server tick for each player: keep a guest who hasn't logged in still, remind them, time out. */
	public static void tick(ServerPlayNetHandler h) {
		ServerPlayerEntity p = h.player;
		if (!blocked(p)) return;
		Waiting w = waiting.get(p.getUniqueID());
		if (w == null) {
			joined(p);
			return;
		}
		++w.ticks;
		if (w.ticks % 200 == 0) prompt(p);
		if (w.ticks > LOGIN_SECONDS * 20) h.disconnect(new StringTextComponent("You took too long to log in."));
	}

	/** Movement while not logged in: send them back to where they joined. True if the move was refused. */
	public static boolean holdStill(ServerPlayNetHandler h) {
		if (!blocked(h.player)) return false;
		Waiting w = waiting.get(h.player.getUniqueID());
		// The client answers every correction with a move of its own, so correcting each move would bounce packets back
		// and forth without end (thousands a second). A few corrections a second keep them in place.
		if (w != null && w.ticks - w.lastHold >= 4) {
			w.lastHold = w.ticks;
			double dx = h.player.posX - w.x, dy = h.player.posY - w.y, dz = h.player.posZ - w.z;
			if (dx * dx + dy * dy + dz * dz > 0.01) h.setPlayerLocation(w.x, w.y, w.z, w.yaw, w.pitch);
			else h.setPlayerLocation(w.x, w.y, w.z, h.player.rotationYaw, h.player.rotationPitch);
		}
		return true;
	}

	/**
	 * Chat and commands from a player. Login commands are always handled (and hidden) here; anything else from
	 * a guest who hasn't logged in is refused. Returns true if the message was consumed.
	 */
	public static boolean onChat(ServerPlayNetHandler h, String raw) {
		ServerPlayerEntity p = h.player;
		if (!isGuest(p) && raw.trim().toLowerCase().startsWith("/realm ")) {
			hostCommand(p, raw.trim().split("\\s+"));
			return true;
		}
		if (!secure) return false;
		if (!isGuest(p)) {
			String c = raw.trim().toLowerCase();
			if (c.startsWith("/login") || c.startsWith("/register") || c.startsWith("/l ") || c.startsWith("/reg ") || c.startsWith("/changepassword")) {
				say(p, "You're the host, so you never need to log in.", TextFormatting.GRAY);
				return true;
			}
			return false;
		}
		String[] a = raw.trim().split("\\s+");
		String cmd = a[0].toLowerCase();
		String name = p.getGameProfile().getName().toLowerCase();
		Accounts acc = accounts(p.server);
		switch (cmd) {
		case "/register":
		case "/reg": {
			if (authed.contains(p.getUniqueID())) {
				say(p, "You're already logged in.", TextFormatting.GRAY);
				return true;
			}
			if (acc.entries.containsKey(name)) {
				say(p, "This name already has an account here. Use /login <password>", TextFormatting.RED);
				return true;
			}
			if (a.length != 3 || !a[1].equals(a[2])) {
				say(p, "Usage: /register <password> <password> (type the same password twice)", TextFormatting.RED);
				return true;
			}
			String bad = checkPassword(a[1], p.getGameProfile().getName());
			if (bad != null) {
				say(p, bad, TextFormatting.RED);
				return true;
			}
			acc.entries.put(name, hash(a[1], null));
			acc.markDirty();
			pass(p, "Account made. Next time, log in with /login <password>");
			return true;
		}
		case "/login":
		case "/l": {
			if (authed.contains(p.getUniqueID())) {
				say(p, "You're already logged in.", TextFormatting.GRAY);
				return true;
			}
			String stored = acc.entries.get(name);
			if (stored == null) {
				say(p, "No account yet. Use /register <password> <password>", TextFormatting.RED);
				return true;
			}
			if (a.length != 2) {
				say(p, "Usage: /login <password>", TextFormatting.RED);
				return true;
			}
			if (matches(a[1], stored)) {
				pass(p, "Logged in. Welcome back!");
			} else {
				Waiting w = waiting.get(p.getUniqueID());
				int tries = w != null ? ++w.tries : MAX_TRIES;
				if (tries >= MAX_TRIES) h.disconnect(new StringTextComponent("Wrong password too many times."));
				else say(p, "Wrong password. " + (MAX_TRIES - tries) + (MAX_TRIES - tries == 1 ? " try left." : " tries left."), TextFormatting.RED);
			}
			return true;
		}
		case "/changepassword": {
			if (!authed.contains(p.getUniqueID())) {
				say(p, "Log in first.", TextFormatting.RED);
				return true;
			}
			if (a.length != 3) {
				say(p, "Usage: /changepassword <old password> <new password>", TextFormatting.RED);
				return true;
			}
			String stored = acc.entries.get(name);
			if (stored == null || !matches(a[1], stored)) {
				say(p, "Your old password is wrong.", TextFormatting.RED);
				return true;
			}
			String bad = checkPassword(a[2], p.getGameProfile().getName());
			if (bad != null) {
				say(p, bad, TextFormatting.RED);
				return true;
			}
			acc.entries.put(name, hash(a[2], null));
			acc.markDirty();
			say(p, "Password changed.", TextFormatting.GREEN);
			return true;
		}
		default:
			if (blocked(p)) {
				prompt(p);
				return true;
			}
			return false;
		}
	}

	/** Host tools: /realm kick|ban|unban|reset <name>, /realm bans */
	private static void hostCommand(ServerPlayerEntity host, String[] a) {
		Accounts acc = accounts(host.server);
		String sub = a.length > 1 ? a[1].toLowerCase() : "";
		if (sub.equals("bans")) {
			host.sendMessage(new StringTextComponent(BAN_LIST_MARKER + String.join(",", acc.banned)));
			return;
		}
		if (a.length < 3) {
			say(host, "Realm tools: /realm kick <name>, /realm ban <name>, /realm unban <name>, /realm reset <name>", TextFormatting.GRAY);
			return;
		}
		String name = a[2].replaceAll("[^A-Za-z0-9_]", "");
		String key = name.toLowerCase();
		ServerPlayerEntity target = null;
		for (ServerPlayerEntity sp : host.server.getPlayerList().getPlayers()) {
			if (isGuest(sp) && sp.getGameProfile().getName().equalsIgnoreCase(name)) target = sp;
		}
		switch (sub) {
		case "kick":
			if (target == null) {
				say(host, name + " isn't in your realm.", TextFormatting.RED);
			} else {
				target.connection.disconnect(new StringTextComponent("You were kicked by the host."));
				say(host, "Kicked " + name + ".", TextFormatting.YELLOW);
			}
			break;
		case "ban":
			acc.banned.add(key);
			acc.markDirty();
			if (target != null) target.connection.disconnect(new StringTextComponent("You're banned from this realm."));
			say(host, "Banned " + name + ". They can't join this world's realm anymore.", TextFormatting.YELLOW);
			break;
		case "unban":
			if (acc.banned.remove(key)) {
				acc.markDirty();
				say(host, "Unbanned " + name + ".", TextFormatting.GREEN);
			} else {
				say(host, name + " isn't banned.", TextFormatting.GRAY);
			}
			break;
		case "reset":
			if (acc.entries.remove(key) != null) {
				acc.markDirty();
				say(host, "Reset " + name + "'s login. Next time they join they make a new password with /register.", TextFormatting.GREEN);
				if (target != null) say(target, "The host reset your login. Next time you join, use /register again.", TextFormatting.GOLD);
			} else {
				say(host, name + " doesn't have a login on this world.", TextFormatting.GRAY);
			}
			break;
		default:
			say(host, "Realm tools: /realm kick <name>, /realm ban <name>, /realm unban <name>, /realm reset <name>", TextFormatting.GRAY);
		}
	}

	private static void pass(ServerPlayerEntity p, String msg) {
		authed.add(p.getUniqueID());
		waiting.remove(p.getUniqueID());
		p.setInvulnerable(false);
		p.connection.sendPacket(new STitlePacket(STitlePacket.Type.RESET, null));
		say(p, msg, TextFormatting.GREEN);
	}

	private static String checkPassword(String pw, String name) {
		if (pw.length() < 5) return "Use at least 5 characters.";
		if (pw.length() > 64) return "That password is too long (64 characters max).";
		if (pw.equalsIgnoreCase(name)) return "Don't use your name as your password.";
		return null;
	}

	private static String hex(byte[] b) {
		StringBuilder sb = new StringBuilder(b.length * 2);
		for (byte x : b) {
			sb.append(Character.forDigit((x >> 4) & 15, 16)).append(Character.forDigit(x & 15, 16));
		}
		return sb.toString();
	}

	private static byte[] unhex(String s) {
		byte[] b = new byte[s.length() / 2];
		for (int i = 0; i < b.length; i++) b[i] = (byte) Integer.parseInt(s.substring(i * 2, i * 2 + 2), 16);
		return b;
	}

	private static String hash(String pw, byte[] salt) {
		if (salt == null) {
			salt = new byte[16];
			random.nextBytes(salt);
		}
		byte[] pwb = pw.getBytes(java.nio.charset.StandardCharsets.UTF_8);
		byte[] h = new byte[32];
		SHA256Digest d = new SHA256Digest();
		d.update(salt, 0, salt.length);
		d.update(pwb, 0, pwb.length);
		d.doFinal(h, 0);
		for (int i = 0; i < ITERATIONS; i++) {
			d.update(h, 0, h.length);
			d.update(salt, 0, salt.length);
			d.doFinal(h, 0);
		}
		return hex(salt) + ":" + hex(h);
	}

	private static boolean matches(String pw, String stored) {
		int i = stored.indexOf(':');
		if (i <= 0) return false;
		String test = hash(pw, unhex(stored.substring(0, i)));
		if (test.length() != stored.length()) return false;
		int diff = 0;
		for (int k = 0; k < test.length(); k++) diff |= test.charAt(k) ^ stored.charAt(k);
		return diff == 0;
	}
}
