package net.minecraft.client.gui.screen;

import com.google.common.base.Splitter;
import com.google.common.collect.Lists;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.network.ServerPinger;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

@OnlyIn(Dist.CLIENT)
public class MultiplayerScreen extends Screen {
    private static final Logger LOGGER = LogManager.getLogger();
    private final ServerPinger oldServerPinger = new ServerPinger();
    private final Screen parentScreen;
    protected ServerSelectionList serverListSelector;
    private ServerList savedServerList;
    private Button btnEditServer;
    private Button btnSelectServer;
    private Button btnDeleteServer;
    private String hoveringText;
    private ServerData selectedServer;
    private boolean initialized;

    public MultiplayerScreen(Screen parentScreen) {
        super(new TranslationTextComponent("multiplayer.title"));
        this.parentScreen = parentScreen;
    }

    protected void init() {
        super.init();
        this.mc.keyboardListener.enableRepeatEvents(true);
        if (this.initialized) {
            this.serverListSelector.updateSize(this.width, this.height, 32, this.height - 64);
        } else {
            this.initialized = true;
            this.savedServerList = new ServerList(this.mc);
            this.savedServerList.loadServerList();

            this.serverListSelector = new ServerSelectionList(this, this.mc, this.width, this.height, 32, this.height - 64, 36);
            this.serverListSelector.updateOnlineServers(this.savedServerList);
        }

        this.children.add(this.serverListSelector);
        // Eaglercraft Online: same Regions screen as 26.2 (Wisp region, Custom Wisp, LAN Relays)
        this.btnSelectServer = this.addButton(new Button(this.width / 2 - 154, this.height - 52, 100, 20, I18n.format("selectServer.select"), (p_214293_1_) -> {
            this.connectToSelected();
        }));
        this.addButton(new Button(this.width / 2 - 50, this.height - 52, 100, 20, I18n.format("selectServer.direct"), (p_214286_1_) -> {
            this.selectedServer = new ServerData(I18n.format("selectServer.defaultName"), "", false);
            this.mc.displayGuiScreen(new ServerListScreen(this::func_214290_d, this.selectedServer));
        }));
        this.addButton(new Button(this.width / 2 + 4 + 50, this.height - 52, 100, 20, I18n.format("selectServer.add"), (p_214288_1_) -> {
            this.selectedServer = new ServerData(I18n.format("selectServer.defaultName"), "", false);
            this.mc.displayGuiScreen(new AddServerScreen(this::func_214284_c, this.selectedServer));
        }));
        this.btnEditServer = this.addButton(new Button(this.width / 2 - 154, this.height - 28, 70, 20, I18n.format("selectServer.edit"), (p_214283_1_) -> {
            ServerSelectionList.Entry serverselectionlist$entry = this.serverListSelector.getSelected();
            if (serverselectionlist$entry instanceof ServerSelectionList.NormalEntry) {
                ServerData serverdata = ((ServerSelectionList.NormalEntry) serverselectionlist$entry).getServerData();
                this.selectedServer = new ServerData(serverdata.serverName, serverdata.serverIP, false);
                this.selectedServer.copyFrom(serverdata);
                this.mc.displayGuiScreen(new AddServerScreen(this::func_214292_b, this.selectedServer));
            }

        }));
        this.btnDeleteServer = this.addButton(new Button(this.width / 2 - 74, this.height - 28, 70, 20, I18n.format("selectServer.delete"), (p_214294_1_) -> {
            ServerSelectionList.Entry serverselectionlist$entry = this.serverListSelector.getSelected();
            if (serverselectionlist$entry instanceof ServerSelectionList.NormalEntry) {
                String s = ((ServerSelectionList.NormalEntry) serverselectionlist$entry).getServerData().serverName;
                if (s != null) {
                    ITextComponent itextcomponent = new TranslationTextComponent("selectServer.deleteQuestion");
                    ITextComponent itextcomponent1 = new TranslationTextComponent("selectServer.deleteWarning", s);
                    String s1 = I18n.format("selectServer.deleteButton");
                    String s2 = I18n.format("gui.cancel");
                    this.mc.displayGuiScreen(new ConfirmScreen(this::func_214285_a, itextcomponent, itextcomponent1, s1, s2));
                }
            }

        }));
        this.addButton(new Button(this.width / 2 + 4, this.height - 28, 70, 20, I18n.format("selectServer.refresh"), (p_214291_1_) -> {
            this.refreshServerList();
        }));
        this.addButton(new Button(this.width / 2 + 4 + 76, this.height - 28, 75, 20, I18n.format("gui.cancel"), (p_214289_1_) -> {
            this.mc.displayGuiScreen(this.parentScreen);
        }));
        this.func_214295_b();
    }

    // Eaglercraft Online: the Regions chip in the top-left corner, as in 26.2
    private boolean eaglercraftOnline$overChip(double mx, double my) {
        return mx >= 4 && mx < 4 + 142 && my >= 3 && my < 3 + 28;
    }

    private void eaglercraftOnline$renderRegionsChip(int mx, int my) {
        boolean hover = this.eaglercraftOnline$overChip(mx, my);
        fill(4, 3, 146, 31, hover ? 0xFFC8C8D8 : 0xFF6A6A7A);
        fill(5, 4, 145, 30, 0xD0202028);
        fill(4, 3, 6, 31, 0xFF7B4DFF);
        eaglercraftonline.RegionsScreen.drawGlobe(11, 12);
        this.drawString(this.font, "Regions", 27, 6, 0xA0A0A0);
        eaglercraftonline.RegionsScreen.drawFlag(27, 18);
        this.drawString(this.font, eaglercraftonline.RegionsScreen.currentName(), 44, 18, 0xFFFFFF);
    }

    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0 && this.eaglercraftOnline$overChip(mx, my)) {
            this.mc.getSoundHandler().play(net.minecraft.client.audio.SimpleSound.master(net.minecraft.util.SoundEvents.UI_BUTTON_CLICK, 1.0F));
            this.mc.displayGuiScreen(new eaglercraftonline.RegionsScreen(this));
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    public void tick() {
        super.tick();
        if (this.serverListSelector != null) this.serverListSelector.eaglercraftOnline$tick();

        this.oldServerPinger.pingPendingNetworks();
    }

    public void removed() {
        this.mc.keyboardListener.enableRepeatEvents(false);

        this.oldServerPinger.clearPendingNetworks();
    }

    private void refreshServerList() {
        this.mc.displayGuiScreen(new MultiplayerScreen(this.parentScreen));
    }

    private void func_214285_a(boolean p_214285_1_) {
        ServerSelectionList.Entry serverselectionlist$entry = this.serverListSelector.getSelected();
        if (p_214285_1_ && serverselectionlist$entry instanceof ServerSelectionList.NormalEntry) {
            this.savedServerList.func_217506_a(((ServerSelectionList.NormalEntry) serverselectionlist$entry).getServerData());
            this.savedServerList.saveServerList();
            this.serverListSelector.setSelected((ServerSelectionList.Entry) null);
            this.serverListSelector.updateOnlineServers(this.savedServerList);
        }

        this.mc.displayGuiScreen(this);
    }

    private void func_214292_b(boolean p_214292_1_) {
        ServerSelectionList.Entry serverselectionlist$entry = this.serverListSelector.getSelected();
        if (p_214292_1_ && serverselectionlist$entry instanceof ServerSelectionList.NormalEntry) {
            ServerData serverdata = ((ServerSelectionList.NormalEntry) serverselectionlist$entry).getServerData();
            serverdata.serverName = this.selectedServer.serverName;
            serverdata.serverIP = this.selectedServer.serverIP;
            serverdata.copyFrom(this.selectedServer);
            this.savedServerList.saveServerList();
            this.serverListSelector.updateOnlineServers(this.savedServerList);
        }

        this.mc.displayGuiScreen(this);
    }

    private void func_214284_c(boolean p_214284_1_) {
        if (p_214284_1_) {
            this.savedServerList.addServerData(this.selectedServer);
            this.savedServerList.saveServerList();
            this.serverListSelector.setSelected((ServerSelectionList.Entry) null);
            this.serverListSelector.updateOnlineServers(this.savedServerList);
        }

        this.mc.displayGuiScreen(this);
    }

    private void func_214290_d(boolean p_214290_1_) {
        if (p_214290_1_) {
            this.connectToServer(this.selectedServer);
        } else {
            this.mc.displayGuiScreen(this);
        }

    }

    public boolean keyPressed(int p_keyPressed_1_, int p_keyPressed_2_, int p_keyPressed_3_) {
        if (super.keyPressed(p_keyPressed_1_, p_keyPressed_2_, p_keyPressed_3_)) {
            return true;
        } else if (p_keyPressed_1_ == 294) {
            this.refreshServerList();
            return true;
        } else if (this.serverListSelector.getSelected() == null || p_keyPressed_1_ != 257 && p_keyPressed_1_ != 335) {
            return false;
        } else {
            this.connectToSelected();
            return true;
        }
    }

    public void render(int p_render_1_, int p_render_2_, float p_render_3_) {
        this.hoveringText = null;
        this.renderBackground();
        this.serverListSelector.render(p_render_1_, p_render_2_, p_render_3_);
        this.eaglercraftOnline$renderRegionsChip(p_render_1_, p_render_2_);
        this.drawCenteredString(this.font, this.title.getFormattedText(), this.width / 2, 20, 16777215);
        super.render(p_render_1_, p_render_2_, p_render_3_);
        if (this.hoveringText != null) {
            this.renderTooltip(Lists.newArrayList(Splitter.on("\n").split(this.hoveringText)), p_render_1_, p_render_2_);
        }

    }

    public void connectToSelected() {
        ServerSelectionList.Entry serverselectionlist$entry = this.serverListSelector.getSelected();
        if (serverselectionlist$entry instanceof ServerSelectionList.NormalEntry) {
            this.connectToServer(((ServerSelectionList.NormalEntry) serverselectionlist$entry).getServerData());
        }

    }

    private void connectToServer(ServerData server) {
        this.mc.displayGuiScreen(new ConnectingScreen(this, this.mc, server));
    }

    public void func_214287_a(ServerSelectionList.Entry p_214287_1_) {
        this.serverListSelector.setSelected(p_214287_1_);
        this.func_214295_b();
    }

    protected void func_214295_b() {
        this.btnSelectServer.active = false;
        this.btnEditServer.active = false;
        this.btnDeleteServer.active = false;
        ServerSelectionList.Entry serverselectionlist$entry = this.serverListSelector.getSelected();
        if (serverselectionlist$entry != null && !(serverselectionlist$entry instanceof ServerSelectionList.LanScanEntry) && !(serverselectionlist$entry instanceof ServerSelectionList.HeaderEntry)) {
            this.btnSelectServer.active = true;
            if (serverselectionlist$entry instanceof ServerSelectionList.NormalEntry && !((ServerSelectionList.NormalEntry) serverselectionlist$entry).isTopServer()) {
                this.btnEditServer.active = true;
                this.btnDeleteServer.active = true;
            }
        }

    }

    public ServerPinger getOldServerPinger() {
        return this.oldServerPinger;
    }

    public void setHoveringText(String p_146793_1_) {
        this.hoveringText = p_146793_1_;
    }

    public ServerList getServerList() {
        return this.savedServerList;
    }
}
