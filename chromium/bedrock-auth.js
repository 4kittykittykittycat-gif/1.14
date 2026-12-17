/* Bedrock Edition sign-in, the way the current Minecraft client does it (same steps prismarine-auth 3.1 follows):
   Microsoft (live.com, Android title) -> Xbox device token -> SISU authorize (user + title token) -> XSTS for
   xboxlive.com (gamertag), multiplayer.minecraft.net (login chain) and PlayFab -> PlayFab LoginWithXbox (title 20CA2)
   -> franchise session/start (Minecraft services token) -> multiplayer/session/start (signed token bound to the
   joining client's key). Every Xbox request is signed with a P-256 proof key, like the real client.
   Works with any fetch: the Worker's own, or Wispcraft's (game, through the Wisp server). */
var BEDROCK_TITLE = "0000000048183522";
var BEDROCK_VERSION = "1.26.60";
var BEDROCK_RP = { xbox: "http://xboxlive.com", mp: "https://multiplayer.minecraft.net/", playfab: "https://b980a380.minecraft.playfabapi.com/" };
var BEDROCK_XERR = { 2148916227: "This account is banned from Xbox Live.", 2148916229: "A parent hasn't allowed this account to play online. They can change it at account.microsoft.com/family.", 2148916233: "This Microsoft account has no Xbox profile yet. Sign in once at xbox.com to make one.", 2148916234: "This account hasn't accepted the Xbox terms yet. Sign in at xbox.com once.", 2148916235: "Xbox Live isn't available in this account's country.", 2148916236: "This account needs age verification at login.live.com.", 2148916238: "This is a child account: an adult has to add it to a Microsoft family first." };
function bedrockUuid() { var b = crypto.getRandomValues(new Uint8Array(16)); b[6] = (b[6] & 15) | 64; b[8] = (b[8] & 63) | 128; var h = Array.from(b, function (x) { return (x + 256).toString(16).slice(1); }).join(""); return h.slice(0, 8) + "-" + h.slice(8, 12) + "-" + h.slice(12, 16) + "-" + h.slice(16, 20) + "-" + h.slice(20); }
function bedrockB64(u8) { var s = ""; for (var i = 0; i < u8.length; i++) s += String.fromCharCode(u8[i]); return btoa(s); }
async function bedrockProofKey() {
  var kp = await crypto.subtle.generateKey({ name: "ECDSA", namedCurve: "P-256" }, true, ["sign", "verify"]);
  var j = await crypto.subtle.exportKey("jwk", kp.publicKey);
  return { key: kp.privateKey, jwk: { kty: "EC", x: j.x, y: j.y, crv: "P-256", alg: "ES256", use: "sig" } };
}
// Xbox request signature: policy 1, Windows-epoch timestamp, "POST", path, auth token, body (all NUL-terminated)
async function bedrockSign(pk, url, auth, body) {
  var ts = (BigInt(Math.floor(Date.now() / 1000)) + 11644473600n) * 10000000n;
  var enc = new TextEncoder(), path = enc.encode(new URL(url).pathname), a = enc.encode(auth || ""), b = enc.encode(body);
  var buf = new Uint8Array(5 + 9 + 5 + path.length + 1 + a.length + 1 + b.length + 1), dv = new DataView(buf.buffer), o = 0;
  dv.setInt32(o, 1); o += 4; buf[o++] = 0; dv.setBigUint64(o, ts); o += 8; buf[o++] = 0;
  buf.set(enc.encode("POST"), o); o += 4; buf[o++] = 0;
  buf.set(path, o); o += path.length; buf[o++] = 0;
  buf.set(a, o); o += a.length; buf[o++] = 0;
  buf.set(b, o); o += b.length; buf[o++] = 0;
  var sig = new Uint8Array(await crypto.subtle.sign({ name: "ECDSA", hash: "SHA-256" }, pk.key, buf));
  var head = new Uint8Array(12 + sig.length), hv = new DataView(head.buffer);
  hv.setInt32(0, 1); hv.setBigUint64(4, ts); head.set(sig, 12);
  return bedrockB64(head);
}
async function bedrockXbox(f, pk, url, payload, extra) {
  var body = JSON.stringify(payload);
  var h = { "Content-Type": "application/json", Accept: "application/json", "x-xbl-contract-version": "1", "Cache-Control": "no-store, must-revalidate, no-cache", Signature: await bedrockSign(pk, url, "", body) };
  if (extra) for (var k in extra) h[k] = extra[k];
  var r = await f(url, { method: "POST", headers: h, body: body });
  var t = await r.text(), j = null; try { j = JSON.parse(t); } catch (e) { }
  if (!r.ok) {
    var xe = (j && j.XErr) || parseInt(r.headers.get("x-err") || "0", 10);
    throw new Error(BEDROCK_XERR[xe] || ("Xbox sign-in failed (" + r.status + (xe ? ", " + xe : "") + ")."));
  }
  return j;
}
async function bedrockXsts(f, pk, tokens, rp) {
  var r = await bedrockXbox(f, pk, "https://xsts.auth.xboxlive.com/xsts/authorize", { RelyingParty: rp, TokenType: "JWT", Properties: { UserTokens: [tokens.user], DeviceToken: tokens.device, TitleToken: tokens.title, ProofKey: pk.jwk, SandboxId: "RETAIL" } });
  var c = r.DisplayClaims.xui[0];
  return { token: r.Token, uhs: c.uhs, xid: c.xid || "", gtg: c.gtg || c.mgt || "" };
}
/* Signs in with a Microsoft (live.com, Android title) access token. Returns the gamertag, XUID and the Minecraft
   services token; pass publicKey (the joining client's base64 DER P-384 key) to also get the login chain and
   the multiplayer token for the Login packet. */
async function bedrockSignIn(f, msAccess, opt) {
  opt = opt || {};
  var pk = await bedrockProofKey();
  var dev = await bedrockXbox(f, pk, "https://device.auth.xboxlive.com/device/authenticate", { Properties: { AuthMethod: "ProofOfPossession", Id: "{" + bedrockUuid() + "}", DeviceType: "Android", SerialNumber: "{" + bedrockUuid() + "}", Version: "15.0.0", ProofKey: pk.jwk }, RelyingParty: "http://auth.xboxlive.com", TokenType: "JWT" });
  var sisu = await bedrockXbox(f, pk, "https://sisu.xboxlive.com/authorize", { AccessToken: "t=" + msAccess, AppId: BEDROCK_TITLE, DeviceToken: dev.Token, Sandbox: "RETAIL", UseModernGamertag: true, SiteName: "user.auth.xboxlive.com", RelyingParty: BEDROCK_RP.xbox, ProofKey: pk.jwk });
  var main = sisu.AuthorizationToken.DisplayClaims.xui[0];
  var tokens = { user: sisu.UserToken.Token, title: sisu.TitleToken.Token, device: dev.Token };
  var out = { name: main.gtg || main.mgt || "", xuid: main.xid || "", version: opt.version || BEDROCK_VERSION };
  if (!out.name) throw new Error("No gamertag on this account.");
  // PlayFab -> Minecraft services (session/start), what the game does at start-up
  var pfx = await bedrockXsts(f, pk, tokens, BEDROCK_RP.playfab);
  var pf = await f("https://20ca2.playfabapi.com/Client/LoginWithXbox", { method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify({ CreateAccount: true, EncryptedRequest: null, InfoRequestParameters: { GetCharacterInventories: false, GetCharacterList: false, GetPlayerProfile: true, GetPlayerStatistics: false, GetTitleData: false, GetUserAccountInfo: true, GetUserData: false, GetUserInventory: false, GetUserReadOnlyData: false, GetUserVirtualCurrency: false, PlayerStatisticNames: null, ProfileConstraints: null, TitleDataKeys: null, UserDataKeys: null, UserReadOnlyDataKeys: null }, PlayerSecret: null, TitleId: "20CA2", XboxToken: "XBL3.0 x=" + pfx.uhs + ";" + pfx.token }) }).then(function (r) { return r.json(); });
  if (!pf || !pf.data || !pf.data.SessionTicket) throw new Error("PlayFab didn't accept the Xbox sign-in.");
  var ss = await f("https://authorization.franchise.minecraft-services.net/api/v1.0/session/start", { method: "POST", headers: { "Content-Type": "application/json", "User-Agent": "libhttpclient/1.0.0.0" }, body: JSON.stringify({ device: { applicationType: "MinecraftPE", gameVersion: out.version, id: opt.deviceId || bedrockUuid(), memory: String(8 * 1024 * 1024 * 1024), platform: "Windows10", playFabTitleId: "20CA2", storePlatform: "uwp.store", type: "Windows10" }, user: { token: pf.data.SessionTicket, tokenType: "PlayFab" } }) }).then(function (r) { return r.json(); });
  if (!ss || !ss.result || !ss.result.authorizationHeader) throw new Error("Minecraft services didn't start a session.");
  out.mcToken = ss.result.authorizationHeader; out.mcValidUntil = ss.result.validUntil || "";
  if (opt.publicKey) {
    // login chain (multiplayer.minecraft.net) + multiplayer token (franchise), both bound to the client's key
    var mpx = await bedrockXsts(f, pk, tokens, BEDROCK_RP.mp);
    var ch = await f("https://multiplayer.minecraft.net/authentication", { method: "POST", headers: { "Content-Type": "application/json", "User-Agent": "MCPE/Android", "Client-Version": out.version, Authorization: "XBL3.0 x=" + mpx.uhs + ";" + mpx.token }, body: JSON.stringify({ identityPublicKey: opt.publicKey }) }).then(function (r) { return r.json(); });
    if (!ch || !ch.chain) throw new Error("Minecraft didn't give a login chain. Does this account own Bedrock?");
    var mp = await f("https://authorization.franchise.minecraft-services.net/api/v1.0/multiplayer/session/start", { method: "POST", headers: { accept: "*/*", authorization: out.mcToken, "content-type": "application/json", "User-Agent": "libhttpclient/1.0.0.0", "Accept-Language": "en-US" }, body: JSON.stringify({ publicKey: opt.publicKey }) }).then(function (r) { return r.json(); });
    out.chain = ch.chain; out.token = (mp && mp.result && mp.result.signedToken) || (mp && mp.signedToken) || "";
  }
  return out;
}
