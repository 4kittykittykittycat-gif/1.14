/* Eaglercraft Online: copy this game's settings saved under the old names (accounts, region, top servers). Old keys are
   left alone, since the launcher on the same site has its own settings under similar names. */
(function () { try { ["accounts", "account.active", "wisp.url", "topServers"].forEach(function (k) { var o = localStorage.getItem("chromium." + k); if (o != null && localStorage.getItem("eaglercraftonline." + k) == null) localStorage.setItem("eaglercraftonline." + k, o); }); } catch (e) { } })();
/* Eaglercraft Online 1.14: Regions, Wisp and Top Servers. Uses the same localStorage keys as 26.2
   (eaglercraftonline.wisp.url, eaglercraftonline.topServers, eaglercraftonline.region.*), so both versions share them. */
(function () {
	"use strict";
	if (window.__eaglercraftOnlineNet114) return;
	window.__eaglercraftOnlineNet114 = true;
	function get(k) { try { return localStorage.getItem(k); } catch (e) { return null; } }
	function put(k, v) { try { localStorage.setItem(k, v); } catch (e) { } }
	function norm(u) { return String(u || "").toLowerCase().replace(/\/+$/, ""); }

	var REGIONS = window.EAGLERCRAFT_ONLINE_REGIONS = window.EAGLERCRAFT_ONLINE_REGIONS || [
		{ id: "nae", name: "New York (NAE)", url: "wss://140-82-13-220.sslip.io/", country: "us" },
		{ id: "naw", name: "Los Angeles (NAW)", url: "wss://149-28-90-55.sslip.io/", country: "us" }
	];
	var DEFAULT_WISP = REGIONS[0].url;
	// Wispcraft reads wispcraft_wispurl at start: keep it in step with the shared key
	(function () {
		var w = get("eaglercraftonline.wisp.url");
		if (w) put("wispcraft_wispurl", w);
		else if (!get("wispcraft_wispurl") || norm(get("wispcraft_wispurl")) === norm("wss://anura.pro/")) put("wispcraft_wispurl", DEFAULT_WISP);
	})();

	function regionDay() {
		try { return new Intl.DateTimeFormat("en-CA", { timeZone: "America/Los_Angeles", year: "numeric", month: "2-digit", day: "2-digit" }).format(new Date()).replace(/-/g, ""); }
		catch (e) { var d = new Date(); return "" + d.getUTCFullYear() + ("0" + (d.getUTCMonth() + 1)).slice(-2) + ("0" + d.getUTCDate()).slice(-2); }
	}
	var API = "https://abacus.jasoncameron.dev/";
	var counts = window.__eaglercraftOnlineRegionCounts = window.__eaglercraftOnlineRegionCounts || { t: 0, v: {} };
	function refreshCounts() {
		if (Date.now() - counts.t < 60000) return;
		counts.t = Date.now();
		var day = regionDay();
		REGIONS.forEach(function (r) {
			try {
				fetch(API + "get/eaglercraft-online-maz35/wisp-" + r.id + "-d" + day, { credentials: "omit", cache: "no-store" })
					.then(function (res) { return res.ok ? res.json() : (res.status === 404 ? { value: 0 } : null); })
					.then(function (d) { if (d && typeof d.value === "number") counts.v[r.id] = d.value; }, function () { });
			} catch (e) { }
		});
	}
	function countRegion(url) {
		try {
			var u = norm(url), r = null;
			for (var i = 0; i < REGIONS.length; i++) if (norm(REGIONS[i].url) === u) r = REGIONS[i];
			if (!r) return;
			var day = regionDay(), k = "eaglercraftonline.region." + r.id + ".day";
			if (get(k) === day) return;
			put(k, day);
			fetch(API + "hit/eaglercraft-online-maz35/wisp-" + r.id + "-d" + day, { credentials: "omit", cache: "no-store" })
				.then(function (res) { if (!res.ok) localStorage.removeItem(k); counts.t = 0; }, function () { localStorage.removeItem(k); });
		} catch (e) { }
	}

	window.__eaglercraftOnlineRegionList = function () {
		refreshCounts();
		return REGIONS.map(function (r) {
			var c = counts.v[r.id];
			return [r.id, r.name, r.url, typeof c === "number" ? String(c) : "-"].join("\t");
		}).join("\n");
	};
	window.__eaglercraftOnlineGetWisp = function () {
		return get("eaglercraftonline.wisp.url") || get("wispcraft_wispurl") || DEFAULT_WISP;
	};
	window.__eaglercraftOnlineSetWisp = function (url) {
		url = String(url || "").trim();
		if (!/^wss?:\/\//i.test(url)) return "bad";
		put("eaglercraftonline.wisp.url", url);
		put("wispcraft_wispurl", url);
		try { if (typeof window.__wispcraftReconnect === "function") window.__wispcraftReconnect(url); } catch (e) { }
		countRegion(url);
		return "ok";
	};
	// count today's player for the region in use when a game connection goes through it
	try {
		var WS = window.WebSocket;
		var origSend = WS && WS.prototype && WS.prototype.send;
		if (origSend && !WS.prototype.__eaglercraftOnlineCounted) {
			WS.prototype.__eaglercraftOnlineCounted = true;
			WS.prototype.send = function (d) {
				try { if (!this.__eaglercraftOnlineSeen) { this.__eaglercraftOnlineSeen = 1; countRegion(this.url); } } catch (e) { }
				return origSend.apply(this, arguments);
			};
		}
	} catch (e) { }

	// Top Servers: set in Eaglercraft Online Panel. Banned servers are removed by the site; the last copy is kept for offline.
	var KEY = "eaglercraftonline.topServers";
	try { var c = JSON.parse(get(KEY) || "null"); if (c && typeof c.length === "number") window.__eaglercraftOnlineTopServers = c; } catch (e) { }
	var url = (location.protocol === "https:" && /(^|\.)(eaglercraft\.online|eaglercraftonline\.com|chromiumclient\.com)$/.test(location.hostname)) ? "/api/servers" : "https://eaglercraft.online/api/servers";
	try {
		fetch(url, { credentials: "omit", cache: "no-cache" }).then(function (r) { return r.json(); }).then(function (d) {
			if (d && d.servers && typeof d.servers.length === "number") {
				window.__eaglercraftOnlineTopServers = d.servers;
				put(KEY, JSON.stringify(d.servers));
			}
		}).catch(function () { });
	} catch (e) { }
	window.__eaglercraftOnlineTopList = function () {
		try {
			var l = window.__eaglercraftOnlineTopServers; if (!l || typeof l.length !== "number") return "";
			var now = Date.now(), out = [];
			for (var i = 0; i < l.length && out.length < 24; i += 1) {
				var s = l[i];
				if (!s || !s.addr || s.banned || (s.until && s.until < now) || (s.start && s.start > now)) continue;
				out.push(String(s.name || s.addr).replace(/[\n\t]/g, " ").slice(0, 40) + "\n" + String(s.addr).replace(/\s/g, "").slice(0, 200));
			}
			return out.join("\n");
		} catch (e) { return ""; }
	};
})();

/* Eaglercraft Online accounts: Java (Microsoft), Offline, or the Eaglercraft Online profile (default).
   Sign-in is microsoft.com/link with a device code; requests go through the Wisp server, so no proxy is needed.
   Only the Microsoft refresh token is kept, and it is renewed on every start, so the sign-in doesn't run out.
   Shared keys: eaglercraftonline.accounts, eaglercraftonline.account.active (same in the launcher and every version). */
(function () {
	"use strict";
	if (window.__eaglercraftOnlineAcct114) return;
	window.__eaglercraftOnlineAcct114 = true;
	var KEY = "eaglercraftonline.accounts", ACTIVE = "eaglercraftonline.account.active";
	var TITLES = { java: "00000000441cc96b" };
	var SCOPE = "service::user.auth.xboxlive.com::MBI_SSL";
	function get(k) { try { return localStorage.getItem(k); } catch (e) { return null; } }
	function put(k, v) { try { if (v == null) localStorage.removeItem(k); else localStorage.setItem(k, v); } catch (e) { } }
	function list() { try { var l = JSON.parse(get(KEY) || "[]"); return l && l.length != null ? l.filter(function (a) { return a && (a.kind === "java" || a.kind === "offline"); }) : []; } catch (e) { return []; } }
	function save(l) { put(KEY, JSON.stringify(l)); }
	function active() { var id = get(ACTIVE), l = list(); for (var i = 0; i < l.length; i++) if (l[i].id === id) return l[i]; return null; }
	function waitFetch() {
		return new Promise(function (res) {
			var n = 0;
			(function t() { if (typeof window.__wispcraftFetch === "function") res(window.__wispcraftFetch); else if (++n > 600) res(window.fetch.bind(window)); else setTimeout(t, 100); })();
		});
	}
	async function req(url, opt) { var f = await waitFetch(); return f(url, opt); }
	function form(o) { return Object.keys(o).map(function (k) { return encodeURIComponent(k) + "=" + encodeURIComponent(o[k]); }).join("&"); }
	async function postForm(url, o) {
		var r = await req(url, { method: "POST", headers: { "Content-Type": "application/x-www-form-urlencoded" }, body: form(o) });
		return r.json();
	}
	async function postJson(url, o, extra) {
		var h = { "Content-Type": "application/json", Accept: "application/json" };
		if (extra) for (var k in extra) h[k] = extra[k];
		var r = await req(url, { method: "POST", headers: h, body: JSON.stringify(o) });
		var t = await r.text();
		var j = null; try { j = JSON.parse(t); } catch (e) { }
		return { status: r.status, json: j };
	}
	var XERR = { 2148916233: "This Microsoft account has no Xbox profile yet. Sign in once at xbox.com to make one.", 2148916235: "Xbox Live isn't available in this account's country.", 2148916238: "This is a child account: an adult has to add it to a Microsoft family first." };
	async function xbl(msAccess, rp) {
		var u = await postJson("https://user.auth.xboxlive.com/user/authenticate", { Properties: { AuthMethod: "RPS", SiteName: "user.auth.xboxlive.com", RpsTicket: "t=" + msAccess }, RelyingParty: "http://auth.xboxlive.com", TokenType: "JWT" }, { "x-xbl-contract-version": "1" });
		if (!u.json || !u.json.Token) throw new Error("Xbox Live didn't accept the sign-in (" + u.status + ")");
		var x = await postJson("https://xsts.auth.xboxlive.com/xsts/authorize", { Properties: { SandboxId: "RETAIL", UserTokens: [u.json.Token] }, RelyingParty: rp, TokenType: "JWT" }, { "x-xbl-contract-version": "1" });
		if (x.json && x.json.XErr) throw new Error(XERR[x.json.XErr] || ("Xbox error " + x.json.XErr));
		if (!x.json || !x.json.Token) throw new Error("Xbox Live didn't give a token (" + x.status + ")");
		var c = (x.json.DisplayClaims && x.json.DisplayClaims.xui && x.json.DisplayClaims.xui[0]) || {};
		return { token: x.json.Token, uhs: c.uhs, gtg: c.gtg, xid: c.xid };
	}
	async function refreshMs(acct) {
		var t = await postForm("https://login.live.com/oauth20_token.srf", { client_id: TITLES[acct.kind], grant_type: "refresh_token", refresh_token: acct.refresh, scope: SCOPE });
		if (!t.access_token) throw new Error("Microsoft sign-in ended. Sign in again.");
		return t;
	}
	// Java: Microsoft -> Xbox -> Minecraft token and profile
	async function javaFromMs(msAccess) {
		var x = await xbl(msAccess, "rp://api.minecraftservices.com/");
		var m = await postJson("https://api.minecraftservices.com/authentication/login_with_xbox", { identityToken: "XBL3.0 x=" + x.uhs + ";" + x.token });
		if (!m.json || !m.json.access_token) throw new Error("Minecraft didn't accept the Xbox sign-in (" + m.status + ")");
		var pr = await req("https://api.minecraftservices.com/minecraft/profile", { headers: { Authorization: "Bearer " + m.json.access_token } });
		var p = null; try { p = await pr.json(); } catch (e) { }
		if (!p || !p.id || !p.name) throw new Error("This Microsoft account doesn't own Minecraft: Java Edition.");
		return { token: m.json.access_token, expires: Date.now() + (m.json.expires_in || 86400) * 1000, id: p.id, name: p.name };
	}
	var session = { token: "", expires: 0, user: null };
	function applyJava(j) {
		session.token = j.token; session.expires = j.expires; session.user = { id: j.id, name: j.name };
		if (typeof window.__wispcraftSetAuth === "function") window.__wispcraftSetAuth(j.token, session.user);
		else setTimeout(function () { applyJava(j); }, 200);
	}
	function clearJava() {
		session.token = ""; session.user = null;
		if (typeof window.__wispcraftSetAuth === "function") window.__wispcraftSetAuth("", null);
	}
	async function renew(acct) {
		// new access and refresh token each time, so the saved sign-in never gets old
		var t = await refreshMs(acct);
		var l = list();
		for (var i = 0; i < l.length; i++) if (l[i].id === acct.id) { if (t.refresh_token) l[i].refresh = t.refresh_token; l[i].renewed = Date.now(); }
		save(l);
		var j = await javaFromMs(t.access_token); applyJava(j); return j.name;
	}
	var state = { s: "idle", code: "", url: "", msg: "", name: "" };
	var gen = 0;
	window.__eaglercraftOnlineAcctStart = function (kind) {
		kind = "java";
		var my = ++gen;
		state = { s: "busy", code: "", url: "", msg: "Getting a code from Microsoft...", name: "" };
		(async function () {
			try {
				var d = await postForm("https://login.live.com/oauth20_connect.srf", { client_id: TITLES[kind], scope: SCOPE, response_type: "device_code" });
				if (!d.user_code || !d.device_code) throw new Error("Microsoft didn't give a code. Try again.");
				if (my !== gen) return;
				state = { s: "wait", code: d.user_code, url: d.verification_uri || "https://www.microsoft.com/link", msg: "", name: "" };
				var until = Date.now() + (d.expires_in || 900) * 1000, every = Math.max(2, d.interval || 5) * 1000, tok = null;
				while (!tok && Date.now() < until) {
					await new Promise(function (r) { setTimeout(r, every); });
					if (my !== gen) return;
					var t = await postForm("https://login.live.com/oauth20_token.srf", { client_id: TITLES[kind], grant_type: "urn:ietf:params:oauth:grant-type:device_code", device_code: d.device_code });
					if (t.access_token) tok = t;
					else if (t.error && t.error !== "authorization_pending" && t.error !== "slow_down") throw new Error(t.error === "expired_token" ? "The code ran out. Try again." : (t.error_description || t.error));
				}
				if (!tok) throw new Error("The code ran out. Try again.");
				state = { s: "busy", code: "", url: "", msg: "Signing in to Minecraft...", name: "" };
				var info = await javaFromMs(tok.access_token);
				var id = "java:" + info.id;
				var l = list().filter(function (a) { return a.id !== id; });
				l.push({ id: id, kind: kind, name: info.name, uuid: info.id || "", refresh: tok.refresh_token || "", added: Date.now(), renewed: Date.now() });
				save(l); put(ACTIVE, id);
				applyJava(info);
				rev++;
				if (my === gen) state = { s: "done", code: "", url: "", msg: "", name: info.name };
				try { window.dispatchEvent(new CustomEvent("eaglercraftonline-account", { detail: { id: id } })); } catch (e) { }
			} catch (e) {
				if (my === gen) state = { s: "error", code: "", url: "", msg: String(e && e.message || e), name: "" };
			}
		})();
		return "ok";
	};
	window.__eaglercraftOnlineAcctCancel = function () { gen++; state = { s: "idle", code: "", url: "", msg: "", name: "" }; return "ok"; };
	window.__eaglercraftOnlineAcctState = function () { return [state.s, state.code, state.url, state.msg, state.name].join("\t"); };
	window.__eaglercraftOnlineAcctList = function () {
		var a = active();
		return list().map(function (x) { return [x.id, x.kind, x.name, a && a.id === x.id ? "1" : "0"].join("\t"); }).join("\n");
	};
	/* Launcher link: when the game runs inside the Eaglercraft Online launcher (same site, in its game window), the
	   launcher decides the account. It answers "eo:account:get" with the account and, for Java, a short-lived
	   Minecraft session (never the Microsoft refresh token) plus the skin. Messages are only accepted from the
	   parent window on this same origin. */
	var launcher = null, rev = 1, skinB64 = "", skinSlim = false, skinFor = "";
	var inLauncher = false;
	try { inLauncher = window.parent !== window && window.parent.location.origin === location.origin; } catch (e) { inLauncher = false; }
	function askLauncher() { try { window.parent.postMessage({ type: "eo:account:get" }, location.origin); } catch (e) { } }
	if (inLauncher) {
		window.addEventListener("message", function (e) {
			if (e.source !== window.parent || e.origin !== location.origin || !e.data || e.data.type !== "eo:account") return;
			var d = e.data, a = d.account || null;
			launcher = a && a.kind ? { kind: String(a.kind), name: String(a.name || ""), uuid: String(a.uuid || "") } : { kind: "default", name: "", uuid: "" };
			if (launcher.kind === "default" && launcher.name) launcher.kind = "profile"; // the launcher's own profile: its name and Wardrobe skin
			if (launcher.kind === "java" && d.token) applyJava({ token: String(d.token), expires: +d.expires || Date.now() + 3600000, id: launcher.uuid, name: launcher.name });
			else clearJava();
			skinB64 = typeof d.skin === "string" ? d.skin.replace(/^data:image\/png;base64,/, "") : "";
			skinSlim = d.model === "slim"; skinFor = launcher.name;
			rev++;
		});
		askLauncher();
		setInterval(function () { if (launcher && launcher.kind === "java" && session.expires && session.expires - Date.now() < 3600000) askLauncher(); }, 600000);
	}
	window.__eaglercraftOnlineInLauncher = function () { return inLauncher ? "1" : ""; };
	window.__eaglercraftOnlineOpenAccounts = function () { try { window.parent.postMessage({ type: "eo:accounts:open" }, location.origin); return "ok"; } catch (e) { return ""; } };
	window.__eaglercraftOnlineAcctRev = function () { return String(rev); };
	window.__eaglercraftOnlineAcctActive = function () {
		if (inLauncher) return launcher ? launcher.kind + "\t" + launcher.name : "default\t";
		var a = active(); return a ? a.kind + "\t" + a.name : "default\t";
	};
	/* The Java account's own skin ("slim|<base64 png>"); the game wears it and it can't be changed while that account is in use. */
	window.__eaglercraftOnlineAcctSkin = function () {
		var k = inLauncher ? launcher : active();
		if (inLauncher) return k && skinB64 ? (skinSlim ? "slim|" : "classic|") + skinB64 : "";
		if (!k || k.kind !== "java") return "";
		if (skinFor === k.name) return skinB64 ? (skinSlim ? "slim|" : "classic|") + skinB64 : "";
		if (!k.uuid || skinFor === "loading:" + k.name) return "";
		skinFor = "loading:" + k.name;
		(async function () {
			try {
				var f = await waitFetch();
				var pr = await (await f("https://sessionserver.mojang.com/session/minecraft/profile/" + k.uuid.replace(/-/g, ""))).json();
				var tex = JSON.parse(atob(pr.properties[0].value)).textures.SKIN;
				var buf = new Uint8Array(await (await f(tex.url.replace(/^http:/, "https:"))).arrayBuffer());
				var str = ""; for (var i = 0; i < buf.length; i++) str += String.fromCharCode(buf[i]);
				skinB64 = btoa(str); skinSlim = !!(tex.metadata && tex.metadata.model === "slim"); skinFor = k.name; rev++;
			} catch (e) { skinFor = ""; console.warn("[Eaglercraft Online] skin", e); }
		})();
		return "";
	};
	window.__eaglercraftOnlineAcctOffline = function (name) {
		name = String(name || "").replace(/[^A-Za-z0-9_]/g, "").slice(0, 16);
		if (name.length < 3) return "bad";
		var id = "offline:" + name.toLowerCase();
		var l = list().filter(function (a) { return a.id !== id; });
		l.push({ id: id, kind: "offline", name: name, added: Date.now() });
		save(l); put(ACTIVE, id); clearJava(); rev++;
		return "ok";
	};
	window.__eaglercraftOnlineAcctUse = function (id) {
		rev++;
		if (!id || id === "default") { put(ACTIVE, null); clearJava(); return "ok"; }
		var l = list(), a = null;
		for (var i = 0; i < l.length; i++) if (l[i].id === id) a = l[i];
		if (!a) return "missing";
		put(ACTIVE, id);
		if (a.kind === "offline") { clearJava(); return "ok"; }
		clearJava();
		renew(a).catch(function (e) { console.warn("[Eaglercraft Online] account", e); });
		return "ok";
	};
	window.__eaglercraftOnlineGetKV = function (k) { return get("eaglercraftonline.kv." + k) || ""; };
	window.__eaglercraftOnlineSetKV = function (kv) { var i = String(kv).indexOf("\t"); if (i > 0) put("eaglercraftonline.kv." + kv.slice(0, i), kv.slice(i + 1)); return "ok"; };
	window.__eaglercraftOnlineCopy = function (t) { try { navigator.clipboard.writeText(t); return "ok"; } catch (e) { return "no"; } };
	window.__eaglercraftOnlineAcctSession = function () { return session.user ? session.user.name : ""; };
	// sign back in on every start (no sign-out button, same as EaglerRock)
	var a0 = inLauncher ? null : active();
	if (a0 && a0.kind !== "offline" && a0.refresh) renew(a0).catch(function (e) { console.warn("[Eaglercraft Online] account", e); });
	setInterval(function () { if (inLauncher) return; var a = active(); if (a && a.kind === "java" && a.refresh && session.expires && session.expires - Date.now() < 3600000) renew(a).catch(function () { }); }, 600000);
})();

