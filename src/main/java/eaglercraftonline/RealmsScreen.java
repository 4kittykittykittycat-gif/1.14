package eaglercraftonline;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.platform.GlStateManager;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.AbstractGui;
import net.minecraft.client.gui.screen.ConnectingScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.client.gui.widget.list.ExtendedList;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.StringTextComponent;

/** Main menu > Realms: join with a code, or pick a public realm. Realms only show a code, never a world name. */
public class RealmsScreen extends Screen {
	private static final ResourceLocation ICON = new ResourceLocation("textures/misc/unknown_server.png");
	private final Screen parent;
	private RealmList list;
	private Button joinButton;
	private String lastText = null;
	private int refresh = 0;

	public RealmsScreen(Screen parent) {
		super(new StringTextComponent("Realms"));
		this.parent = parent;
	}

	static String modeName(String m) {
		if (m == null || m.isEmpty()) return "Survival";
		return Character.toUpperCase(m.charAt(0)) + m.substring(1);
	}

	protected void init() {
		this.list = new RealmList(this.mc, this.width, this.height, 48, this.height - 64, 36);
		this.children.add(this.list);
		int cx = this.width / 2;
		this.joinButton = this.addButton(new Button(cx - 154, this.height - 52, 150, 20, "Join Realm", (b) -> this.joinSelected()));
		this.addButton(new Button(cx + 4, this.height - 52, 150, 20, "Join with Code", (b) -> this.mc.displayGuiScreen(new CodeScreen(this))));
		this.addButton(new Button(cx - 154, this.height - 28, 150, 20, I18n.format("selectServer.refresh"), (b) -> { this.lastText = null; this.refresh = 0; EaglercraftOnlineNet.call("__eaglercraftOnlineRealmList", ""); }));
		this.addButton(new Button(cx + 4, this.height - 28, 150, 20, I18n.format("gui.back"), (b) -> this.mc.displayGuiScreen(this.parent)));
		this.lastText = null;
		this.reload();
	}

	private void reload() {
		String t = EaglercraftOnlineNet.call("__eaglercraftOnlineRealmList", "");
		if (t == null) t = "";
		if (t.equals(this.lastText)) return;
		this.lastText = t;
		String sel = this.list.getSelected() != null ? this.list.getSelected().code : null;
		this.list.clear();
		for (String line : t.split("\n")) {
			String[] p = line.split("\t", -1);
			if (p.length >= 5 && !p[0].isEmpty()) {
				Entry e = new Entry(p[0], p[1], p[2], p[3], p[4], p.length > 5 && "1".equals(p[5]), p.length > 6 ? p[6] : "");
				this.list.add(e);
				if (p[0].equals(sel)) this.list.setSelected(e);
			}
		}
	}

	void joinSelected() {
		Entry e = this.list.getSelected();
		if (e != null) join(this.mc, this, e.code);
	}

	static void join(Minecraft mc, Screen back, String code) {
		String addr = RealmHost.joinAddress(code);
		if (addr.isEmpty()) return;
		mc.displayGuiScreen(new ConnectingScreen(back, mc, new ServerData("Realm " + code.toUpperCase(), addr, false)));
	}

	public void tick() {
		if (++this.refresh % 20 == 0) this.reload();
		this.joinButton.active = this.list.getSelected() != null;
	}

	public void onClose() {
		this.mc.displayGuiScreen(this.parent);
	}

	public void render(int mx, int my, float pt) {
		this.renderBackground();
		this.list.render(mx, my, pt);
		this.drawCenteredString(this.font, this.title.getFormattedText(), this.width / 2, 14, 0xFFFFFF);
		this.drawCenteredString(this.font, "\u00a77Public realms from every version. Open your own from a world's pause menu.", this.width / 2, 28, 0xFFFFFF);
		if (this.list.children().isEmpty()) {
			this.drawCenteredString(this.font, "No public realms right now", this.width / 2, this.height / 2 - 16, 0xFFFFFF);
			this.drawCenteredString(this.font, "\u00a77Got a code? Use Join with Code.", this.width / 2, this.height / 2, 0xFFFFFF);
		}
		super.render(mx, my, pt);
	}

	private static final java.util.Map<String, ResourceLocation> ICONS = new java.util.HashMap<>();

	/** The realm's world snapshot (32x32 RGB, base64) as a texture, cached per code+picture. Null if none. */
	static ResourceLocation iconTexture(String code, String b64) {
		if (b64 == null || b64.isEmpty()) return null;
		String key = code + ":" + b64.hashCode();
		ResourceLocation cached = ICONS.get(key);
		if (cached != null) return cached;
		try {
			byte[] px = java.util.Base64.getDecoder().decode(b64);
			if (px.length != 32 * 32 * 3) return null;
			net.minecraft.client.renderer.texture.NativeImage img = new net.minecraft.client.renderer.texture.NativeImage(32, 32, false);
			for (int y = 0; y < 32; y++) {
				for (int x = 0; x < 32; x++) {
					int o = (y * 32 + x) * 3;
					img.setPixelRGBA(x, y, 0xFF000000 | ((px[o + 2] & 0xFF) << 16) | ((px[o + 1] & 0xFF) << 8) | (px[o] & 0xFF));
				}
			}
			ResourceLocation loc = new ResourceLocation("eaglercraftonline", "realm_icon/" + Integer.toHexString(key.hashCode()));
			Minecraft.getInstance().getTextureManager().loadTexture(loc, new net.minecraft.client.renderer.texture.DynamicTexture(img));
			ICONS.put(key, loc);
			return loc;
		} catch (Throwable t) {
			return null;
		}
	}

	static void drawLock(int x, int y) {
		AbstractGui.fill(x + 21, y + 17, x + 30, y + 18, 0xFF404040);
		AbstractGui.fill(x + 22, y + 13, x + 24, y + 18, 0xFF404040);
		AbstractGui.fill(x + 27, y + 13, x + 29, y + 18, 0xFF404040);
		AbstractGui.fill(x + 22, y + 12, x + 29, y + 14, 0xFF404040);
		AbstractGui.fill(x + 20, y + 18, x + 31, y + 27, 0xFF303030);
		AbstractGui.fill(x + 21, y + 19, x + 30, y + 26, 0xFFE8B830);
		AbstractGui.fill(x + 25, y + 21, x + 26, y + 24, 0xFF6A4A10);
	}

	/** A little world picture (sky, sun, grass, dirt) tinted per realm, with a padlock for Secure realms. */
	static void drawIcon(int x, int y, String code, boolean secure) {
		int h = code.hashCode();
		int[] skies = { 0xFF6FA8FF, 0xFF7FB8F0, 0xFFF0A070, 0xFF8890E8, 0xFF60C0D8 };
		int sky = skies[(h & 0x7FFFFFFF) % skies.length];
		AbstractGui.fill(x, y, x + 32, y + 32, 0xFF000000);
		AbstractGui.fill(x + 1, y + 1, x + 31, y + 19, sky);
		AbstractGui.fill(x + 1, y + 1, x + 31, y + 6, (sky & 0x00FFFFFF) | 0xFF000000 ^ 0x00101010);
		int sx = 5 + ((h >>> 3) & 15);
		AbstractGui.fill(x + sx, y + 4, x + sx + 5, y + 9, 0xFFFFF070);
		AbstractGui.fill(x + 1, y + 19, x + 31, y + 23, 0xFF5DA832);
		AbstractGui.fill(x + 1, y + 23, x + 31, y + 31, 0xFF8B5A2B);
		for (int i = 0; i < 6; i++) {
			int px = 2 + (((h >>> (i * 4)) & 0xF) * 27 / 15), py = 24 + ((h >>> (i * 3 + 2)) & 5);
			AbstractGui.fill(x + px, y + py, x + px + 2, y + py + 1, 0xFF6E4520);
		}
		for (int i = 0; i < 5; i++) {
			int gx = 2 + i * 6 + ((h >>> i) & 2);
			AbstractGui.fill(x + gx, y + 18, x + gx + 2, y + 19, 0xFF4C8E28);
		}
		if (secure) {
			AbstractGui.fill(x + 21, y + 17, x + 30, y + 18, 0xFF404040);
			AbstractGui.fill(x + 22, y + 13, x + 24, y + 18, 0xFF404040);
			AbstractGui.fill(x + 27, y + 13, x + 29, y + 18, 0xFF404040);
			AbstractGui.fill(x + 22, y + 12, x + 29, y + 14, 0xFF404040);
			AbstractGui.fill(x + 20, y + 18, x + 31, y + 27, 0xFF303030);
			AbstractGui.fill(x + 21, y + 19, x + 30, y + 26, 0xFFE8B830);
			AbstractGui.fill(x + 25, y + 21, x + 26, y + 24, 0xFF6A4A10);
		}
	}

	class RealmList extends ExtendedList<Entry> {
		RealmList(Minecraft mc, int w, int h, int top, int bottom, int slot) {
			super(mc, w, h, top, bottom, slot);
		}

		void clear() {
			this.clearEntries();
		}

		void add(Entry e) {
			this.addEntry(e);
		}

		public int getRowWidth() {
			return 305;
		}

		protected int getScrollbarPosition() {
			return this.width / 2 + 164;
		}

		protected boolean isFocused() {
			return RealmsScreen.this.getFocused() == this;
		}
	}

	class Entry extends ExtendedList.AbstractListEntry<Entry> {
		final String code, version, mode, players, max;
		final boolean secure;
		private long lastClick;

		final String icon;
		private ResourceLocation iconTex = null;
		private boolean iconTried = false;

		Entry(String code, String version, String mode, String players, String max, boolean secure, String icon) {
			this.secure = secure;
			this.icon = icon;
			this.code = code;
			this.version = version;
			this.mode = mode;
			this.players = players;
			this.max = max;
		}

		public void render(int idx, int top, int left, int width, int height, int mx, int my, boolean hover, float pt) {
			Minecraft mc = RealmsScreen.this.mc;
			if (!this.iconTried) {
				this.iconTried = true;
				this.iconTex = iconTexture(this.code, this.icon);
			}
			if (this.iconTex != null) {
				mc.getTextureManager().bindTexture(this.iconTex);
				GlStateManager.color4f(1.0F, 1.0F, 1.0F, 1.0F);
				AbstractGui.blit(left, top, 0.0F, 0.0F, 32, 32, 32, 32);
				if (this.secure) drawLock(left, top);
			} else {
				drawIcon(left, top, this.code, this.secure);
			}
			mc.fontRenderer.drawString("Realm " + this.code.toLowerCase(), (float) (left + 35), (float) (top + 1), 0xFFFFFF);
			mc.fontRenderer.drawString("\u00a77" + this.version + "  \u00b7  " + modeName(this.mode), (float) (left + 35), (float) (top + 12), 0xFFFFFF);
			mc.fontRenderer.drawString((this.secure ? "\u00a7aSecure \u00a78\u00b7 " : "\u00a76Not secure \u00a78\u00b7 ") + "\u00a78" + this.code.toLowerCase() + ".eaglerhost.xyz", (float) (left + 35), (float) (top + 23), 0xFFFFFF);
			String pl = "\u00a77" + this.players + "\u00a78/\u00a77" + this.max;
			mc.fontRenderer.drawString(pl, (float) (left + width - 15 - mc.fontRenderer.getStringWidth(pl)), (float) (top + 1), 0xFFFFFF);
			AbstractGui.fill(left + width - 12, top + 3, left + width - 10, top + 8, 0xFF55FF55);
			AbstractGui.fill(left + width - 9, top + 1, left + width - 7, top + 8, 0xFF55FF55);
			AbstractGui.fill(left + width - 6, top - 1, left + width - 4, top + 8, 0xFF55FF55);
		}

		public boolean mouseClicked(double mx, double my, int button) {
			RealmsScreen.this.list.setSelected(this);
			if (System.currentTimeMillis() - this.lastClick < 250L) RealmsScreen.this.joinSelected();
			this.lastClick = System.currentTimeMillis();
			return true;
		}
	}

	/** Join with Code */
	public static class CodeScreen extends Screen {
		private final Screen parent;
		private TextFieldWidget field;
		private Button join;

		public CodeScreen(Screen parent) {
			super(new StringTextComponent("Join with Code"));
			this.parent = parent;
		}

		protected void init() {
			this.mc.keyboardListener.enableRepeatEvents(true);
			int cx = this.width / 2, cy = this.height / 2;
			this.field = new TextFieldWidget(this.font, cx - 100, cy - 10, 200, 20, "Realm code");
			this.field.setMaxStringLength(30);
			this.field.setFocused2(true);
			this.children.add(this.field);
			this.setFocused(this.field);
			this.join = this.addButton(new Button(cx - 100, cy + 22, 98, 20, "Join", (b) -> this.go()));
			this.addButton(new Button(cx + 2, cy + 22, 98, 20, I18n.format("gui.cancel"), (b) -> this.mc.displayGuiScreen(this.parent)));
		}

		private String code() {
			String t = this.field.getText().toLowerCase().trim();
			int dot = t.indexOf('.');
			if (dot > 0) t = t.substring(0, dot); // accept a pasted foxmap.eaglerhost.xyz too
			return t.replaceAll("[^a-z0-9]", "");
		}

		private void go() {
			if (this.code().length() >= 4) join(this.mc, this.parent, this.code());
		}

		public boolean keyPressed(int key, int scan, int mods) {
			if (key == 257 || key == 335) {
				this.go();
				return true;
			}
			return super.keyPressed(key, scan, mods);
		}

		public void tick() {
			this.field.tick();
			this.join.active = this.code().length() >= 4;
		}

		public void removed() {
			this.mc.keyboardListener.enableRepeatEvents(false);
		}

		public void onClose() {
			this.mc.displayGuiScreen(this.parent);
		}

		public void render(int mx, int my, float pt) {
			this.renderBackground();
			this.drawCenteredString(this.font, this.title.getFormattedText(), this.width / 2, this.height / 2 - 50, 0xFFFFFF);
			this.drawCenteredString(this.font, "\u00a77Type the code the host shared with you, like foxmap", this.width / 2, this.height / 2 - 34, 0xFFFFFF);
			this.field.render(mx, my, pt);
			super.render(mx, my, pt);
		}
	}
}
