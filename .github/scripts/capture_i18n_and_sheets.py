#!/usr/bin/env python3
"""Capture 13-locale emulator screenshots and generate contact sheets for VeilCam."""

from __future__ import annotations

import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

APP_ID = "io.appfactory.veilcam"
MAIN_ACTIVITY = f"{APP_ID}/.MainActivity"

LOCALES = [
    ("en", "values"),
    ("es", "values-es"),
    ("pt-BR", "values-pt-rBR"),
    ("fr", "values-fr"),
    ("de", "values-de"),
    ("it", "values-it"),
    ("ja", "values-ja"),
    ("ko", "values-ko"),
    ("zh-CN", "values-zh-rCN"),
    ("hi", "values-hi"),
    ("id", "values-in"),
    ("tr", "values-tr"),
    ("ar", "values-ar"),
]

RES_DIR = Path("app/src/main/res")
ARTIFACTS_DIR = Path("maestro-artifacts")
I18N_DIR = ARTIFACTS_DIR / "i18n"
BUTTONS_DIR = ARTIFACTS_DIR / "buttons"


def run_adb(*args: str, check: bool = True) -> subprocess.CompletedProcess[bytes]:
    return subprocess.run(["adb", *args], check=check, capture_output=True)


def get_screen_size() -> tuple[int, int]:
    out = run_adb("shell", "wm", "size").stdout.decode("utf-8", errors="ignore")
    m = re.search(r"(\d+)x(\d+)", out)
    if m:
        return int(m.group(1)), int(m.group(2))
    return 1080, 2400


def get_nav_settings_label(res_folder: str) -> str:
    xml_path = RES_DIR / res_folder / "strings.xml"
    tree = ET.parse(xml_path)
    for elem in tree.getroot().findall("string"):
        if elem.attrib.get("name") == "nav_settings":
            return "".join(elem.itertext()).strip()
    return "Settings"


def find_bounds_by_text(target_text: str) -> tuple[int, int] | None:
    try:
        dump = run_adb("exec-out", "uiautomator", "dump", "/dev/tty", check=False)
        raw = dump.stdout.decode("utf-8", errors="ignore")
        start = raw.find("<hierarchy")
        end = raw.rfind("</hierarchy>")
        if start < 0 or end < 0:
            return None
        xml_str = raw[start : end + len("</hierarchy>")]
        root = ET.fromstring(xml_str)
        for node in root.iter("node"):
            text = (node.attrib.get("text") or "").strip()
            desc = (node.attrib.get("content-desc") or "").strip()
            if text == target_text or desc == target_text:
                bounds = node.attrib.get("bounds", "")
                m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", bounds)
                if m:
                    x1, y1, x2, y2 = map(int, m.groups())
                    return (x1 + x2) // 2, (y1 + y2) // 2
    except Exception:
        return None
    return None


def screencap(dest: Path) -> None:
    res = run_adb("exec-out", "screencap", "-p")
    dest.write_bytes(res.stdout)


def check_logcat_crashes(locale: str, log_sink: list[str]) -> None:
    raw = run_adb("logcat", "-d", check=False).stdout.decode("utf-8", errors="ignore")
    log_sink.append(f"===== LOCALE {locale} =====\n{raw}\n")
    hits = [
        line
        for line in raw.splitlines()
        if ("FATAL EXCEPTION" in line or f"ANR in {APP_ID}" in line)
        and APP_ID in raw
    ]
    if f"Process: {APP_ID}" in raw and "FATAL EXCEPTION" in raw:
        print(f"::error::FATAL EXCEPTION detected during locale {locale}!", file=sys.stderr)
        for line in raw.splitlines():
            if "FATAL EXCEPTION" in line or APP_ID in line or "AndroidRuntime" in line:
                print(line, file=sys.stderr)
        sys.exit(1)
    if f"ANR in {APP_ID}" in raw:
        print(f"::error::ANR detected during locale {locale}!", file=sys.stderr)
        sys.exit(1)
    _ = hits


def build_contact_sheet(images: list[Path], out_path: Path, cols: int = 4) -> None:
    if not images:
        print(f"No images found for contact sheet {out_path}")
        return
    thumb_w, thumb_h = 360, 760
    label_h = 36
    pad = 16
    rows = (len(images) + cols - 1) // cols
    sheet_w = pad + cols * (thumb_w + pad)
    sheet_h = pad + rows * (thumb_h + label_h + pad)
    sheet = Image.new("RGB", (sheet_w, sheet_h), (20, 22, 26))
    draw = ImageDraw.Draw(sheet)
    font = ImageFont.load_default()

    for idx, img_path in enumerate(images):
        r, c = divmod(idx, cols)
        x = pad + c * (thumb_w + pad)
        y = pad + r * (thumb_h + label_h + pad)
        try:
            with Image.open(img_path) as im:
                im_rgb = im.convert("RGB")
                im_rgb.thumbnail((thumb_w, thumb_h), Image.Resampling.LANCZOS)
                offset_x = x + (thumb_w - im_rgb.width) // 2
                sheet.paste(im_rgb, (offset_x, y))
        except Exception as exc:
            draw.text((x + 8, y + 8), f"ERR: {exc}", fill=(255, 80, 80), font=font)
        label = img_path.stem[:42]
        draw.text((x + 4, y + thumb_h + 6), label, fill=(240, 240, 236), font=font)

    sheet.save(out_path)
    print(f"Saved contact sheet: {out_path} ({len(images)} tiles)")


def main() -> None:
    I18N_DIR.mkdir(parents=True, exist_ok=True)
    BUTTONS_DIR.mkdir(parents=True, exist_ok=True)
    run_adb("shell", "pm", "clear", APP_ID, check=False)
    screen_w, screen_h = get_screen_size()
    i18n_logs: list[str] = []

    for locale, res_folder in LOCALES:
        print(f"--- Capturing locale: {locale} ({res_folder}) ---")
        run_adb("logcat", "-c", check=False)
        run_adb("shell", "am", "force-stop", APP_ID)
        run_adb("shell", "cmd", "locale", "set-app-locales", APP_ID, "--locales", locale)
        run_adb("shell", "am", "start", "-W", "-n", MAIN_ACTIVITY)
        time.sleep(2.5)

        home_png = I18N_DIR / f"{locale}_01_home.png"
        screencap(home_png)

        settings_label = get_nav_settings_label(res_folder)
        coords = find_bounds_by_text(settings_label)
        if coords is None:
            fallback_x = int(screen_w * (0.125 if locale == "ar" else 0.875))
            fallback_y = int(screen_h * 0.91)
            coords = (fallback_x, fallback_y)
        run_adb("shell", "input", "tap", str(coords[0]), str(coords[1]))
        time.sleep(2.0)

        settings_png = I18N_DIR / f"{locale}_02_settings.png"
        screencap(settings_png)
        check_logcat_crashes(locale, i18n_logs)

    # Restore default locale
    run_adb("shell", "cmd", "locale", "set-app-locales", APP_ID, "--locales", "en", check=False)
    (ARTIFACTS_DIR / "i18n_logcat.txt").write_text("\n".join(i18n_logs), encoding="utf-8", errors="ignore")

    button_imgs = sorted(BUTTONS_DIR.glob("*.png"))
    i18n_imgs = sorted(I18N_DIR.glob("*.png"))
    build_contact_sheet(button_imgs, ARTIFACTS_DIR / "buttons_contact_sheet.png", cols=4)
    build_contact_sheet(i18n_imgs, ARTIFACTS_DIR / "i18n_contact_sheet.png", cols=4)


if __name__ == "__main__":
    main()
