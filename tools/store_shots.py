#!/usr/bin/env python3
"""
Builds the Play Store artwork from plain screenshots.

A store listing is not a folder of screenshots. Every listing that reads as a product puts a line
of copy above the picture and the same frame under it, so the set reads as one thing rather than
as separate captures. Doing that by hand means redoing it every time a screen changes; this does
it from a manifest in one command, and the result is reproducible.

Each frame is an HTML page rendered by headless Chrome at exactly the size Play asks for, which
is why the type, the shadows and the rounded corners look like the app rather than like an image
editor's defaults. The palette is the app's own: near black, one amber accent, glass.

    python tools/store_shots.py --sources <folder of raw screenshots>

Three shapes, and the reason for each:

  portrait   one phone, standing in the lower half and running off the bottom edge. A whole
             phone floating in the middle of a frame is a photograph of a phone; the screen is
             the subject here.
  stack      two landscape captures, tilted against each other. A single landscape card in a
             9:16 frame leaves the bottom half empty, and two of them also say the thing the
             copy is claiming: there is more than one of these.
  trio       three phones, one forward and two turned away behind it. For the frames whose
             claim is variety — the same screen wearing three different accents — where one
             phone would need a sentence to say what three phones say at a glance.

Output goes to fastlane/metadata/android/en-US/images/, which is what F-Droid reads and what you
upload to Play.
"""

from __future__ import annotations

import argparse
import base64
import os
import subprocess
import sys
import tempfile
import xml.etree.ElementTree as ET

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "fastlane/metadata/android/en-US/images")

# Play's phone screenshot: 9:16, and 1080x1920 is the size it shows at full resolution.
W, H = 1080, 1920
# Play's feature graphic, the banner at the top of the listing. Exactly this, and no alpha.
FW, FH = 1024, 500

ACCENT = "#F2B347"
INK = "#F6F6F8"
BODY = "#9BA1AC"
GROUND = "#0A0A0D"

FRAMES = [
    dict(out="01-hero.png", src="9.webp", kind="portrait", eyebrow=True,
         head="Every short video<br>on your phone.",
         sub="Seamless finds the short clips in every folder and lays them out as one wall. "
             "Tap one and the feed opens on it."),
    dict(out="02-no-gap.png", src="19.webp", src2="20.webp", kind="stack",
         head="No gap between clips.",
         sub="The next one is decoded and waiting before you reach it, so a swipe simply changes "
             "what you are watching."),
    dict(out="03-timelines.png", src="15.webp", src2="18.webp", kind="stack",
         head="Six timelines.<br>Pick the one you like.",
         sub="Waveform, thread, film strip and three more, with play and skip buttons that change "
             "to match."),
    dict(out="04-accents.png", src="9.webp", src2="11.webp", src3="21.webp", kind="trio",
         head="Eleven accents.<br>Two themes.",
         sub="Pick a colour and it runs through the whole app, down to the navigation bar."),
    dict(out="05-whole-device.png", src="25.webp", kind="portrait",
         head="Thousands of clips,<br>gathered for you.",
         sub="Scan the whole device, or only the folders you choose. Narrow it to recent, "
             "favourites or the longest."),
    dict(out="06-library.png", src="28.webp", kind="portrait",
         head="Your library,<br>in your order.",
         sub="Grid or list, sorted by name, date, size, or nothing at all. Every folder "
             "remembers its own."),
    dict(out="07-guide.png", src="27.webp", kind="portrait",
         head="Every gesture,<br>written down.",
         sub="Settings carries a short guide to the player, the Shorts feed and the library, so "
             "nothing is hidden behind a swipe you have to guess."),
    dict(out="08-layouts.png", src="24.webp", kind="portrait",
         head="Three ways to<br>see the wall.",
         sub="Masonry keeps each clip's own shape, Grid squares them off, and List brings back "
             "the names and sizes."),
    dict(out="09-about.png", src="3.webp", kind="portrait",
         head="Made by one developer,<br>over a lot of late nights.",
         sub="Open source under the GPL, and offline unless you ask it to find a subtitle.",
         chip="No ads &middot; No tracking &middot; Open source"),
    dict(out="10-subtitles.png", src="5.webp", src2="4.webp", kind="stack",
         head="Subtitles, found for you.",
         sub="One tap searches OpenSubtitles. An exact match applies itself and is kept for "
             "next time."),
]

FEATURE = dict(out="featureGraphic.png", left="11.webp", right="9.webp",
               head="Short videos,<br>without the gaps.",
               sub="Offline video player &middot; Media3")

# The listing's icon, drawn from the launcher icon itself rather than from an export someone made
# once: the shapes are solid-filled paths in one group, which is a direct translation to SVG.
ICON = dict(out="icon.png", size=512,
            src=os.path.join(ROOT, "app/src/main/res/drawable/ic_launcher_unmasked.xml"))
ANDROID = "{http://schemas.android.com/apk/res/android}"


def data_uri(path: str) -> str:
    kind = "webp" if path.lower().endswith(".webp") else "png"
    with open(path, "rb") as handle:
        return "data:image/%s;base64,%s" % (kind, base64.b64encode(handle.read()).decode("ascii"))


def browser_path() -> str:
    candidates = [
        r"C:\Program Files\Google\Chrome\Application\chrome.exe",
        r"C:\Program Files (x86)\Google\Chrome\Application\chrome.exe",
        r"C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe",
        r"C:\Program Files\Microsoft\Edge\Application\msedge.exe",
    ]
    for path in candidates:
        if os.path.exists(path):
            return path
    sys.exit("No Chrome or Edge found to render with.")


# The shared look: the app's own ground, one wash of accent, and type that gets out of the way.
CSS = """
  * { margin: 0; padding: 0; box-sizing: border-box; }
  html, body { width: %(w)dpx; height: %(h)dpx; overflow: hidden; background: %(ground)s; }
  body {
    position: relative;
    font-family: "Segoe UI Variable Display", "Segoe UI", system-ui, sans-serif;
    -webkit-font-smoothing: antialiased;
  }
  .glow {
    position: absolute; inset: 0;
    background:
      radial-gradient(1200px 760px at 14%% -6%%, rgba(242, 169, 49, 0.20), transparent 62%%),
      radial-gradient(900px 620px at 92%% 14%%, rgba(120, 140, 255, 0.07), transparent 60%%),
      radial-gradient(820px 460px at 50%% 76%%, rgba(242, 169, 49, 0.10), transparent 72%%),
      linear-gradient(180deg, #101015 0%%, #08080B 58%%);
  }
  .copy { position: absolute; left: 84px; right: 84px; top: 104px; }
  .eyebrow {
    font-size: 23px; font-weight: 600; letter-spacing: 0.40em;
    text-transform: uppercase; color: %(accent)s; margin-bottom: 26px;
  }
  h1 {
    font-size: 70px; line-height: 1.07; font-weight: 600;
    letter-spacing: -0.022em; color: %(ink)s;
  }
  p { margin-top: 22px; font-size: 30px; line-height: 1.42; color: %(body)s; max-width: 860px; }
  /* Said once, on the last frame, and inside the copy block: a line along the bottom edge would
     sit on the phone, which runs off that edge. */
  .chip {
    display: inline-block; margin-top: 34px; padding: 15px 30px 13px;
    border: 1px solid rgba(255, 255, 255, 0.13); border-radius: 100px;
    font-size: 23px; font-weight: 600; letter-spacing: 0.18em;
    text-transform: uppercase; color: #8B9099;
  }

  /* The phone: a dark bezel, a hairline of light along its edge, and a shadow it can sit in. */
  .phone {
    position: absolute; left: 50%%; top: 600px; transform: translateX(-50%%);
    width: 760px; padding: 13px; border-radius: 58px;
    background: linear-gradient(160deg, #34353B 0%%, #17181D 42%%, #0D0E12 100%%);
    box-shadow: 0 46px 120px rgba(0, 0, 0, 0.70), 0 0 0 1px rgba(255, 255, 255, 0.07);
  }
  .phone img { display: block; width: 100%%; border-radius: 46px; }

  /* Two landscape captures, the same object as the phone at a different shape. */
  .card {
    position: absolute; left: 50%%;
    width: 1010px; padding: 9px; border-radius: 34px;
    background: linear-gradient(160deg, #34353B 0%%, #17181D 45%%, #0D0E12 100%%);
    box-shadow: 0 40px 100px rgba(0, 0, 0, 0.66), 0 0 0 1px rgba(255, 255, 255, 0.07);
  }
  .card img { display: block; width: 100%%; border-radius: 26px; }
  .card.back { top: 620px; transform: translateX(-50%%) rotate(-3deg) scale(0.97); opacity: 0.62; }
  .card.front { top: 1080px; transform: translateX(-50%%) rotate(2.4deg); }

  /* Three phones: one facing you, two turned away behind it. The corner radius shrinks with the
     phone, because a 58px radius on a 430px phone is a pill, not a phone. */
  .trio { position: absolute; left: 0; right: 0; top: 640px; height: 1280px; }
  .trio .phone { top: 168px; }
  .trio .phone.centre {
    left: 50%%; top: 22px; width: 556px; padding: 11px; border-radius: 50px; z-index: 2;
  }
  .trio .phone.centre img { border-radius: 40px; }
  .trio .phone.side { width: 430px; padding: 9px; border-radius: 42px; opacity: 0.92; }
  .trio .phone.side img { border-radius: 34px; }
  .trio .phone.left { left: 21%%; transform: translateX(-50%%) rotate(-6deg); }
  .trio .phone.right { left: 79%%; transform: translateX(-50%%) rotate(6deg); }
""" % dict(w=W, h=H, ground=GROUND, accent=ACCENT, ink=INK, body=BODY)

TEMPLATE = """<!doctype html>
<html><head><meta charset="utf-8"><style>%(css)s</style></head>
<body><div class="glow"></div>%(body)s</body></html>"""


def frame_html(frame: dict, sources: str) -> str:
    src = data_uri(os.path.join(sources, frame["src"]))
    if frame["kind"] == "portrait":
        art = '<div class="phone"><img src="%s"></div>' % src
    elif frame["kind"] == "trio":
        left = data_uri(os.path.join(sources, frame["src2"]))
        right = data_uri(os.path.join(sources, frame["src3"]))
        art = ('<div class="trio">'
               '<div class="phone side left"><img src="%s"></div>'
               '<div class="phone side right"><img src="%s"></div>'
               '<div class="phone centre"><img src="%s"></div>'
               "</div>") % (left, right, src)
    else:
        back = data_uri(os.path.join(sources, frame["src2"]))
        art = ('<div class="card back"><img src="%s"></div>'
               '<div class="card front"><img src="%s"></div>') % (back, src)
    parts = []
    if frame.get("eyebrow"):
        parts.append('<div class="eyebrow">Seamless</div>')
    parts.append("<h1>%s</h1>" % frame["head"])
    parts.append("<p>%s</p>" % frame["sub"])
    if frame.get("chip"):
        parts.append('<div class="chip">%s</div>' % frame["chip"])
    body = '%s<div class="copy">%s</div>' % (art, "".join(parts))
    return TEMPLATE % dict(css=CSS, body=body)


def feature_html(sources: str) -> str:
    left = data_uri(os.path.join(sources, FEATURE["left"]))
    right = data_uri(os.path.join(sources, FEATURE["right"]))
    css = CSS + """
      html, body { width: %(fw)dpx; height: %(fh)dpx; }
      .copy { left: 62px; right: 470px; top: 50%%; transform: translateY(-50%%); }
      h1 { font-size: 52px; line-height: 1.08; }
      p { margin-top: 16px; font-size: 22px; max-width: none; }
      .eyebrow { font-size: 17px; margin-bottom: 16px; }
      .mini {
        position: absolute; width: 176px; padding: 6px; border-radius: 26px;
        background: linear-gradient(160deg, #34353B, #0D0E12);
        box-shadow: 0 26px 60px rgba(0, 0, 0, 0.62), 0 0 0 1px rgba(255, 255, 255, 0.07);
      }
      .mini img { display: block; width: 100%%; border-radius: 21px; }
      .mini.one { right: 250px; top: 74px; transform: rotate(-7deg); }
      .mini.two { right: 58px; top: 120px; transform: rotate(6deg); }
    """ % dict(fw=FW, fh=FH)
    body = (
        '<div class="copy"><div class="eyebrow">Seamless</div><h1>%s</h1><p>%s</p></div>'
        '<div class="mini one"><img src="%s"></div>'
        '<div class="mini two"><img src="%s"></div>'
    ) % (FEATURE["head"], FEATURE["sub"], left, right)
    return TEMPLATE % dict(css=css, body=body)


def icon_html() -> str:
    """The launcher VectorDrawable as an SVG, at the size Play asks for.

    A VectorDrawable is an SVG with different attribute names: a viewport instead of a viewBox,
    #AARRGGBB instead of #RRGGBB, and a group whose scale is applied before its translation, which
    is the order SVG writes right to left. Nothing here uses gradients or clip paths, so that is
    the whole of the translation.
    """
    root = ET.parse(ICON["src"]).getroot()
    port = (float(root.get(ANDROID + "viewportWidth")), float(root.get(ANDROID + "viewportHeight")))
    parts = []
    for group in root.iter("group"):
        dx = group.get(ANDROID + "translateX", "0")
        dy = group.get(ANDROID + "translateY", "0")
        sx = group.get(ANDROID + "scaleX", "1")
        sy = group.get(ANDROID + "scaleY", "1")
        parts.append('<g transform="translate(%s,%s) scale(%s,%s)">' % (dx, dy, sx, sy))
        for path in group.iter("path"):
            colour = path.get(ANDROID + "fillColor", "#FF000000")
            alpha = path.get(ANDROID + "fillAlpha")
            opacity = ' fill-opacity="%s"' % alpha if alpha else ""
            parts.append('<path fill="#%s"%s d="%s"/>' % (
                colour[3:] if len(colour) == 9 else colour.lstrip("#"),
                opacity, path.get(ANDROID + "pathData")))
        parts.append("</g>")
    svg = ('<svg xmlns="http://www.w3.org/2000/svg" width="%d" height="%d" viewBox="0 0 %g %g">'
           "%s</svg>") % (ICON["size"], ICON["size"], port[0], port[1], "".join(parts))
    return ("<!doctype html><html><head><meta charset=\"utf-8\"><style>"
            "html,body{margin:0;padding:0;background:transparent}</style></head>"
            "<body>%s</body></html>") % svg


def render(browser: str, html: str, out: str, size: tuple) -> None:
    with tempfile.TemporaryDirectory() as work:
        page = os.path.join(work, "frame.html")
        with open(page, "w", encoding="utf-8") as handle:
            handle.write(html)
        subprocess.run([
            browser,
            "--headless=new",
            "--disable-gpu",
            "--hide-scrollbars",
            "--force-device-scale-factor=1",
            "--window-size=%d,%d" % size,
            # Transparent unless the page paints a ground of its own, which every frame does.
            # The icon does not, and keeps the rounded corners Play draws its own shadow around.
            "--default-background-color=00000000",
            "--virtual-time-budget=4000",
            "--screenshot=" + out,
            "--user-data-dir=" + os.path.join(work, "profile"),
            "file:///" + page.replace(os.sep, "/"),
        ], check=True, capture_output=True)
    print("wrote", os.path.relpath(out, ROOT), "%dx%d" % size)


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--sources", required=True, help="folder holding the raw screenshots")
    parser.add_argument("--out", default=OUT)
    args = parser.parse_args()

    # Chrome resolves a relative --screenshot against its own working directory, not ours,
    # which quietly wrote a whole set of frames somewhere nobody was looking.
    args.out = os.path.abspath(args.out)
    browser = browser_path()
    phones = os.path.join(args.out, "phoneScreenshots")
    os.makedirs(phones, exist_ok=True)
    for frame in FRAMES:
        render(browser, frame_html(frame, args.sources), os.path.join(phones, frame["out"]), (W, H))
    render(browser, feature_html(args.sources), os.path.join(args.out, FEATURE["out"]), (FW, FH))
    render(browser, icon_html(), os.path.join(args.out, ICON["out"]), (ICON["size"], ICON["size"]))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
