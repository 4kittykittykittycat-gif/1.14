package eaglercraftonline;

import java.util.List;

import net.lax1dude.eaglercraft.EagRuntime;
import net.minecraft.client.gui.AbstractGui;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.text.StringTextComponent;

/**
 * Eaglercraft Online: Edit Profile > Sign in with Microsoft. Pick how you play: your Eaglercraft Online profile
 * (name and skin from Edit Profile), Java (Microsoft) or Offline. Accounts are
 * shared with the launcher and every version, and there is no sign out.
 */
public class AccountsScreen extends Screen {
	private final Screen parent;
	private List<String[]> accounts;
	private String note = "";
	private int noteColor = 0xA0A0A0;

	public AccountsScreen(Screen parent) {
		super(new StringTextComponent("Accounts"));
		this.parent = parent;
	}

	static String kindName(String k) {
		if ("java".equals(k)) return "Java";
		if ("offline".equals(k)) return "Offline";
		if ("profile".equals(k)) return "Eaglercraft Online profile";
		return "Eaglercraft Online profile";
	}

	private boolean launcherMode;

	protected void init() {
		this.accounts = EaglercraftOnlineAccounts.list();
		int cx = this.width / 2;
		this.launcherMode = EaglercraftOnlineAccounts.inLauncher();
		if (this.launcherMode) {
			// inside the launcher, the account is picked on its Accounts page and comes to the game from there
			this.addButton(new Button(cx - 100, this.height / 2 + 4, 200, 20, "Open Accounts in the launcher", (b) -> {
				EaglercraftOnlineAccounts.openLauncherAccounts();
			}));
			this.addButton(new Button(cx - 100, this.height - 26, 200, 20, I18n.format("gui.done"), (b) -> this.mc.displayGuiScreen(this.parent)));
			return;
		}
		int y = 46;
		// top to bottom: default, Java, Bedrock, Offline
		this.addButton(new Button(cx - 100, y, 200, 20, "Use my Eaglercraft Online profile", (b) -> {
			EaglercraftOnlineAccounts.use("default");
			EaglercraftOnlineAccounts.applyName();
			this.done("Using your Eaglercraft Online profile name and skin");
		}));
		this.addButton(new Button(cx - 100, y + 24, 200, 20, "Login with Java", (b) -> {
			this.mc.displayGuiScreen(new SignInScreen(this, "java"));
		}));
		this.addButton(new Button(cx - 100, y + 48, 200, 20, "Login with Offline", (b) -> {
			this.mc.displayGuiScreen(new OfflineScreen(this));
		}));
		int ay = y + 84;
		int shown = 0;
		for (final String[] a : this.accounts) {
			if (ay + 20 > this.height - 30 || shown >= 6) break;
			boolean on = "1".equals(a[3]);
			this.addButton(new Button(cx - 100, ay, 200, 20, (on ? "\u00a7a" : "") + a[2] + " \u00a77(" + kindName(a[1]) + ")", (b) -> {
				EaglercraftOnlineAccounts.use(a[0]);
				EaglercraftOnlineAccounts.applyName();
				this.done("Playing as " + a[2]);
			}));
			ay += 22;
			++shown;
		}
		this.addButton(new Button(cx - 100, this.height - 26, 200, 20, I18n.format("gui.done"), (b) -> this.mc.displayGuiScreen(this.parent)));
	}

	void done(String msg) {
		this.note = msg;
		this.noteColor = 0x55FF55;
		this.buttons.clear();
		this.children.clear();
		this.init();
	}

	public void onClose() {
		this.mc.displayGuiScreen(this.parent);
	}

	public void render(int mx, int my, float pt) {
		this.renderBackground();
		this.drawCenteredString(this.font, this.title.getFormattedText(), this.width / 2, 12, 0xFFFFFF);
		if (this.launcherMode) {
			String[] a = EaglercraftOnlineAccounts.active();
			String who = "default".equals(a[0]) || a[1] == null || a[1].isEmpty() ? "Playing with your Eaglercraft Online profile" : "Playing as " + a[1] + " (" + kindName(a[0]) + ")";
			this.drawCenteredString(this.font, who, this.width / 2, this.height / 2 - 34, 0xB070C0);
			this.drawCenteredString(this.font, "\u00a77Your account is chosen on the launcher's Accounts page.", this.width / 2, this.height / 2 - 18, 0xFFFFFF);
			super.render(mx, my, pt);
			return;
		}
		String[] a = EaglercraftOnlineAccounts.active();
		String who = "default".equals(a[0]) ? "Playing with your Eaglercraft Online profile" : "Playing as " + a[1] + " (" + kindName(a[0]) + ")";
		this.drawCenteredString(this.font, who, this.width / 2, 28, 0xB070C0);
		if (!this.accounts.isEmpty()) {
			this.drawCenteredString(this.font, "\u00a77Your accounts", this.width / 2, 46 + 72, 0xFFFFFF);
		}
		if (!this.note.isEmpty()) {
			this.drawCenteredString(this.font, this.note, this.width / 2, this.height - 40, this.noteColor);
		}
		super.render(mx, my, pt);
	}

	/** microsoft.com/link with a code. */
	public static class SignInScreen extends Screen {
		private final AccountsScreen parent;
		private final String kind;
		private String[] st = new String[] { "busy", "", "", "Getting a code from Microsoft...", "" };
		private boolean opened;

		public SignInScreen(AccountsScreen parent, String kind) {
			super(new StringTextComponent("Login with " + kindName(kind)));
			this.parent = parent;
			this.kind = kind;
		}

		protected void init() {
			if (this.buttons.isEmpty() && !this.opened) {
				EaglercraftOnlineAccounts.start(this.kind);
				this.opened = true;
			}
			int cx = this.width / 2, cy = this.height / 2;
			this.addButton(new Button(cx - 100, cy + 18, 200, 20, "Open microsoft.com/link", (b) -> {
				if ("wait".equals(this.st[0])) {
					EagRuntime.openLink(this.st[2] + (this.st[2].contains("?") ? "&" : "?") + "otc=" + this.st[1]);
				}
			}));
			this.addButton(new Button(cx - 100, cy + 42, 98, 20, "Copy code", (b) -> {
				if ("wait".equals(this.st[0])) EaglercraftOnlineNet.call("__eaglercraftOnlineCopy", this.st[1]);
			}));
			this.addButton(new Button(cx + 2, cy + 42, 98, 20, I18n.format("gui.cancel"), (b) -> {
				EaglercraftOnlineAccounts.cancel();
				this.mc.displayGuiScreen(this.parent);
			}));
		}

		public void tick() {
			this.st = EaglercraftOnlineAccounts.state();
			if ("done".equals(this.st[0])) {
				EaglercraftOnlineAccounts.cancel();
				EaglercraftOnlineAccounts.applyName();
				this.mc.displayGuiScreen(this.parent);
				this.parent.done("Signed in as " + this.st[4] + " (" + kindName(this.kind) + ")");
			}
		}

		public void onClose() {
			EaglercraftOnlineAccounts.cancel();
			this.mc.displayGuiScreen(this.parent);
		}

		public void render(int mx, int my, float pt) {
			this.renderBackground();
			int cx = this.width / 2, cy = this.height / 2;
			this.drawCenteredString(this.font, this.title.getFormattedText(), cx, cy - 66, 0xFFFFFF);
			if ("wait".equals(this.st[0])) {
				this.drawCenteredString(this.font, "Go to \u00a7fmicrosoft.com/link\u00a77 and enter this code:", cx, cy - 46, 0xA0A0A0);
				int w = this.font.getStringWidth(this.st[1]) * 2 + 24;
				AbstractGui.fill(cx - w / 2, cy - 32, cx + w / 2, cy + 4, 0xFF7B4DFF);
				AbstractGui.fill(cx - w / 2 + 1, cy - 31, cx + w / 2 - 1, cy + 3, 0xE0202028);
				com.mojang.blaze3d.platform.GlStateManager.pushMatrix();
				com.mojang.blaze3d.platform.GlStateManager.translatef((float) cx, (float) (cy - 22), 0.0F);
				com.mojang.blaze3d.platform.GlStateManager.scalef(2.0F, 2.0F, 1.0F);
				this.drawCenteredString(this.font, this.st[1], 0, 0, 0xFFFFFF);
				com.mojang.blaze3d.platform.GlStateManager.popMatrix();
				this.drawCenteredString(this.font, "\u00a78This continues by itself once you've signed in", cx, cy + 68, 0xFFFFFF);
			} else if ("error".equals(this.st[0])) {
				this.drawCenteredString(this.font, this.st[3], cx, cy - 30, 0xFF5555);
			} else {
				this.drawCenteredString(this.font, this.st[3].isEmpty() ? "Please wait..." : this.st[3], cx, cy - 30, 0xA0A0A0);
			}
			super.render(mx, my, pt);
		}
	}

	public static class OfflineScreen extends Screen {
		private final AccountsScreen parent;
		private TextFieldWidget field;
		private String error = "";

		public OfflineScreen(AccountsScreen parent) {
			super(new StringTextComponent("Login with Offline"));
			this.parent = parent;
		}

		protected void init() {
			this.mc.keyboardListener.enableRepeatEvents(true);
			int cx = this.width / 2, cy = this.height / 2;
			this.field = new TextFieldWidget(this.font, cx - 100, cy - 20, 200, 20, "Username");
			this.field.setMaxStringLength(16);
			this.field.setText(net.lax1dude.eaglercraft.profile.EaglerProfile.username);
			this.field.setFocused2(true);
			this.children.add(this.field);
			this.setFocused(this.field);
			this.addButton(new Button(cx - 100, cy + 10, 98, 20, "Use", (b) -> this.save()));
			this.addButton(new Button(cx + 2, cy + 10, 98, 20, I18n.format("gui.cancel"), (b) -> this.mc.displayGuiScreen(this.parent)));
		}

		private void save() {
			if (!EaglercraftOnlineAccounts.useOffline(this.field.getText().trim())) {
				this.error = "3 to 16 letters, numbers or _";
				return;
			}
			EaglercraftOnlineAccounts.applyName();
			this.mc.displayGuiScreen(this.parent);
			this.parent.done("Playing offline as " + this.field.getText().trim());
		}

		public boolean keyPressed(int key, int scan, int mods) {
			if (key == 257 || key == 335) {
				this.save();
				return true;
			}
			return super.keyPressed(key, scan, mods);
		}

		public void tick() {
			this.field.tick();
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
			this.drawCenteredString(this.font, "\u00a77Cracked servers only. Premium servers need Java.", this.width / 2, this.height / 2 - 36, 0xFFFFFF);
			this.field.render(mx, my, pt);
			if (!this.error.isEmpty()) this.drawCenteredString(this.font, this.error, this.width / 2, this.height / 2 + 36, 0xFF5555);
			super.render(mx, my, pt);
		}
	}
}
