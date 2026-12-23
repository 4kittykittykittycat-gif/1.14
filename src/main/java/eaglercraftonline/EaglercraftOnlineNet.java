package eaglercraftonline;

import java.util.ArrayList;
import java.util.List;

import net.lax1dude.eaglercraft.internal.PlatformApplication;

/**
 * Eaglercraft Online 1.14: the page side lives in eaglercraft-online-net.js (window.__eaglercraftOnline*). The same
 * localStorage keys as 26.2 are used, so Regions, Wisp and Top Servers are shared between versions.
 */
public final class EaglercraftOnlineNet {
	private EaglercraftOnlineNet() {
	}

	public static String call(String fn, String arg) {
		try {
			return PlatformApplication.eaglercraftOnlineCall(fn, arg == null ? "" : arg);
		} catch (Throwable t) {
			return null;
		}
	}

	/** Each region: id, name, url, players today ("-" if unknown). */
	public static List<String[]> regions() {
		List<String[]> out = new ArrayList<>();
		String r = call("__eaglercraftOnlineRegionList", "");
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

	/** True while another tab has this version's worlds open: two tabs would overwrite each other's world. */
	public static boolean worldsOpenInOtherTab() {
		return "yes".equals(call("__eaglercraftOnlineWorldsBusy", ""));
	}

	public static String currentWisp() {
		String r = call("__eaglercraftOnlineGetWisp", "");
		return r == null ? "" : r;
	}

	/** Switches the Wisp server; the page reconnects in the background. */
	public static void setWisp(String url) {
		call("__eaglercraftOnlineSetWisp", url);
	}

	/** Name and address of each Top Server (from Eaglercraft Online Panel, banned ones already removed). */
	public static List<String[]> topServers() {
		List<String[]> out = new ArrayList<>();
		String r = call("__eaglercraftOnlineTopList", "");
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
