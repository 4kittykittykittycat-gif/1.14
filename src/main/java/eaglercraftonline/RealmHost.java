package eaglercraftonline;

import java.util.HashMap;
import java.util.Map;

import net.lax1dude.eaglercraft.EaglerZLIB;
import net.lax1dude.eaglercraft.internal.IPCPacketData;
import net.lax1dude.eaglercraft.sp.SingleplayerServerController;
import net.lax1dude.eaglercraft.sp.internal.ClientPlatformSingleplayer;
import net.lax1dude.eaglercraft.sp.ipc.IPCPacket0CPlayerChannel;
import net.minecraft.client.Minecraft;

/**
 * Eaglercraft Online Realms: shares the world running in this browser through the region's Realms hub.
 * Each player is a stream: Java protocol bytes from the hub become packets on an integrated-server player
 * channel ("realm-N"), and the server's packets go back as Java frames. Versions are translated by the hub.
 */
public final class RealmHost {
	private RealmHost() {
	}

	public static final int PROTOCOL = 498;
	public static final String VERSION = "1.14.4";
	private static final String PREFIX = "realm-";
	private static final int FRAG = 0xFF00 - 1;

	private static boolean hosting = false;
	private static boolean isPublic = false;
	private static boolean isSecure = true;
	/** Secure mode choice on the Realms screen (on unless the host turns it off). */
	public static boolean secureChoice = true;
	private static String code = "";
	private static String error = "";
	private static long lastInfo = 0L;
	private static boolean iconSent = false;
	private static final Map<String, Stream> streams = new HashMap<>();

	private static final class Stream {
		final String id;
		byte[] buf = new byte[0];
		int loginStage = 0; // 0: Java handshake (dropped), 1: Login Start, 2: forwarded as is
		java.util.List<byte[]> frags = new java.util.ArrayList<>();

		Stream(String id) {
			this.id = id;
		}
	}

	public static boolean isHosting() {
		return hosting;
	}

	public static boolean isPublic() {
		return isPublic;
	}

	public static boolean isSecure() {
		return isSecure;
	}

	public static String getCode() {
		return code;
	}

	public static String getError() {
		return error;
	}

	public static int players() {
		return streams.size() + 1;
	}

	public static boolean start(boolean makePublic) {
		return start(makePublic, true);
	}

	public static boolean start(boolean makePublic, boolean secureMode) {
		if (hosting) return true;
		Minecraft mc = Minecraft.getInstance();
		if (!SingleplayerServerController.isWorldRunning() || mc.playerController == null) {
			error = "Open a world first.";
			return false;
		}
		net.minecraft.world.GameType gt = mc.playerController.getCurrentGameType();
		SingleplayerServerController.configureLAN(gt, secureMode); // the flag carries secure mode
		String mode = gt.getName();
		String r = EaglercraftOnlineNet.call("__eaglercraftOnlineRealmHost", (makePublic ? "1" : "0") + "|" + PROTOCOL + "|" + VERSION + "|" + mode + "|8|" + (secureMode ? "1" : "0"));
		if (!"ok".equals(r)) {
			error = "busy".equals(r) ? "A realm is already open." : "Realms aren't available here.";
			return false;
		}
		hosting = true;
		isPublic = makePublic;
		isSecure = secureMode;
		iconSent = false;
		lastInfo = 0L;
		code = "";
		error = "";
		return true;
	}

	public static void stop() {
		if (!hosting) return;
		for (String ch : streams.keySet()) {
			sendIPC(new IPCPacket0CPlayerChannel(ch, false));
		}
		streams.clear();
		EaglercraftOnlineNet.call("__eaglercraftOnlineRealmStop", "");
		hosting = false;
		code = "";
		restoreView();
	}

	private static void restoreView() {
		SingleplayerServerController.sendIPCPacket(new net.lax1dude.eaglercraft.sp.ipc.IPCPacket17ConfigureLAN(255, false, new java.util.ArrayList<String>()));
	}

	private static void sendIPC(net.lax1dude.eaglercraft.sp.ipc.IPCPacketBase pkt) {
		SingleplayerServerController.sendIPCPacket(pkt);
	}

	/**
	 * Every frame while hosting (not only every 50 ms tick): realm players' packets move both ways as soon as
	 * they arrive, which takes up to ~100 ms off their ping.
	 */
	public static void frame() {
		if (!hosting) return;
		if (!SingleplayerServerController.isRunningSingleThreadMode()) SingleplayerServerController.runTick();
		tick();
	}

	/** Hub events in, players' packets to the integrated server. */
	public static void tick() {
		if (!hosting) return;
		if (!SingleplayerServerController.isWorldRunning()) {
			stop();
			return;
		}
		String ev = EaglercraftOnlineNet.call("__eaglercraftOnlineRealmPoll", "");
		if (ev != null && !ev.isEmpty()) {
			for (String line : ev.split("\n")) {
				String[] p = line.split("\t", 3);
				switch (p[0]) {
				case "code":
					code = p.length > 1 ? p[1] : "";
					break;
				case "error":
					error = p.length > 1 ? p[1] : "Realm closed.";
					hosting = false;
					streams.clear();
					EaglercraftOnlineNet.call("__eaglercraftOnlineRealmStop", "");
					restoreView();
					return;
				case "open": {
					String ch = PREFIX + p[1];
					streams.put(ch, new Stream(p[1]));
					sendIPC(new IPCPacket0CPlayerChannel(ch, true));
					break;
				}
				case "close": {
					String ch = PREFIX + p[1];
					if (streams.remove(ch) != null) sendIPC(new IPCPacket0CPlayerChannel(ch, false));
					break;
				}
				case "data": {
					Stream s = streams.get(PREFIX + p[1]);
					if (s != null && p.length > 2) fromPlayer(PREFIX + p[1], s, java.util.Base64.getDecoder().decode(p[2]));
					break;
				}
				}
			}
		}
		long now = System.currentTimeMillis();
		if (!code.isEmpty() && now - lastInfo >= 5000L) { // only once the hub has answered (the tunnel is open)
			lastInfo = now;
			String icon = iconSent || !isPublic ? "" : worldIcon();
			if (!icon.isEmpty()) iconSent = true;
			EaglercraftOnlineNet.call("__eaglercraftOnlineRealmInfo", players() + (icon.isEmpty() ? "" : "|" + icon));
		}
	}

	/** Java stream bytes -> whole packets -> the server's channel framing ([0] packet, or [1] fragments then [0]). */
	private static void fromPlayer(String ch, Stream s, byte[] data) {
		byte[] b = new byte[s.buf.length + data.length];
		System.arraycopy(s.buf, 0, b, 0, s.buf.length);
		System.arraycopy(data, 0, b, s.buf.length, data.length);
		int o = 0;
		for (;;) {
			int len = 0, shift = 0, i = o;
			boolean ok = false;
			while (i < b.length && shift < 35) {
				int x = b[i++] & 0xFF;
				len |= (x & 0x7F) << shift;
				shift += 7;
				if ((x & 0x80) == 0) {
					ok = true;
					break;
				}
			}
			if (!ok || len < 0 || len > 2097152) break;
			if (i + len > b.length) break;
			if (s.loginStage == 0) {
				// The integrated server starts player channels in the login state: drop the Java handshake
				s.loginStage = 1;
				o = i + len;
				continue;
			}
			if (s.loginStage == 1) {
				// The integrated server's Login Start also carries an Eaglercraft skin: add a default preset skin
				s.loginStage = 2;
				byte[] ls = loginStart(b, i, len);
				ClientPlatformSingleplayer.sendPacket(new IPCPacketData(ch, prepend0(ls)));
				o = i + len;
				continue;
			}
			int left = len, at = i;
			do {
				int n = Math.min(left, FRAG);
				byte[] f = new byte[n + 1];
				f[0] = (byte) (left - n == 0 ? 0 : 1);
				System.arraycopy(b, at, f, 1, n);
				ClientPlatformSingleplayer.sendPacket(new IPCPacketData(ch, f));
				at += n;
				left -= n;
			} while (left > 0);
			o = i + len;
		}
		s.buf = new byte[b.length - o];
		System.arraycopy(b, o, s.buf, 0, s.buf.length);
	}

	/** Login Start with a name that can't take over the host's player, plus a default preset skin. */
	private static byte[] loginStart(byte[] b, int at, int len) {
		String name = "Player";
		try {
			int p = at + 1, n = 0, shift = 0, x;
			do {
				x = b[p++] & 0xFF;
				n |= (x & 0x7F) << shift;
				shift += 7;
			} while ((x & 0x80) != 0 && shift < 35);
			name = new String(b, p, Math.min(n, at + len - p), java.nio.charset.StandardCharsets.UTF_8);
		} catch (Throwable t) {
		}
		name = name.replaceAll("[^A-Za-z0-9_]", "");
		if (name.isEmpty()) name = "Player";
		if (name.length() > 16) name = name.substring(0, 16);
		String host = Minecraft.getInstance().getSession() != null ? Minecraft.getInstance().getSession().getUsername() : null;
		if (host != null && name.equalsIgnoreCase(host)) name = (name.length() > 14 ? name.substring(0, 14) : name) + "_2";
		byte[] nb = name.getBytes(java.nio.charset.StandardCharsets.UTF_8);
		byte[] out = new byte[2 + nb.length + 6];
		out[0] = 0;
		out[1] = (byte) nb.length;
		System.arraycopy(nb, 0, out, 2, nb.length);
		out[2 + nb.length] = 5;
		out[3 + nb.length] = 1;
		out[7 + nb.length] = (byte) ((name.hashCode() & 0x7FFFFFFF) % 2);
		return out;
	}

	private static byte[] prepend0(byte[] p) {
		byte[] f = new byte[p.length + 1];
		System.arraycopy(p, 0, f, 1, p.length);
		return f;
	}

	/** The server's packet frames for a realm channel -> Java frames to the hub. True if it was a realm channel. */
	public static boolean fromServer(String ch, byte[] data) {
		if (!ch.startsWith(PREFIX)) return false;
		Stream s = streams.get(ch);
		if (s == null || data.length == 0) return true;
		byte[] pkt;
		int type = data[0] & 0xFF;
		if (type == 1) {
			s.frags.add(data);
			return true;
		}
		byte[] whole;
		if (!s.frags.isEmpty()) {
			s.frags.add(data);
			int len = 0;
			for (byte[] f : s.frags) len += f.length - 1;
			whole = new byte[len + 1];
			whole[0] = (byte) type;
			int at = 1;
			for (byte[] f : s.frags) {
				System.arraycopy(f, 1, whole, at, f.length - 1);
				at += f.length - 1;
			}
			s.frags.clear();
		} else {
			whole = data;
		}
		if (type == 2) {
			int n = ((whole[1] & 0xFF) << 24) | ((whole[2] & 0xFF) << 16) | ((whole[3] & 0xFF) << 8) | (whole[4] & 0xFF);
			pkt = new byte[n];
			try {
				EaglerZLIB.inflateFull(whole, 5, whole.length - 5, pkt, 0, n);
			} catch (Throwable t) {
				return true;
			}
		} else {
			pkt = new byte[whole.length - 1];
			System.arraycopy(whole, 1, pkt, 0, pkt.length);
		}
		java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream(pkt.length + 5);
		int v = pkt.length;
		do {
			int x = v & 0x7F;
			v >>>= 7;
			if (v != 0) x |= 0x80;
			out.write(x);
		} while (v != 0);
		out.write(pkt, 0, pkt.length);
		EaglercraftOnlineNet.call("__eaglercraftOnlineRealmSend", s.id + "\t" + java.util.Base64.getEncoder().encodeToString(out.toByteArray()));
		return true;
	}

	/** The server closed a realm player's channel (kick or leave). */
	public static boolean channelClosed(String ch) {
		if (!ch.startsWith(PREFIX)) return false;
		Stream s = streams.remove(ch);
		if (s != null) EaglercraftOnlineNet.call("__eaglercraftOnlineRealmCloseStream", s.id);
		return true;
	}

	/**
	 * The world's own snapshot (the picture Minecraft takes a few seconds after you spawn, shown in the world list),
	 * shrunk to 32x32 RGB and base64'd for the public Realms list. Empty if the world has none yet.
	 */
	private static String worldIcon() {
		try {
			String folder = Minecraft.getInstance().currentWorldFolderName;
			if (folder == null) return "";
			net.lax1dude.eaglercraft.internal.vfs2.VFile2 f = net.peyton.eagler.fs.WorldsDB.newVFile(folder, "icon.raw");
			if (!f.exists()) return "";
			byte[] raw = f.getAllBytes();
			if (raw == null || raw.length != 128 * 128 * 4) return "";
			byte[] out = new byte[32 * 32 * 3];
			for (int y = 0; y < 32; y++) {
				for (int x = 0; x < 32; x++) {
					int r = 0, g = 0, b = 0;
					for (int dy = 0; dy < 4; dy++) {
						for (int dx = 0; dx < 4; dx++) {
							int o = (((y * 4 + dy) * 128) + (x * 4 + dx)) * 4;
							r += raw[o] & 0xFF;
							g += raw[o + 1] & 0xFF;
							b += raw[o + 2] & 0xFF;
						}
					}
					int o = (y * 32 + x) * 3;
					out[o] = (byte) (r / 16);
					out[o + 1] = (byte) (g / 16);
					out[o + 2] = (byte) (b / 16);
				}
			}
			return java.util.Base64.getEncoder().encodeToString(out);
		} catch (Throwable t) {
			return "";
		}
	}

	/** Banned names for the host's Players screen (filled by the server's reply to /realm bans). */
	public static java.util.List<String> bans = new java.util.ArrayList<>();
	public static long bansUpdated = 0L;

	public static boolean onChat(net.minecraft.util.text.ITextComponent c) {
		if (c == null) return false;
		String t = c.getString();
		int i = t.indexOf("[eo-realm-bans]");
		if (i < 0 || !t.startsWith("\u00a7r")) return false;
		String list = t.substring(i + "[eo-realm-bans]".length());
		java.util.List<String> b = new java.util.ArrayList<>();
		for (String n : list.split(",")) if (!n.trim().isEmpty()) b.add(n.trim());
		bans = b;
		bansUpdated = System.currentTimeMillis();
		return true;
	}

	/** Host tools: sends /realm ... from the host's player (handled by the integrated server, never shown). */
	public static void hostCommand(String cmd) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null) mc.player.sendChatMessage("/realm " + cmd);
	}

	/** Address to join a realm by code (through the player's region). */
	public static String joinAddress(String c) {
		String a = EaglercraftOnlineNet.call("__eaglercraftOnlineRealmAddr", c);
		return a == null ? "" : a;
	}
}
