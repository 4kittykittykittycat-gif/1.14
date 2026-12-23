package eaglercraftonline;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.text.Style;
import net.minecraft.util.text.TranslationTextComponent;

/**
 * Chromium tag: the Chromium logo in front of the names of people who play on Chromium Client, in the tab list, in chat
 * and over heads. Same look and same server side as 26.2 Premade Fabric (Chromium Social). Who is on this server comes
 * from the page (eaglercraft-online-net.js, __eaglercraftOnlineTag). Red logo: owner, pink: media, gray: everyone else.
 */
public final class ChromiumTag {
	/** Private characters the font draws as the logo (textures/font/chromium_logo.png). */
	public static final char OWNER = '\uEBC0', MEDIA = '\uEBC1', PLAYER = '\uEBC2';
	private static final Map<String, Character> here = new HashMap<>();
	/** My own logo: always shown, I am playing on our client. The page remembers the last color from the account server. */
	private static char mine = PLAYER;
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
			char logo = "owner".equals(kind) ? OWNER : "media".equals(kind) ? MEDIA : PLAYER;
			if (line.startsWith("*")) mine = logo;
			else here.put(line.substring(0, i), logo);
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
		if (name == null || name.isEmpty()) return null;
		if (name.equalsIgnoreCase(myName())) return mine;
		return here.get(name.toLowerCase(Locale.ROOT));
	}

	/** Logo and a space for this player, or "" (put it before the name; it resets the text style). */
	public static String prefix(String name) {
		return prefix(logo(name));
	}

	private static String prefix(Character c) {
		return c == null ? "" : "\u00a7f" + c + "\u00a7r ";
	}

	/** For the tab list: the player's real name, or a tagged name in the text of an entry the server made up. */
	public static String tabPrefix(String name, String shown) {
		Character c = logo(name);
		if (c != null || shown == null) return prefix(c);
		String text = strip(shown);
		int[] w = { 0, 0 };
		Character found = null;
		while (nextWord(text, w)) {
			String word = text.substring(w[0], w[1]);
			if (word.equalsIgnoreCase(name)) return ""; // a real entry of somebody without a logo
			if (found == null) found = logo(word);
		}
		return prefix(found);
	}

	// ---- who sent a chat line ----

	private static final String AFTER_NAME = ":>|-~\u00bb\u203a\u2192\u279c\u27a4\u25b6\u25ba\u2794\u279f\u27a1\u2022\u2503\u2502";

	private static boolean wordChar(char c) {
		return c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c >= '0' && c <= '9' || c == '_';
	}

	/** Moves w (start, end) to the next word of at most 16 name characters that isn't part of a longer foreign word. */
	private static boolean nextWord(String s, int[] w) {
		int i = w[1], n = s.length();
		while (i < n) {
			if (!wordChar(s.charAt(i))) {
				++i;
				continue;
			}
			int start = i;
			while (i < n && wordChar(s.charAt(i))) ++i;
			if (i - start <= 16 && (start == 0 || !Character.isLetter(s.charAt(start - 1))) && (i == n || !Character.isLetter(s.charAt(i)))) {
				w[0] = start;
				w[1] = i;
				return true;
			}
		}
		w[1] = n;
		return false;
	}

	private static boolean isName(String s) {
		if (s == null || s.isEmpty() || s.length() > 16) return false;
		for (int i = 0; i < s.length(); ++i) {
			if (!wordChar(s.charAt(i))) return false;
		}
		return true;
	}

	/** Text without color codes: a name can have another color on every letter. */
	private static String strip(String s) {
		if (s.indexOf('\u00a7') < 0) return s;
		StringBuilder b = new StringBuilder(s.length());
		for (int i = 0; i < s.length(); ++i) {
			if (s.charAt(i) == '\u00a7') ++i;
			else b.append(s.charAt(i));
		}
		return b.toString();
	}

	/** "Nick: maz_35 is cool": the word at w comes after somebody else's name and isn't followed like a sender's name. */
	private static boolean onlyMentioned(String s, int start, int end) {
		boolean after = false;
		for (int i = 1; i < start && !after; ++i) {
			char c = s.charAt(i);
			if (c == ':' || c == '>' || c == '\u00bb' || c == '\u203a') {
				int j = i - 1;
				while (j > 0 && s.charAt(j) == ' ') --j;
				after = Character.isLetterOrDigit(s.charAt(j)) || s.charAt(j) == '_';
			}
		}
		if (!after) return false;
		while (end < s.length() && (s.charAt(end) == ' ' || s.charAt(end) == ']' || s.charAt(end) == ')')) ++end;
		return end >= s.length() || AFTER_NAME.indexOf(s.charAt(end)) < 0;
	}

	/** The player in a text part's click ("/msg NAME"), hover (a player) or insertion, or null. */
	private static String styleName(Style style, Map<String, String> tab) {
		if (style == null) return null;
		net.minecraft.util.text.event.ClickEvent click = style.getClickEvent();
		if (click != null && click.getValue() != null && click.getValue().startsWith("/")) {
			String[] w = click.getValue().substring(1).trim().split(" +");
			String cmd = w[0].substring(w[0].indexOf(':') + 1).toLowerCase(Locale.ROOT);
			if (w.length > 1 && isName(w[1]) && ("msg".equals(cmd) || "tell".equals(cmd) || "w".equals(cmd) || "whisper".equals(cmd)
					|| "m".equals(cmd) || "message".equals(cmd) || "pm".equals(cmd) || "dm".equals(cmd) || "t".equals(cmd))) return w[1];
		}
		net.minecraft.util.text.event.HoverEvent hover = style.getHoverEvent();
		if (hover != null && hover.getAction() == net.minecraft.util.text.event.HoverEvent.Action.SHOW_ENTITY && hover.getValue() != null) {
			String v = hover.getValue().getString();
			for (Map.Entry<String, String> e : tab.entrySet()) {
				if (!e.getValue().isEmpty() && v.contains(e.getValue())) return e.getKey();
			}
		}
		String ins = style.getInsertion();
		return isName(ins) && (tab.containsKey(ins) || logo(ins) != null) ? ins : null;
	}

	/** Real names in the tab list, with their UUID. */
	private static Map<String, String> tabNames() {
		Map<String, String> r = new HashMap<>();
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.player.connection == null) return r;
		for (net.minecraft.client.network.play.NetworkPlayerInfo i : mc.player.connection.getPlayerInfoMap()) {
			if (i.getGameProfile() == null || i.getGameProfile().getName() == null) continue;
			r.put(i.getGameProfile().getName(), i.getGameProfile().getId() == null ? "" : i.getGameProfile().getId().toString());
		}
		return r;
	}

	/** Who sent this line, whatever the server's chat format is, or null if that's not clear. */
	private static String sender(ITextComponent line) {
		if (line instanceof TranslationTextComponent) { // the game's own messages: only the ones somebody wrote
			String k = ((TranslationTextComponent) line).getKey();
			if (!k.startsWith("chat.type.") && !k.equals("commands.message.display.incoming") || k.startsWith("chat.type.advancement") || k.startsWith("chat.type.achievement") || k.equals("chat.type.admin")) return null;
		}
		Map<String, String> tab = tabNames();
		StringBuilder b = new StringBuilder();
		String named = null;
		int namedAt = -1;
		for (ITextComponent part : line) {
			String t = strip(part.getUnformattedComponentText());
			if (named == null && !t.trim().isEmpty()) {
				named = styleName(part.getStyle(), tab);
				if (named != null) namedAt = b.length();
			}
			b.append(t);
		}
		String s = b.toString();
		if (s.startsWith("You whisper")) return null;
		if (s.startsWith("[me ")) return myName(); // "[me -> Bob] hi"
		String found = null;
		int foundAt = -1;
		int[] w = { 0, 0 };
		while (nextWord(s, w)) {
			String word = s.substring(w[0], w[1]);
			boolean sure = tab.containsKey(word);
			if (w[0] == 1 && s.charAt(0) == '<' && w[1] < s.length() && s.charAt(w[1]) == '>') sure = true; // "<Bob> ...", also when Bob isn't listed
			else if (!sure && logo(word) == null || onlyMentioned(s, w[0], w[1])) continue;
			found = word;
			foundAt = w[0];
			break;
		}
		if (named != null && (found == null ? !onlyMentioned(s, namedAt, Math.min(s.length(), namedAt + named.length())) : namedAt <= foundAt)) return named;
		return found;
	}

	/** Takes the logo characters out of text from other people, so nobody can fake a tag by typing them. */
	public static String clean(String s) {
		if (!hasLogo(s)) return s;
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
			Character l = logo(sender(c));
			if (hasLogo(c.getString())) {
				ITextComponent safe = new StringTextComponent("");
				for (ITextComponent part : c) {
					ITextComponent p = new StringTextComponent(clean(part.getUnformattedComponentText()));
					p.setStyle(part.getStyle().createDeepCopy());
					safe.appendSibling(p);
				}
				c = safe;
			}
			if (l == null) return c;
			return new StringTextComponent("").appendSibling(new StringTextComponent(String.valueOf(l.charValue()))).appendText(" ").appendSibling(c);
		} catch (Throwable t) {
			return c;
		}
	}
}
