package eaglercraftonline;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.client.network.play.NetworkPlayerInfo;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.text.StringTextComponent;

/** Realms > Players & Bans: kick, ban, unban, and reset a guest's Secure Mode login. */
public class RealmPlayersScreen extends Screen {
	private final Screen parent;
	private List<String> lastGuests = new ArrayList<>();
	private List<String> lastBans = new ArrayList<>();
	private int ticks = 0;
	private static final int ROWS = 5, BAN_ROWS = 4;

	public RealmPlayersScreen(Screen parent) {
		super(new StringTextComponent("Players & Bans"));
		this.parent = parent;
	}

	private List<String> guests() {
		List<String> out = new ArrayList<>();
		if (this.mc.getConnection() == null || this.mc.player == null) return out;
		String me = this.mc.player.getGameProfile().getName();
		for (NetworkPlayerInfo i : this.mc.getConnection().getPlayerInfoMap()) {
			String n = i.getGameProfile().getName();
			if (n != null && !n.equalsIgnoreCase(me)) out.add(n);
		}
		out.sort(String.CASE_INSENSITIVE_ORDER);
		return out;
	}

	protected void init() {
		this.buttons.clear();
		this.children.clear();
		this.lastGuests = guests();
		this.lastBans = new ArrayList<>(RealmHost.bans);
		int cx = this.width / 2, y = 52;
		for (int k = 0; k < Math.min(ROWS, this.lastGuests.size()); k++) {
			final String n = this.lastGuests.get(k);
			this.addButton(new Button(cx + 2, y + k * 22, 44, 20, "Kick", (b) -> RealmHost.hostCommand("kick " + n)));
			this.addButton(new Button(cx + 48, y + k * 22, 44, 20, "\u00a7cBan", (b) -> { RealmHost.hostCommand("ban " + n); askBans(); }));
			this.addButton(new Button(cx + 94, y + k * 22, 64, 20, "Reset login", (b) -> RealmHost.hostCommand("reset " + n)));
		}
		int by = y + Math.max(1, Math.min(ROWS, this.lastGuests.size())) * 22 + 26;
		for (int k = 0; k < Math.min(BAN_ROWS, this.lastBans.size()); k++) {
			final String n = this.lastBans.get(k);
			this.addButton(new Button(cx + 48, by + k * 22, 110, 20, "Unban", (b) -> { RealmHost.hostCommand("unban " + n); askBans(); }));
		}
		this.addButton(new Button(cx - 100, this.height - 28, 200, 20, I18n.format("gui.done"), (b) -> this.mc.displayGuiScreen(this.parent)));
	}

	private void askBans() {
		RealmHost.hostCommand("bans");
	}

	public void tick() {
		if (this.ticks++ == 0 || this.ticks % 100 == 0) askBans();
		if (!guests().equals(this.lastGuests) || !RealmHost.bans.equals(this.lastBans)) this.init();
	}

	public void onClose() {
		this.mc.displayGuiScreen(this.parent);
	}

	public void render(int mx, int my, float pt) {
		this.renderBackground();
		int cx = this.width / 2, y = 52;
		this.drawCenteredString(this.font, this.title.getFormattedText(), cx, 16, 0xFFFFFF);
		this.drawCenteredString(this.font, "\u00a77Reset login lets a guest who forgot their password /register again.", cx, 30, 0xFFFFFF);
		this.drawString(this.font, "\u00a7lIn your realm", cx - 158, y - 12, 0xFFFFFF);
		if (this.lastGuests.isEmpty()) {
			this.drawString(this.font, "\u00a77Nobody has joined yet.", cx - 158, y + 6, 0xFFFFFF);
		}
		for (int k = 0; k < Math.min(ROWS, this.lastGuests.size()); k++) {
			this.drawString(this.font, this.lastGuests.get(k), cx - 158, y + k * 22 + 6, 0xFFFFFF);
		}
		if (this.lastGuests.size() > ROWS) this.drawString(this.font, "\u00a78+" + (this.lastGuests.size() - ROWS) + " more: /realm kick|ban|reset <name>", cx - 158, y + ROWS * 22 + 2, 0xFFFFFF);
		int by = y + Math.max(1, Math.min(ROWS, this.lastGuests.size())) * 22 + 26;
		this.drawString(this.font, "\u00a7lBanned", cx - 158, by - 12, 0xFFFFFF);
		if (this.lastBans.isEmpty()) {
			this.drawString(this.font, "\u00a77Nobody is banned.", cx - 158, by + 6, 0xFFFFFF);
		}
		for (int k = 0; k < Math.min(BAN_ROWS, this.lastBans.size()); k++) {
			this.drawString(this.font, "\u00a7c" + this.lastBans.get(k), cx - 158, by + k * 22 + 6, 0xFFFFFF);
		}
		if (this.lastBans.size() > BAN_ROWS) this.drawString(this.font, "\u00a78+" + (this.lastBans.size() - BAN_ROWS) + " more: /realm unban <name>", cx - 158, by + BAN_ROWS * 22 + 2, 0xFFFFFF);
		super.render(mx, my, pt);
	}
}
