package eaglercraftonline;

import java.util.ArrayList;
import java.util.List;

import net.lax1dude.eaglercraft.profile.EaglerProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Session;

/** Accounts shared with the launcher and every version (page side: eaglercraft-online-net.js). */
public final class EaglercraftOnlineAccounts {
	private EaglercraftOnlineAccounts() {
	}

	/** id, kind (java/offline), name, active ("1"/"0") */
	public static List<String[]> list() {
		List<String[]> out = new ArrayList<>();
		String r = EaglercraftOnlineNet.call("__eaglercraftOnlineAcctList", "");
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

	/** kind and name of the account in use; kind "default" means the Eaglercraft Online profile name. */
	public static String[] active() {
		String r = EaglercraftOnlineNet.call("__eaglercraftOnlineAcctActive", "");
		if (r == null) {
			return new String[] { "default", "" };
		}
		String[] p = r.split("\t", -1);
		return p.length >= 2 ? p : new String[] { "default", "" };
	}

	public static void start(String kind) {
		EaglercraftOnlineNet.call("__eaglercraftOnlineAcctStart", kind);
	}

	public static void cancel() {
		EaglercraftOnlineNet.call("__eaglercraftOnlineAcctCancel", "");
	}

	/** state, code, url, message, name */
	public static String[] state() {
		String r = EaglercraftOnlineNet.call("__eaglercraftOnlineAcctState", "");
		String[] p = r == null ? new String[0] : r.split("\t", -1);
		return p.length >= 5 ? p : new String[] { "idle", "", "", "", "" };
	}

	public static boolean useOffline(String name) {
		return "ok".equals(EaglercraftOnlineNet.call("__eaglercraftOnlineAcctOffline", name));
	}

	public static void use(String id) {
		EaglercraftOnlineNet.call("__eaglercraftOnlineAcctUse", id);
	}

	/** Puts the account's name on the profile and the session (called at start and after a change). */
	public static void applyName() {
		String[] a = active();
		String name;
		if ("default".equals(a[0]) || a[1] == null || a[1].isEmpty()) {
			// back to the Eaglercraft Online profile: the name chosen in Edit Profile before an account was used
			String keep = EaglercraftOnlineNet.call("__eaglercraftOnlineGetKV", "profileName");
			name = keep != null && !keep.isEmpty() ? keep : EaglerProfile.username;
			EaglercraftOnlineNet.call("__eaglercraftOnlineSetKV", "profileName\t");
		} else {
			String keep = EaglercraftOnlineNet.call("__eaglercraftOnlineGetKV", "profileName");
			if (keep == null || keep.isEmpty()) {
				EaglercraftOnlineNet.call("__eaglercraftOnlineSetKV", "profileName\t" + EaglerProfile.username);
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
			mc.eaglercraftOnline$setSession(new Session(name, "1", "-", "legacy"));
		}
	}

	public static boolean inLauncher() {
		return "1".equals(EaglercraftOnlineNet.call("__eaglercraftOnlineInLauncher", ""));
	}

	public static void openLauncherAccounts() {
		EaglercraftOnlineNet.call("__eaglercraftOnlineOpenAccounts", "");
	}

	/** true while the account in use brings its own skin (a Java account, or the launcher's profile), so it can't be changed */
	public static boolean skinLocked() {
		return lockedSkin;
	}

	private static String lastRev = "";
	private static String lastSkin = "";
	private static boolean lockedSkin = false;
	private static int skinWait = 0;

	/** Called every tick on the menus: picks up account and skin changes from the launcher or the account screens. */
	public static void tick() {
		String rev = EaglercraftOnlineNet.call("__eaglercraftOnlineAcctRev", "");
		if (rev == null) return;
		boolean changed = !rev.equals(lastRev);
		if (!changed && (skinWait <= 0 || --skinWait % 20 != 0)) return;
		lastRev = rev;
		if (changed) {
			applyName();
			skinWait = 400; // the skin can arrive a few seconds later
		}
		String sk = EaglercraftOnlineNet.call("__eaglercraftOnlineAcctSkin", "");
		if (sk == null) sk = "";
		if (sk.isEmpty()) {
			lockedSkin = false;
			return;
		}
		lockedSkin = true;
		skinWait = 0;
		if (sk.equals(lastSkin)) return;
		lastSkin = sk;
		applySkin(sk);
	}

	private static final String SKIN_NAME = "Account skin";

	private static void applySkin(String sk) {
		try {
			int bar = sk.indexOf('|');
			boolean slim = sk.startsWith("slim|");
			byte[] png = java.util.Base64.getDecoder().decode(sk.substring(bar + 1));
			net.lax1dude.eaglercraft.opengl.ImageData img = net.lax1dude.eaglercraft.opengl.ImageData.loadImageFile(png, "image/png");
			if (img == null) return;
			if (img.width == 64 && img.height == 32) {
				net.lax1dude.eaglercraft.opengl.ImageData n = new net.lax1dude.eaglercraft.opengl.ImageData(64, 64, true);
				net.lax1dude.eaglercraft.profile.SkinConverter.convert64x32to64x64(img, n);
				img = n;
			}
			if (img.width != 64 || img.height != 64) return;
			byte[] raw = new byte[16384];
			for (int i = 0, j, k; i < 4096; ++i) {
				j = i << 2;
				k = img.pixels[i];
				raw[j] = (byte) (k >>> 24);
				raw[j + 1] = (byte) (k >>> 16);
				raw[j + 2] = (byte) (k >>> 8);
				raw[j + 3] = (byte) (k & 0xFF);
			}
			for (int y = 20; y < 32; ++y) {
				for (int x = 16; x < 40; ++x) {
					raw[(y << 8) | (x << 2)] = (byte) 0xff;
				}
			}
			java.util.List<net.lax1dude.eaglercraft.profile.GuiScreenEditProfile.CustomSkin> list = net.lax1dude.eaglercraft.profile.GuiScreenEditProfile.customSkins;
			for (int i = list.size() - 1; i >= 0; --i) {
				if (SKIN_NAME.equals(list.get(i).name)) list.remove(i);
			}
			int idx = net.lax1dude.eaglercraft.profile.GuiScreenEditProfile.addCustomSkin(SKIN_NAME, raw);
			list.get(idx).model = slim ? net.lax1dude.eaglercraft.profile.SkinModel.ALEX : net.lax1dude.eaglercraft.profile.SkinModel.STEVE;
			net.lax1dude.eaglercraft.profile.GuiScreenEditProfile.customSkinId = idx;
			EaglerProfile.customSkinId = idx;
			EaglerProfile.presetSkinId = -1;
			net.lax1dude.eaglercraft.profile.ServerSkinCache.needReloadClientSkin = true;
			try {
				EaglerProfile.save();
			} catch (Throwable t) {
			}
		} catch (Throwable t) {
			// a bad or missing skin keeps the current one
		}
	}
}
