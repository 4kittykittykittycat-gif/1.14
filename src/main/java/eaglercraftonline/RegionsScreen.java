package eaglercraftonline;

import java.util.List;

import net.lax1dude.eaglercraft.sp.gui.ScreenRelay;
import net.minecraft.client.gui.AbstractGui;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.text.StringTextComponent;

/**
 * Eaglercraft Online: Multiplayer > Regions, the same screen as 26.2. Picks the Wisp server that Java
 * servers are joined through (shared with 26.2 by localStorage eaglercraftonline.wisp.url).
 */
public class RegionsScreen extends Screen {
	static final int CARD_W = 260;
	static final int CARD_H = 37;
	private final Screen parent;
	private List<String[]> regions;
	private int refreshTicks;

	public RegionsScreen(Screen parent) {
		super(new StringTextComponent("Regions"));
		this.parent = parent;
	}

	static String norm(String u) {
		String s = u == null ? "" : u.trim().toLowerCase();
		while (s.endsWith("/")) {
			s = s.substring(0, s.length() - 1);
		}
		return s;
	}

	static boolean isCurrent(String url) {
		return norm(url).equals(norm(EaglercraftOnlineNet.currentWisp()));
	}

	/** Name of the region in use, or "Custom Wisp". */
	public static String currentName() {
		String cur = EaglercraftOnlineNet.currentWisp();
		for (String[] r : EaglercraftOnlineNet.regions()) {
			if (norm(r[2]).equals(norm(cur))) {
				return r[1];
			}
		}
		return "Custom Wisp";
	}

	/** Small US flag, 14x8. */
	public static void drawFlag(int x, int y) {
		for (int i = 0; i < 8; ++i) {
			AbstractGui.fill(x, y + i, x + 14, y + i + 1, (i & 1) == 0 ? 0xFFD03030 : 0xFFFFFFFF);
		}
		AbstractGui.fill(x, y, x + 6, y + 4, 0xFF3C3B6E);
	}

	/** Small globe, 10x10. */
	public static void drawGlobe(int x, int y) {
		AbstractGui.fill(x + 2, y, x + 8, y + 10, 0xFF3D8BE0);
		AbstractGui.fill(x, y + 2, x + 10, y + 8, 0xFF3D8BE0);
		AbstractGui.fill(x + 1, y + 1, x + 9, y + 9, 0xFF3D8BE0);
		AbstractGui.fill(x + 2, y + 2, x + 5, y + 5, 0xFF4CC36A);
		AbstractGui.fill(x + 5, y + 5, x + 8, y + 8, 0xFF4CC36A);
	}

	private int cardX() {
		return this.width / 2 - CARD_W / 2;
	}

	private int cardY(int i) {
		return 56 + i * (CARD_H + 7);
	}

	protected void init() {
		this.regions = EaglercraftOnlineNet.regions();
		int cx = this.width / 2;
		this.addButton(new Button(cx - 154, this.height - 52, 150, 20, "Custom Wisp...", (b) -> {
			this.mc.displayGuiScreen(new CustomWispScreen(this));
		}));
		this.addButton(new Button(cx + 4, this.height - 52, 150, 20, "LAN Relays...", (b) -> {
			this.mc.displayGuiScreen(new ScreenRelay(this));
		}));
		this.addButton(new Button(cx - 100, this.height - 28, 200, 20, I18n.format("gui.done"), (b) -> {
			this.mc.displayGuiScreen(this.parent);
		}));
	}

	public void tick() {
		if (++this.refreshTicks % 40 == 0) {
			this.regions = EaglercraftOnlineNet.regions();
		}
	}

	public boolean mouseClicked(double mx, double my, int button) {
		if (button == 0) {
			for (int i = 0; i < this.regions.size(); ++i) {
				int x = cardX(), y = cardY(i);
				if (mx >= x && mx < x + CARD_W && my >= y && my < y + CARD_H) {
					EaglercraftOnlineNet.setWisp(this.regions.get(i)[2]);
					this.mc.getSoundHandler().play(net.minecraft.client.audio.SimpleSound.master(net.minecraft.util.SoundEvents.UI_BUTTON_CLICK, 1.0F));
					return true;
				}
			}
		}
		return super.mouseClicked(mx, my, button);
	}

	public void onClose() {
		this.mc.displayGuiScreen(this.parent);
	}

	public void render(int mouseX, int mouseY, float partialTicks) {
		this.renderBackground();
		String t = this.title.getFormattedText();
		int tw = this.font.getStringWidth(t) + 14;
		drawGlobe(this.width / 2 - tw / 2, 14);
		this.drawString(this.font, t, this.width / 2 - tw / 2 + 14, 15, 0xFFFFFF);
		this.drawCenteredString(this.font, "Java servers connect through this region. Pick the one closest to you.", this.width / 2, 31, 0xA0A0A0);
		for (int i = 0; i < this.regions.size(); ++i) {
			String[] r = this.regions.get(i);
			int x = cardX(), y = cardY(i);
			boolean sel = isCurrent(r[2]);
			boolean hover = mouseX >= x && mouseX < x + CARD_W && mouseY >= y && mouseY < y + CARD_H;
			int border = sel ? 0xFF3CCB7F : (hover ? 0xFFC8C8D8 : 0xFF8A8A9A);
			AbstractGui.fill(x, y, x + CARD_W, y + CARD_H, border);
			AbstractGui.fill(x + 1, y + 1, x + CARD_W - 1, y + CARD_H - 1, 0xC0302838);
			if (!sel) {
				AbstractGui.fill(x, y, x + 2, y + CARD_H, 0xFF7B4DFF);
			}
			drawFlag(x + 11, y + 9);
			this.drawString(this.font, r[1], x + 33, y + 8, 0xFFFFFF);
			this.drawString(this.font, "United States  \u00b7  Wisp", x + 33, y + 22, 0x9A9AAA);
			String players = ("-".equals(r[3]) ? "\u2013" : r[3]) + " players today";
			int pw = this.font.getStringWidth(players);
			this.drawString(this.font, players, x + CARD_W - 10 - pw, y + 22, 0x9A9AAA);
			AbstractGui.fill(x + CARD_W - 10 - pw - 8, y + 24, x + CARD_W - 10 - pw - 4, y + 28, 0xFF8A8AAA);
			if (sel) {
				String s = "Selected";
				this.drawString(this.font, s, x + CARD_W - 10 - this.font.getStringWidth(s), y + 8, 0x3CCB7F);
			}
		}
		super.render(mouseX, mouseY, partialTicks);
	}

	/** Custom Wisp... : any wss:// Wisp server. */
	public static class CustomWispScreen extends Screen {
		private final Screen parent;
		private TextFieldWidget field;
		private String error = "";

		public CustomWispScreen(Screen parent) {
			super(new StringTextComponent("Custom Wisp"));
			this.parent = parent;
		}

		protected void init() {
			this.mc.keyboardListener.enableRepeatEvents(true);
			this.field = new TextFieldWidget(this.font, this.width / 2 - 150, this.height / 2 - 20, 300, 20, "Wisp URL");
			this.field.setMaxStringLength(256);
			this.field.setText(isCustom() ? EaglercraftOnlineNet.currentWisp() : "wss://");
			this.field.setFocused2(true);
			this.children.add(this.field);
			this.setFocused(this.field);
			this.addButton(new Button(this.width / 2 - 154, this.height / 2 + 20, 150, 20, "Use", (b) -> this.save()));
			this.addButton(new Button(this.width / 2 + 4, this.height / 2 + 20, 150, 20, I18n.format("gui.cancel"), (b) -> this.mc.displayGuiScreen(this.parent)));
		}

		private static boolean isCustom() {
			String cur = EaglercraftOnlineNet.currentWisp();
			for (String[] r : EaglercraftOnlineNet.regions()) {
				if (norm(r[2]).equals(norm(cur))) {
					return false;
				}
			}
			return true;
		}

		private void save() {
			String u = this.field.getText().trim();
			String lc = u.toLowerCase();
			if (!(lc.startsWith("wss://") || lc.startsWith("ws://")) || u.length() < 8) {
				this.error = "A Wisp server starts with wss://";
				return;
			}
			EaglercraftOnlineNet.setWisp(u);
			this.mc.displayGuiScreen(this.parent);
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

		public void render(int mouseX, int mouseY, float partialTicks) {
			this.renderBackground();
			this.drawCenteredString(this.font, this.title.getFormattedText(), this.width / 2, this.height / 2 - 60, 0xFFFFFF);
			this.drawCenteredString(this.font, "Java servers will connect through this Wisp server.", this.width / 2, this.height / 2 - 44, 0xA0A0A0);
			this.field.render(mouseX, mouseY, partialTicks);
			if (!this.error.isEmpty()) {
				this.drawCenteredString(this.font, this.error, this.width / 2, this.height / 2 + 6, 0xFF5555);
			}
			super.render(mouseX, mouseY, partialTicks);
		}
	}
}
