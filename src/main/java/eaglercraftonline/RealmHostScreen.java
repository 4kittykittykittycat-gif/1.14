package eaglercraftonline;

import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.text.StringTextComponent;

/** Pause menu > Realms: open this world as a Private (code) or Public (listed) realm. */
public class RealmHostScreen extends Screen {
	private final Screen parent;

	public RealmHostScreen(Screen parent) {
		super(new StringTextComponent("Realms"));
		this.parent = parent;
	}

	protected void init() {
		this.buttons.clear();
		this.children.clear();
		int cx = this.width / 2, cy = this.height / 2;
		if (RealmHost.isHosting()) {
			this.addButton(new Button(cx - 100, cy + 24, 98, 20, "Copy Code", (b) -> EaglercraftOnlineNet.call("__eaglercraftOnlineCopy", RealmHost.getCode().toLowerCase() + ".eaglerhost.xyz")));
			this.addButton(new Button(cx + 2, cy + 24, 98, 20, "Close Realm", (b) -> { RealmHost.stop(); this.init(); }));
			this.addButton(new Button(cx - 100, cy + 48, 200, 20, "Players & Bans", (b) -> this.mc.displayGuiScreen(new RealmPlayersScreen(this))));
		} else {
			this.addButton(new Button(cx - 100, cy - 30, 200, 20, secureLabel(), (b) -> {
				RealmHost.secureChoice = !RealmHost.secureChoice;
				b.setMessage(secureLabel());
			}));
			this.addButton(new Button(cx - 100, cy + 14, 98, 20, "Private", (b) -> { RealmHost.start(false, RealmHost.secureChoice); this.init(); }));
			this.addButton(new Button(cx + 2, cy + 14, 98, 20, "Public", (b) -> { RealmHost.start(true, RealmHost.secureChoice); this.init(); }));
		}
		this.addButton(new Button(cx - 100, this.height / 4 + 120 + 24 > this.height - 26 ? this.height - 26 : this.height / 4 + 144, 200, 20, I18n.format("gui.done"), (b) -> this.mc.displayGuiScreen(this.parent)));
	}

	private static String secureLabel() {
		return "Secure Mode: " + (RealmHost.secureChoice ? "\u00a7aON" : "\u00a7cOFF");
	}

	private boolean wasHosting;

	public void tick() {
		if (RealmHost.isHosting() != this.wasHosting) {
			this.wasHosting = RealmHost.isHosting();
			this.init();
		}
	}

	public void onClose() {
		this.mc.displayGuiScreen(this.parent);
	}

	public void render(int mx, int my, float pt) {
		this.renderBackground();
		int cx = this.width / 2, cy = this.height / 2;
		this.drawCenteredString(this.font, this.title.getFormattedText(), cx, 20, 0xFFFFFF);
		if (RealmHost.isHosting()) {
			String code = RealmHost.getCode();
			this.drawCenteredString(this.font, RealmHost.isSecure() ? "\u00a7aSecure Mode on \u00a77- players must /register or /login" : "\u00a7eSecure Mode off", cx, cy - 66, 0xFFFFFF);
			this.drawCenteredString(this.font, RealmHost.isPublic() ? "\u00a7aPublic realm \u00a77- anyone can find it in Realms" : "\u00a7ePrivate realm \u00a77- only people with the code can join", cx, cy - 52, 0xFFFFFF);
			if (code.isEmpty()) {
				this.drawCenteredString(this.font, "\u00a77Opening...", cx, cy - 22, 0xFFFFFF);
			} else {
				com.mojang.blaze3d.platform.GlStateManager.pushMatrix();
				com.mojang.blaze3d.platform.GlStateManager.translatef((float) cx, (float) (cy - 30), 0.0F);
				com.mojang.blaze3d.platform.GlStateManager.scalef(3.0F, 3.0F, 1.0F);
				this.drawCenteredString(this.font, code.toLowerCase(), 0, 0, 0xFFFFFF);
				com.mojang.blaze3d.platform.GlStateManager.popMatrix();
			}
			this.drawCenteredString(this.font, "\u00a77Players: \u00a7f" + RealmHost.players() + "\u00a77   Any version can join, Java too: \u00a7f" + (code.isEmpty() ? "..." : code.toLowerCase() + ".eaglerhost.xyz"), cx, cy + 4, 0xFFFFFF);
		} else {
			this.drawCenteredString(this.font, "Let friends on any version join this world", cx, cy - 70, 0xFFFFFF);
			this.drawCenteredString(this.font, "\u00a77Private: share a code.   Public: listed in everyone's Realms.", cx, cy - 56, 0xFFFFFF);
			this.drawCenteredString(this.font, RealmHost.secureChoice
					? "\u00a77Players /register once, then /login each time. Accounts stay with this world."
					: "\u00a7eAnyone can join as any name. Turn Secure Mode on for public realms.", cx, cy - 6, 0xFFFFFF);
			if (!RealmHost.getError().isEmpty()) this.drawCenteredString(this.font, "\u00a7c" + RealmHost.getError(), cx, cy + 42, 0xFFFFFF);
		}
		super.render(mx, my, pt);
	}
}
