# Chromium Bedrock proxy (ViaProxy + ViaBedrock + ChromiumBedrock plugin)

Lets the browser game join Bedrock servers (DonutSMP and other Geyser servers on 19132, Bedrock-native servers)
with the player's own Bedrock account. Run it on each Wisp region server (New York, Los Angeles).

1. Put `ViaProxy.jar` in a folder and `plugins/ChromiumBedrock.jar` next to it.
2. Start it once headless to make the config: `java -jar ViaProxy.jar config viaproxy.yml`
   then in viaproxy.yml set frontend > `bind-address: 0.0.0.0:25577`, frontend > `wildcard-domain-handling: none`,
   frontend > `online-mode: false`, backend > `auth-method: none` (the plugin picks the target and account per player).
3. `plugins/ChromiumBedrock/config.txt`: `api=https://chromiumclient.com` and `key=<same as BEDROCK_PROXY_KEY>`
   (`wrangler secret put BEDROCK_PROXY_KEY` on the account worker, any long random text).
4. Open TCP 25577 and run: `java -jar ViaProxy.jar config viaproxy.yml` (keep it running, e.g. a systemd service).

The game reaches it through Wisp at `<ticket>-<port>.<server>.cc.<region-ip>.sslip.io:25577`.
