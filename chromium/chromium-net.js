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
