package chromium.viaproxy;

import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import io.netty.util.AttributeKey;
import net.lenni0451.lambdaevents.EventHandler;
import net.raphimc.minecraftauth.MinecraftAuth;
import net.raphimc.minecraftauth.bedrock.BedrockAuthManager;
import net.raphimc.viabedrock.api.BedrockProtocolVersion;
import net.raphimc.viabedrock.protocol.data.ProtocolConstants;
import net.raphimc.viaproxy.ViaProxy;
import net.raphimc.viaproxy.plugins.ViaProxyPlugin;
import net.raphimc.viaproxy.plugins.events.ConnectEvent;
import net.raphimc.viaproxy.plugins.events.PreConnectEvent;
import net.raphimc.viaproxy.proxy.session.UserOptions;
import net.raphimc.viaproxy.saves.impl.accounts.BedrockAccount;
import net.raphimc.viaproxy.util.AddressUtil;

import java.io.File;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.Duration;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Chromium Client: lets the browser game (a Java client) join Bedrock servers through ViaProxy + ViaBedrock,
 * signed in with the player's own Bedrock account.
 *
 * The game connects (through Wisp) to an address like
 *   k3j9x2ab7q-19132.donutsmp.net.cc.140-82-13-220.sslip.io
 * where the first label is a one-time ticket and the port, the middle is the Bedrock server, and ".cc." starts the
 * proxy's own name. "p-19132.host.cc..." is a server-list ping (no account needed). The ticket is redeemed at the
 * Chromium account server for the player's Microsoft refresh token, and MinecraftAuth signs in exactly like the
 * Bedrock client (Xbox, PlayFab, Minecraft services session, multiplayer token) before ViaBedrock joins.
 *
 * plugins/ChromiumBedrock/config.txt:  api=https://chromiumclient.com  and  key=<BEDROCK_PROXY_KEY>
 */
public class ChromiumBedrock extends ViaProxyPlugin {

    private static final Pattern ADDR = Pattern.compile("^([a-z0-9]{10,24}|p|test)-(\\d{1,5})\\.(.+?)\\.cc\\..+$");
    private static final AttributeKey<String> TICKET = AttributeKey.valueOf("chromium_bedrock_ticket");
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
    private String api = "https://chromiumclient.com";
    private String key = "";

    @Override
    public void onEnable() {
        try {
            final File cfg = new File(this.getDataFolder(), "config.txt");
            if (!cfg.exists()) {
                Files.writeString(cfg.toPath(), "api=https://chromiumclient.com\nkey=\n");
            }
            for (final String line : Files.readAllLines(cfg.toPath())) {
                final int i = line.indexOf('=');
                if (i <= 0) continue;
                final String k = line.substring(0, i).trim(), v = line.substring(i + 1).trim();
                if (k.equals("api")) this.api = v.replaceAll("/+$", "");
                if (k.equals("key")) this.key = v;
            }
            final String envKey = System.getenv("BEDROCK_PROXY_KEY");
            if (envKey != null && !envKey.isBlank()) this.key = envKey.trim();
        } catch (Throwable t) {
            t.printStackTrace();
        }
        if (this.key.isEmpty()) System.err.println("[ChromiumBedrock] No key set: Bedrock sign-in joins won't work (pings and offline joins still do).");
        ViaProxy.EVENT_MANAGER.register(this);
    }

    @EventHandler
    public void onPreConnect(final PreConnectEvent event) {
        if (event.getClientHandshakeAddress() == null) return;
        final Matcher m = ADDR.matcher(event.getClientHandshakeAddress().getHost().toLowerCase());
        if (!m.matches()) return;
        final ProtocolVersion bedrock = BedrockProtocolVersion.BEDROCK_LATEST;
        event.setServerVersion(bedrock);
        event.setServerAddress(AddressUtil.parse(m.group(3) + ":" + m.group(2), bedrock));
        if (!m.group(1).equals("p")) event.getClientChannel().attr(TICKET).set(m.group(1));
    }

    @EventHandler
    public void onConnect(final ConnectEvent event) {
        final String ticket = event.getProxyConnection().getC2P().attr(TICKET).getAndSet(null);
        if (ticket == null || (this.key.isEmpty() && !ticket.equals("test"))) return;
        try {
            // CI only: a real account's refresh token from the environment, to prove a full Bedrock join
            final String testRefresh = System.getenv("CHROMIUM_TEST_REFRESH");
            final String refresh = ticket.equals("test") ? (testRefresh != null && !testRefresh.isBlank() ? testRefresh.trim() : null) : this.redeem(ticket);
            if (refresh == null) {
                System.err.println("[ChromiumBedrock] Ticket not found, joining without an account");
                return;
            }
            final BedrockAuthManager auth = BedrockAuthManager.create(MinecraftAuth.createHttpClient(), ProtocolConstants.BEDROCK_VERSION_NAME).login(refresh);
            event.getProxyConnection().setUserOptions(new UserOptions(new BedrockAccount(auth)));
        } catch (Throwable t) {
            System.err.println("[ChromiumBedrock] Bedrock sign-in failed: " + t);
            event.getProxyConnection().kickClient("§cBedrock sign-in failed.\n§7Sign in with Bedrock again in Edit Profile > Sign in with Microsoft.");
        }
    }

    private String redeem(final String ticket) throws Exception {
        final String body = "{\"ticket\":\"" + ticket + "\"}";
        // the game registers the ticket right before connecting; give it a moment
        for (int i = 0; i < 12; i++) {
            final HttpRequest req = HttpRequest.newBuilder(URI.create(this.api + "/api/msauth/bedrock/redeem"))
                    .timeout(Duration.ofSeconds(8)).header("Content-Type", "application/json").header("X-Proxy-Key", this.key)
                    .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8)).build();
            final HttpResponse<String> res = this.http.send(req, HttpResponse.BodyHandlers.ofString());
            final String s = res.body();
            final int at = s.indexOf("\"refresh\":\"");
            if (res.statusCode() == 200 && at >= 0) {
                final int start = at + 11, end = s.indexOf('"', start);
                return s.substring(start, end).replace("\\u0026", "&").replace("\\/", "/");
            }
            if (res.statusCode() != 200) return null;
            Thread.sleep(400);
        }
        return null;
    }
}
