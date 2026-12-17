/* Chromium Client 1.14: Regions, Wisp and Top Servers. Uses the same localStorage keys as 26.2
   (chromium.wisp.url, chromium.topServers, chromium.region.*), so both versions share them. */
(function () {
	"use strict";
	if (window.__chromiumNet114) return;
	window.__chromiumNet114 = true;
	function get(k) { try { return localStorage.getItem(k); } catch (e) { return null; } }
	function put(k, v) { try { localStorage.setItem(k, v); } catch (e) { } }
	function norm(u) { return String(u || "").toLowerCase().replace(/\/+$/, ""); }

	var REGIONS = window.CHROMIUM_REGIONS = window.CHROMIUM_REGIONS || [
		{ id: "nae", name: "New York (NAE)", url: "wss://140-82-13-220.sslip.io/", country: "us" },
		{ id: "naw", name: "Los Angeles (NAW)", url: "wss://149-28-90-55.sslip.io/", country: "us" }
	];
	var DEFAULT_WISP = REGIONS[0].url;
	// Wispcraft reads wispcraft_wispurl at start: keep it in step with the shared key
	(function () {
		var w = get("chromium.wisp.url");
		if (w) put("wispcraft_wispurl", w);
		else if (!get("wispcraft_wispurl") || norm(get("wispcraft_wispurl")) === norm("wss://anura.pro/")) put("wispcraft_wispurl", DEFAULT_WISP);
	})();

	function regionDay() {
		try { return new Intl.DateTimeFormat("en-CA", { timeZone: "America/Los_Angeles", year: "numeric", month: "2-digit", day: "2-digit" }).format(new Date()).replace(/-/g, ""); }
		catch (e) { var d = new Date(); return "" + d.getUTCFullYear() + ("0" + (d.getUTCMonth() + 1)).slice(-2) + ("0" + d.getUTCDate()).slice(-2); }
	}
	var API = "https://abacus.jasoncameron.dev/";
	var counts = window.__chromiumRegionCounts = window.__chromiumRegionCounts || { t: 0, v: {} };
	function refreshCounts() {
		if (Date.now() - counts.t < 60000) return;
		counts.t = Date.now();
		var day = regionDay();
		REGIONS.forEach(function (r) {
			try {
				fetch(API + "get/chromium-client-maz35/wisp-" + r.id + "-d" + day, { credentials: "omit", cache: "no-store" })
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
			var day = regionDay(), k = "chromium.region." + r.id + ".day";
			if (get(k) === day) return;
			put(k, day);
			fetch(API + "hit/chromium-client-maz35/wisp-" + r.id + "-d" + day, { credentials: "omit", cache: "no-store" })
				.then(function (res) { if (!res.ok) localStorage.removeItem(k); counts.t = 0; }, function () { localStorage.removeItem(k); });
		} catch (e) { }
	}

	window.__chromiumRegionList = function () {
		refreshCounts();
		return REGIONS.map(function (r) {
			var c = counts.v[r.id];
			return [r.id, r.name, r.url, typeof c === "number" ? String(c) : "-"].join("\t");
		}).join("\n");
	};
	window.__chromiumGetWisp = function () {
		return get("chromium.wisp.url") || get("wispcraft_wispurl") || DEFAULT_WISP;
	};
	window.__chromiumSetWisp = function (url) {
		url = String(url || "").trim();
		if (!/^wss?:\/\//i.test(url)) return "bad";
		put("chromium.wisp.url", url);
		put("wispcraft_wispurl", url);
		try { if (typeof window.__wispcraftReconnect === "function") window.__wispcraftReconnect(url); } catch (e) { }
		countRegion(url);
		return "ok";
	};
	// count today's player for the region in use when a game connection goes through it
	try {
		var WS = window.WebSocket;
		var origSend = WS && WS.prototype && WS.prototype.send;
		if (origSend && !WS.prototype.__chromiumCounted) {
			WS.prototype.__chromiumCounted = true;
			WS.prototype.send = function (d) {
				try { if (!this.__chromiumSeen) { this.__chromiumSeen = 1; countRegion(this.url); } } catch (e) { }
				return origSend.apply(this, arguments);
			};
		}
	} catch (e) { }

	// Top Servers: set in Chromium Panel. Banned servers are removed by the site; the last copy is kept for offline.
	var KEY = "chromium.topServers";
	try { var c = JSON.parse(get(KEY) || "null"); if (c && typeof c.length === "number") window.__chromiumTopServers = c; } catch (e) { }
	var url = (location.protocol === "https:" && /(^|\.)chromiumclient\.com$/.test(location.hostname)) ? "/api/servers" : "https://chromiumclient.com/api/servers";
	try {
		fetch(url, { credentials: "omit", cache: "no-cache" }).then(function (r) { return r.json(); }).then(function (d) {
			if (d && d.servers && typeof d.servers.length === "number") {
				window.__chromiumTopServers = d.servers;
				put(KEY, JSON.stringify(d.servers));
			}
		}).catch(function () { });
	} catch (e) { }
	window.__chromiumTopList = function () {
		try {
			var l = window.__chromiumTopServers; if (!l || typeof l.length !== "number") return "";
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

/* Chromium accounts: Java (Microsoft), Bedrock (Microsoft/Xbox), Offline, or the Chromium profile (default).
   Sign-in is microsoft.com/link with a device code; requests go through the Wisp server, so no proxy is needed.
   Only the Microsoft refresh token is kept, and it is renewed on every start, so the sign-in doesn't run out.
   Shared keys: chromium.accounts, chromium.account.active (same in the launcher and every version). */
(function () {
	"use strict";
	if (window.__chromiumAcct114) return;
	window.__chromiumAcct114 = true;
	var KEY = "chromium.accounts", ACTIVE = "chromium.account.active";
	var TITLES = { java: "00000000441cc96b", bedrock: "0000000048183522" };
	var SCOPE = "service::user.auth.xboxlive.com::MBI_SSL";
	function get(k) { try { return localStorage.getItem(k); } catch (e) { return null; } }
	function put(k, v) { try { if (v == null) localStorage.removeItem(k); else localStorage.setItem(k, v); } catch (e) { } }
	function list() { try { var l = JSON.parse(get(KEY) || "[]"); return l && l.length != null ? l : []; } catch (e) { return []; } }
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
	async function bedrockFromMs(msAccess) {
		// full current client sign-in (bedrock-auth.js): SISU, PlayFab, Minecraft services session
		var f = await waitFetch();
		var r = await window.bedrockSignIn(f, msAccess, {});
		return { name: r.name, xuid: r.xuid || "" };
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
		if (acct.kind === "java") { var j = await javaFromMs(t.access_token); applyJava(j); return j.name; }
		var b = await bedrockFromMs(t.access_token); return b.name;
	}
	var state = { s: "idle", code: "", url: "", msg: "", name: "" };
	var gen = 0;
	window.__chromiumAcctStart = function (kind) {
		kind = kind === "bedrock" ? "bedrock" : "java";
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
				state = { s: "busy", code: "", url: "", msg: "Signing in to " + (kind === "java" ? "Minecraft" : "Xbox") + "...", name: "" };
				var info = kind === "java" ? await javaFromMs(tok.access_token) : await bedrockFromMs(tok.access_token);
				var id = kind + ":" + (kind === "java" ? info.id : (info.xuid || info.name));
				var l = list().filter(function (a) { return a.id !== id; });
				l.push({ id: id, kind: kind, name: info.name, uuid: info.id || "", xuid: info.xuid || "", refresh: tok.refresh_token || "", added: Date.now(), renewed: Date.now() });
				save(l); put(ACTIVE, id);
				if (kind === "java") applyJava(info); else clearJava();
				if (my === gen) state = { s: "done", code: "", url: "", msg: "", name: info.name };
				try { window.dispatchEvent(new CustomEvent("chromium-account", { detail: { id: id } })); } catch (e) { }
			} catch (e) {
				if (my === gen) state = { s: "error", code: "", url: "", msg: String(e && e.message || e), name: "" };
			}
		})();
		return "ok";
	};
	window.__chromiumAcctCancel = function () { gen++; state = { s: "idle", code: "", url: "", msg: "", name: "" }; return "ok"; };
	window.__chromiumAcctState = function () { return [state.s, state.code, state.url, state.msg, state.name].join("\t"); };
	window.__chromiumAcctList = function () {
		var a = active();
		return list().map(function (x) { return [x.id, x.kind, x.name, a && a.id === x.id ? "1" : "0"].join("\t"); }).join("\n");
	};
	window.__chromiumAcctActive = function () { var a = active(); return a ? a.kind + "\t" + a.name : "default\t"; };
	window.__chromiumAcctOffline = function (name) {
		name = String(name || "").replace(/[^A-Za-z0-9_]/g, "").slice(0, 16);
		if (name.length < 3) return "bad";
		var id = "offline:" + name.toLowerCase();
		var l = list().filter(function (a) { return a.id !== id; });
		l.push({ id: id, kind: "offline", name: name, added: Date.now() });
		save(l); put(ACTIVE, id); clearJava();
		return "ok";
	};
	window.__chromiumAcctUse = function (id) {
		if (!id || id === "default") { put(ACTIVE, null); clearJava(); return "ok"; }
		var l = list(), a = null;
		for (var i = 0; i < l.length; i++) if (l[i].id === id) a = l[i];
		if (!a) return "missing";
		put(ACTIVE, id);
		if (a.kind === "offline") { clearJava(); return "ok"; }
		clearJava();
		renew(a).catch(function (e) { console.warn("[Chromium] account", e); });
		return "ok";
	};
	window.__chromiumGetKV = function (k) { return get("chromium.kv." + k) || ""; };
	window.__chromiumSetKV = function (kv) { var i = String(kv).indexOf("\t"); if (i > 0) put("chromium.kv." + kv.slice(0, i), kv.slice(i + 1)); return "ok"; };
	window.__chromiumCopy = function (t) { try { navigator.clipboard.writeText(t); return "ok"; } catch (e) { return "no"; } };
	window.__chromiumAcctSession = function () { return session.user ? session.user.name : ""; };
	// sign back in on every start (no sign-out button, same as EaglerRock)
	var a0 = active();
	if (a0 && a0.kind !== "offline" && a0.refresh) renew(a0).catch(function (e) { console.warn("[Chromium] account", e); });
	setInterval(function () { var a = active(); if (a && a.kind === "java" && a.refresh && session.expires && session.expires - Date.now() < 3600000) renew(a).catch(function () { }); }, 600000);
})();

/* Bedrock servers: with a Bedrock account in use, every Java-style server (DonutSMP, any Geyser server, Bedrock-native
   servers) is joined over the Bedrock protocol through ViaProxy + ViaBedrock on the player's Wisp region:
   java://<ticket>-<port>.<server>.cc.<region-ip>.sslip.io:25577 . The ticket hands the ChromiumBedrock plugin the
   player's own Microsoft sign-in (redeemed once at the account server), so it signs in exactly like Bedrock does. */
(function () {
	"use strict";
	var API = "https://chromiumclient.com";
	var PROXY_PORT = 25577;
	function get(k) { try { return localStorage.getItem(k); } catch (e) { return null; } }
	function activeAcct() {
		try {
			var id = get("chromium.account.active"), l = JSON.parse(get("chromium.accounts") || "[]");
			for (var i = 0; i < l.length; i++) if (l[i].id === id) return l[i];
		} catch (e) { }
		return null;
	}
	function regionIp() {
		var w = (typeof window.__chromiumGetWisp === "function" ? window.__chromiumGetWisp() : "") || "";
		var m = /^wss?:\/\/(\d{1,3}-\d{1,3}-\d{1,3}-\d{1,3})\.sslip\.io/i.exec(w);
		return m ? m[1] : null;
	}
	function ticket() {
		var a = crypto.getRandomValues(new Uint8Array(16)), s = "", c = "abcdefghijklmnopqrstuvwxyz0123456789";
		for (var i = 0; i < 16; i++) s += c[a[i] % 36];
		return s;
	}
	window.__chromiumBedrockActive = function () { var a = activeAcct(); return a && a.kind === "bedrock" ? a.name : ""; };
	window.__chromiumBedrockRoute = function (arg) {
		var i = String(arg).indexOf("|"), mode = String(arg).slice(0, i), addr = String(arg).slice(i + 1).trim();
		var a = activeAcct();
		if (!a || a.kind !== "bedrock") return "";
		// only once the Bedrock proxy (ViaProxy) is running on the regions; until then servers ping and join as before
		if (get("chromium.bedrockProxy") === "off") return ""; // with Bedrock selected, servers are joined over Bedrock
		var lc = addr.toLowerCase();
		if (lc.indexOf("ws://") === 0 || lc.indexOf("wss://") === 0) return ""; // Eaglercraft servers stay as they are
		if (lc.indexOf("java://") === 0) addr = addr.slice(7);
		addr = addr.replace(/\/.*$/, "");
		var host = addr, port = 19132;
		var m = /^(.*):(\d{1,5})$/.exec(addr);
		if (m && m[1].indexOf(":") < 0) { host = m[1]; port = +m[2]; if (port === 25565) port = 19132; }
		host = host.toLowerCase().replace(/\.$/, "");
		if (!/^[a-z0-9.-]{3,200}$/.test(host)) return "";
		var ip = regionIp();
		if (!ip) return "";
		var t = "p";
		if (mode === "join") {
			t = ticket();
			if (a.refresh) {
				try {
					fetch(API + "/api/msauth/bedrock/ticket", { method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify({ ticket: t, refresh: a.refresh }) })
						.then(function (r) { if (!r.ok) console.warn("[Chromium] Bedrock ticket", r.status); }, function (e) { console.warn("[Chromium] Bedrock ticket", e); });
				} catch (e) { }
			}
		}
		return "java://" + t + "-" + port + "." + host + ".cc." + ip + ".sslip.io:" + PROXY_PORT;
	};
})();
