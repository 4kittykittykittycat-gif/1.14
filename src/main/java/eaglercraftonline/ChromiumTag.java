package eaglercraftonline;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.StringTextComponent;

/**
 * Chromium tag: the Chromium logo in front of the names of people who play on Chromium Client, in the tab list, in chat
 * and over heads. Same look and same server side as 26.2 Premade Fabric (Chromium Social). Who is on this server comes
 * from the page (eaglercraft-online-net.js, __eaglercraftOnlineTag). Red logo: owner, pink: media, gray: everyone else.
 */
public final class ChromiumTag {
	/** Private characters the font draws as the logo (textures/font/chromium_logo.png). */
	public static final char OWNER = '\uEBC0', MEDIA = '\uEBC1', PLAYER = '\uEBC2';
	private static final Map<String, Character> here = new HashMap<>();
	private static String last = "";
	private static int ticks = 0;

	private ChromiumTag() {
	}

	public static boolean isLogo(char c) {
		return c >= OWNER && c <= PLAYER;
	}

	/** Every client tick; asks the page once a second (the page itself asks the server every 30 seconds). */
	public static void tick() {
		if (++ticks % 20 != 0) return;
		String r = EaglercraftOnlineNet.call("__eaglercraftOnlineTag", server() + "\t" + myName());
		if (r == null) r = "";
		if (r.equals(last)) return;
		last = r;
		here.clear();
		for (String line : r.split("\n")) {
			int i = line.indexOf(':');
			if (i <= 0) continue;
			String kind = line.substring(i + 1);
			here.put(line.substring(0, i), "owner".equals(kind) ? OWNER : "media".equals(kind) ? MEDIA : PLAYER);
		}
	}

	private static String server() {
		if (RealmHost.isHosting()) return RealmHost.getCode().isEmpty() ? "" : RealmHost.joinAddress(RealmHost.getCode());
		Minecraft mc = Minecraft.getInstance();
		if (mc.world == null || mc.player == null || mc.isSingleplayer()) return "";
		ServerData d = mc.getCurrentServerData();
		return d == null || d.serverIP == null ? "" : d.serverIP;
	}

	private static String myName() {
		Minecraft mc = Minecraft.getInstance();
		return mc.player == null ? "" : mc.player.getGameProfile().getName();
	}

	private static Character logo(String name) {
		return name == null || here.isEmpty() ? null : here.get(name.toLowerCase(Locale.ROOT));
	}

	/** Logo and a space for this player, or "" (put it before the name; it resets the text style). */
	public static String prefix(String name) {
		Character c = logo(name);
		return c == null ? "" : "\u00a7f" + c + "\u00a7r ";
	}

	/** The logo for a chat line: the last tagged name before the first ':' or '>' ("<name> hi", "[VIP] name: hi"). */
	private static Character sender(String text) {
		if (here.isEmpty() || text == null || text.startsWith("You whisper")) return null;
		int end = -1;
		for (int i = 0, n = Math.min(text.length(), 80); i < n; ++i) {
			char c = text.charAt(i);
			if (c == ':' || c == '>' || c == '\u00bb' || c == '\u203a' || c == '\u2192') {
				end = i;
				break;
			}
		}
		if (end <= 0) return null;
		Character found = null;
		int start = -1;
		for (int i = 0; i <= end; ++i) {
			char c = text.charAt(i);
			if (c == '\u00a7' && i + 1 < end) { // color code
				if (start >= 0) {
					Character l = logo(text.substring(start, i));
					if (l != null) found = l;
					start = -1;
				}
				++i;
				continue;
			}
			boolean word = i < end && (c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c >= '0' && c <= '9' || c == '_');
			if (word) {
				if (start < 0) start = i;
			} else if (start >= 0) {
				Character l = logo(text.substring(start, i));
				if (l != null) found = l;
				start = -1;
			}
		}
		return found;
	}

	/** Takes the logo characters out of text from other people, so nobody can fake a tag by typing them. */
	private static String clean(String s) {
		StringBuilder b = new StringBuilder(s.length());
		for (int i = 0; i < s.length(); ++i) {
			if (!isLogo(s.charAt(i))) b.append(s.charAt(i));
		}
		return b.toString();
	}

	private static boolean hasLogo(String s) {
		for (int i = 0; i < s.length(); ++i) {
			if (isLogo(s.charAt(i))) return true;
		}
		return false;
	}

	/** A chat line from the server, with the sender's logo in front when they play on Chromium Client. */
	public static ITextComponent chat(ITextComponent c) {
		if (c == null) return c;
		try {
			String text = c.getString();
			if (hasLogo(text)) c = new StringTextComponent(clean(c.getFormattedText()));
			Character l = sender(text);
			if (l == null) return c;
			return new StringTextComponent("").appendSibling(new StringTextComponent(String.valueOf(l.charValue()))).appendText(" ").appendSibling(c);
		} catch (Throwable t) {
			return c;
		}
	}
}
