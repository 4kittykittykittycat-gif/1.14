package chromium;

import java.util.ArrayList;
import java.util.List;

import net.lax1dude.eaglercraft.internal.PlatformApplication;

/**
 * Chromium Client 1.14: the page side lives in chromium-net.js (window.__chromium*). The same
 * localStorage keys as 26.2 are used, so Regions, Wisp and Top Servers are shared between versions.
 */
public final class ChromiumNet {
	private ChromiumNet() {
	}

	public static String call(String fn, String arg) {
		try {
			return PlatformApplication.chromiumCall(fn, arg == null ? "" : arg);
		} catch (Throwable t) {
			return null;
		}
	}

	/** Each region: id, name, url, players today ("-" if unknown). */
	public static List<String[]> regions() {
		List<String[]> out = new ArrayList<>();
		String r = call("__chromiumRegionList", "");
		if (r == null || r.isEmpty()) {
			out.add(new String[] { "nae", "New York (NAE)", "wss://140-82-13-220.sslip.io/", "-" });
			out.add(new String[] { "naw", "Los Angeles (NAW)", "wss://149-28-90-55.sslip.io/", "-" });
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

	public static String currentWisp() {
		String r = call("__chromiumGetWisp", "");
		return r == null ? "" : r;
	}

	/** Switches the Wisp server; the page reconnects in the background. */
	public static void setWisp(String url) {
		call("__chromiumSetWisp", url);
	}

	/** Name and address of each Top Server (from Chromium Panel, banned ones already removed). */
	public static List<String[]> topServers() {
		List<String[]> out = new ArrayList<>();
		String r = call("__chromiumTopList", "");
		if (r == null || r.isEmpty()) {
			return out;
		}
		String[] parts = r.split("\n");
		for (int i = 0; i + 1 < parts.length; i += 2) {
			out.add(new String[] { parts[i], parts[i + 1] });
		}
		return out;
	}
}
