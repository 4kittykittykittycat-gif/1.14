package chromium;

import java.util.ArrayList;
import java.util.List;

import net.lax1dude.eaglercraft.profile.EaglerProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Session;

/** Accounts shared with the launcher and every version (page side: chromium-net.js). */
public final class ChromiumAccounts {
	private ChromiumAccounts() {
	}

	/** id, kind (java/bedrock/offline), name, active ("1"/"0") */
	public static List<String[]> list() {
		List<String[]> out = new ArrayList<>();
		String r = ChromiumNet.call("__chromiumAcctList", "");
		if (r == null || r.isEmpty()) {
			return out;
		}
		for (String line : r.split("\n")) {
			String[] p = line.split("\t", -1);
			if (p.length >= 4) {
				out.add(p);
			}
		}
		return out;
	}

	/** kind and name of the account in use; kind "default" means the Chromium profile name. */
	public static String[] active() {
		String r = ChromiumNet.call("__chromiumAcctActive", "");
		if (r == null) {
			return new String[] { "default", "" };
		}
		String[] p = r.split("\t", -1);
		return p.length >= 2 ? p : new String[] { "default", "" };
	}

	public static void start(String kind) {
		ChromiumNet.call("__chromiumAcctStart", kind);
	}

	public static void cancel() {
		ChromiumNet.call("__chromiumAcctCancel", "");
	}

	/** state, code, url, message, name */
	public static String[] state() {
		String r = ChromiumNet.call("__chromiumAcctState", "");
		String[] p = r == null ? new String[0] : r.split("\t", -1);
		return p.length >= 5 ? p : new String[] { "idle", "", "", "", "" };
	}

	public static boolean useOffline(String name) {
		return "ok".equals(ChromiumNet.call("__chromiumAcctOffline", name));
	}

	public static void use(String id) {
		ChromiumNet.call("__chromiumAcctUse", id);
	}

	/** Puts the account's name on the profile and the session (called at start and after a change). */
	public static void applyName() {
		String[] a = active();
		String name;
		if ("default".equals(a[0]) || a[1] == null || a[1].isEmpty()) {
			// back to the Chromium profile: the name chosen in Edit Profile before an account was used
			String keep = ChromiumNet.call("__chromiumGetKV", "profileName");
			name = keep != null && !keep.isEmpty() ? keep : EaglerProfile.username;
			ChromiumNet.call("__chromiumSetKV", "profileName\t");
		} else {
			String keep = ChromiumNet.call("__chromiumGetKV", "profileName");
			if (keep == null || keep.isEmpty()) {
				ChromiumNet.call("__chromiumSetKV", "profileName\t" + EaglerProfile.username);
			}
			name = a[1];
		}
		name = name.replaceAll("[^A-Za-z0-9_]", "");
		if (name.length() > 16) {
			name = name.substring(0, 16);
		}
		while (name.length() < 3) {
			name = name + "_";
		}
		if (!name.equals(EaglerProfile.username)) {
			EaglerProfile.username = name;
			try {
				EaglerProfile.save();
			} catch (Throwable t) {
			}
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc != null && (mc.getSession() == null || !name.equals(mc.getSession().getUsername()))) {
			mc.chromium$setSession(new Session(name, "1", "-", "legacy"));
		}
	}

	/** With a Bedrock account in use, the address that joins (or pings) this server over Bedrock; else the same address. */
	public static String bedrockRoute(String addr, boolean join) {
		String r = ChromiumNet.call("__chromiumBedrockRoute", (join ? "join|" : "ping|") + addr);
		return r == null || r.isEmpty() ? addr : r;
	}
}
