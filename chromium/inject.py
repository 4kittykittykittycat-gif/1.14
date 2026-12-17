#!/usr/bin/env python3
"""Adds the Chromium page scripts to a built 1.14 HTML: chromium-net.js always, wispcraft.js with --wisp
(the WASM-GC build has no Wispcraft of its own)."""
import os, re, sys

here = os.path.dirname(os.path.abspath(__file__))
html_path = sys.argv[1]
names = (["wispcraft.js"] if "--wisp" in sys.argv else []) + ["bedrock-auth.js", "chromium-net.js"]
tags = ""
for n in names:
    js = open(os.path.join(here, n), encoding="utf-8").read()
    js = re.sub(r"</(script)", r"<\\/\1", js, flags=re.I)
    tags += '<script type="text/javascript">\n' + js + "\n</script>\n"
html = open(html_path, encoding="utf-8").read()
if "__chromiumNet114" in html:
    sys.exit(0)
i = html.find("<script")
if i < 0:
    sys.exit("no <script> in " + html_path)
html = html[:i] + tags + html[i:]
open(html_path, "w", encoding="utf-8").write(html)
print("injected", names, "into", html_path)
