#!/usr/bin/env python3
"""Bedient Pendia auf einem echten oder simulierten Android über adb und prüft, was nur dort geht.

Nur mit einem Emulator benutzen (google_apis-Abbild): Das Skript verstellt die Uhr und löscht App-Daten.
Aufruf: python3 tools/geraetetest.py <apk> <Ordner für Bilder>
"""
import datetime as dt
import json
import pathlib
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

APK, OUT = sys.argv[1], pathlib.Path(sys.argv[2])
OUT.mkdir(parents=True, exist_ok=True)
PKG = "app.pendia"
FILES = f"/data/data/{PKG}/files"


def adb(*args, check=True, binary=False):
    r = subprocess.run(["adb", *args], capture_output=True, timeout=120)
    if check and r.returncode:
        raise RuntimeError(f"adb {args}: {r.stderr.decode()} {r.stdout.decode()}")
    return r.stdout if binary else r.stdout.decode(errors="replace")


def sh(cmd, check=True):
    return adb("shell", cmd, check=check)


API = int(sh("getprop ro.build.version.sdk"))
DE = API >= 33  # Beide Sprachen abdecken: neues Android auf Deutsch, altes auf Englisch


def t(de, en):
    return de if DE else en


def nodes():
    for _ in range(8):
        out = sh("uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; cat /sdcard/ui.xml", check=False)
        if "<hierarchy" in out:
            return list(ET.fromstring(out[out.index("<?xml"):]).iter("node"))
        time.sleep(1)
    raise RuntimeError("Bildschirm nicht lesbar")


def box(n):
    return [int(v) for v in re.findall(r"\d+", n.get("bounds"))]


def match(n, text):
    return text in (n.get("text"), n.get("content-desc")) or (text.endswith("…") and (n.get("text") or n.get("content-desc") or "").startswith(text[:-1]))


def find(text, wait=20):
    end = time.time() + wait
    while True:
        for n in nodes():
            if match(n, text):
                return n
        if time.time() > end:
            shot("fehler")
            raise AssertionError(f"Nicht gefunden: {text}. Sichtbar: {[n.get('text') for n in nodes() if n.get('text')]}")
        time.sleep(0.5)


def tap(text):
    x1, y1, x2, y2 = box(find(text))
    sh(f"input tap {(x1 + x2) // 2} {(y1 + y2) // 2}")
    time.sleep(0.8)


def tap_id(resource):
    end = time.time() + 15
    while time.time() < end:
        for n in nodes():
            if n.get("resource-id") == resource:
                x1, y1, x2, y2 = box(n)
                sh(f"input tap {(x1 + x2) // 2} {(y1 + y2) // 2}")
                return
        time.sleep(0.5)
    shot("fehler")
    raise AssertionError(f"Nicht gefunden: {resource}")


W, H = [int(v) for v in re.findall(r"(\d+)x(\d+)", sh("wm size"))[-1]]


def scroll_to(text, tries=14):
    for _ in range(tries):
        for n in nodes():
            if match(n, text) and box(n)[3] < H * 0.86:
                return n
        sh(f"input swipe {W // 2} {int(H * .7)} {W // 2} {int(H * .4)} 400")
        time.sleep(0.6)
    shot("fehler")
    raise AssertionError(f"Beim Scrollen nicht gefunden: {text}")


def shot(name):
    (OUT / f"api{API}_{name}.png").write_bytes(adb("exec-out", "screencap", "-p", binary=True))


def ok(msg):
    print(f"OK    {msg}", flush=True)


def launch():
    sh(f"am start -W -n {PKG}/.MainActivity")
    time.sleep(1)


def data():
    return json.loads(sh(f"cat {FILES}/pendia.json"))


def set_clock(when):
    # Android merkt den Zeitsprung selbst und verschickt TIME_SET an die Apps
    print("      Uhr:", sh(f"date {when:%m%d%H%M%Y.%S}").strip(), flush=True)


def restart_android(then=None):
    """Startet Android neu, ohne den Emulator zu verlieren. Apps bekommen danach BOOT_COMPLETED."""
    sh("setprop sys.boot_completed 0; setprop ctl.restart zygote", check=False)
    if then:
        set_clock(then)
    time.sleep(5)
    adb("wait-for-device")
    end = time.time() + 180
    while sh("getprop sys.boot_completed", check=False).strip() != "1" and time.time() < end:
        time.sleep(2)
    time.sleep(20)
    sh("input keyevent 82; wm dismiss-keyguard", check=False)


def notification():
    out = sh("dumpsys notification --noredact")
    part = [b for b in out.split("NotificationRecord(") if f"pkg={PKG}" in b[:200]]
    m = re.search(r"android\.text=String \((.*?)\)\n", part[0], re.S) if part else None
    return m.group(1) if m else None


def wait_notification(seconds):
    end = time.time() + seconds
    while time.time() < end:
        n = notification()
        if n:
            return n
        time.sleep(3)
    return None


def main():
    adb("root")
    time.sleep(2)
    adb("wait-for-device")
    sh("settings put global auto_time 0; settings put global window_animation_scale 0; settings put global transition_animation_scale 0")
    sh("cmd overlay enable com.android.internal.systemui.navbar.threebutton", check=False)
    adb("uninstall", PKG, check=False)
    adb("install", APK)
    # Sprache und Zeitzone festlegen, dafür startet die Oberfläche von Android einmal neu
    sh(f"setprop persist.sys.locale {'de-DE' if DE else 'en-US'}; setprop persist.sys.timezone Europe/Berlin")
    restart_android()
    global boot
    boot = sh("pidof system_server").strip()
    day = dt.date.today()
    set_clock(dt.datetime.combine(day, dt.time(8, 55)))

    # --- Einrichtung
    launch()
    tap(t("Ich habe das gelesen und verstanden", "I have read and understood this"))
    shot("01_einrichtung")
    tap(t("Weiter", "Next"))
    tap("Mounjaro")
    tap(t("Weiter", "Next"))
    tap(t("Pendia starten", "Start Pendia"))
    time.sleep(2)
    if API >= 33:
        # Erlaubnis zuerst ablehnen: Die App muss es zeigen
        for n in nodes():
            if "deny" in (n.get("resource-id") or ""):
                x1, y1, x2, y2 = box(n)
                sh(f"input tap {(x1 + x2) // 2} {(y1 + y2) // 2}")
                break
        find("Android blockiert die Benachrichtigungen…")
        shot("02_blockiert")
        ok("Blockierte Benachrichtigungen werden angezeigt")
        sh(f"pm grant {PKG} android.permission.POST_NOTIFICATIONS")
        sh("input keyevent HOME")
        launch()
        assert not any(match(n, "Android blockiert die Benachrichtigungen…") for n in nodes())
        ok("Hinweis verschwindet nach der Erlaubnis")
    assert data()["setupDone"] and data()["reminder"]["hour"] == 9
    ok("Einrichtung gespeichert")

    # --- Erinnerung über den echten Alarm
    sh("input keyevent HOME")
    set_clock(dt.datetime.combine(day, dt.time(8, 59, 40)))
    text = wait_notification(240)
    assert text and t("Heute ist dein Spritztag", "Today is your injection day") in text, text
    ok(f"Alarm löst Erinnerung aus: {text}")
    sh("cmd statusbar expand-notifications", check=False)
    time.sleep(2)
    shot("03_erinnerung")

    # --- Erinnerung antippen öffnet das Formular
    tap(t("Spritztag", "Injection day"))
    find(t("Dosis (mg)", "Dose (mg)"))
    ok("Antippen der Erinnerung öffnet das Formular")
    tap("2,5 mg" if DE else "2.5 mg")
    save = box(find(t("Speichern", "Save")))
    nav = re.search(r"type=navigationBars.*?frame=\[\d+,(\d+)\]", sh("dumpsys window")) or re.search(r"ITYPE_NAVIGATION_BAR.*?mFrame=\[\d+,(\d+)\]", sh("dumpsys window"))
    if nav:
        assert save[3] <= int(nav.group(1)), f"Speichern {save} liegt hinter der Navigationsleiste ab {nav.group(1)}"
        ok("Speichern liegt über der Navigationsleiste")
    shot("04_spritze")
    scroll_to(t("Bauch links unten", "Belly, left lower"))
    tap(t("Bauch links unten", "Belly, left lower"))
    tap(t("Speichern", "Save"))
    inj = data()["injections"]
    assert len(inj) == 1 and inj[0]["doseMg"] == 2.5 and inj[0]["site"] == "BELLY_LEFT_LOWER", inj
    time.sleep(1)
    assert notification() is None
    ok("Spritze gespeichert, Hinweis weggeräumt")

    # --- Neustart der App und beschädigte Datei
    sh(f"am force-stop {PKG}")
    launch()
    find(t("in 7 Tagen", "in 7 days"))
    shot("05_start")
    ok("Daten sind nach dem Neustart da")
    sh(f"am force-stop {PKG}")
    sh(f"truncate -s 200 {FILES}/pendia.json")
    launch()
    find(t("Verstanden", "Got it"))
    shot("06_wiederhergestellt")
    tap(t("Verstanden", "Got it"))
    assert len(data()["injections"]) == 1
    ok("Beschädigte Datei: Zweitschrift geladen")

    # --- Bearbeiten
    tap(t("Tagebuch", "Diary"))
    tap(t("Bearbeiten Spritze…", "Edit Injection…"))
    find(t("Spritze bearbeiten", "Edit injection"))
    tap("5 mg")
    tap(t("Speichern", "Save"))
    assert [i["doseMg"] for i in data()["injections"]] == [5.0]
    shot("07_tagebuch")
    ok("Bearbeiten ändert den Eintrag ohne Duplikat")

    # --- PDF
    tap(t("Einstellungen", "Settings"))
    pdf_button = t("Bericht für die Praxis (PDF)", "Report for your doctor (PDF)")
    scroll_to(pdf_button)
    shot("08_einstellungen")
    tap(pdf_button)
    time.sleep(3)
    shot("09_teilen")
    pdf = sh(f"ls /data/data/{PKG}/cache/reports/").split()
    assert len(pdf) == 1, pdf
    local = OUT / f"api{API}_bericht.pdf"
    local.write_bytes(adb("exec-out", f"cat /data/data/{PKG}/cache/reports/{pdf[0]}", binary=True))
    content = subprocess.run(["pdftotext", "-layout", str(local), "-"], capture_output=True, text=True, check=True).stdout
    for want in (t("Pendia-Bericht", "Pendia report"), "Mounjaro (Tirzepatid)", "5 mg", t("Bauch links unten", "Belly, left lower")):
        assert want in content, f"{want} fehlt im PDF:\n{content}"
    ok("PDF erzeugt und lesbar")
    sh("input keyevent BACK")
    time.sleep(1)

    # --- Sichern über den echten Dateidialog
    before = data()
    export = t("Daten exportieren (Sicherung)", "Export data (backup)")
    scroll_to(export)
    tap(export)
    time.sleep(3)
    shot("10_sichern")
    tap_id("android:id/button1")
    time.sleep(3)
    find(t("Letzte Sicherung…", "Last backup…"))
    ok("Sicherung über den Android-Dateidialog gespeichert")

    # --- Neustart über die Erinnerungszeit hinweg, ohne die App zu öffnen
    sh("input keyevent HOME")
    set_clock(dt.datetime.combine(day + dt.timedelta(days=7), dt.time(8, 50)))
    time.sleep(3)
    restart_android(then=dt.datetime.combine(day + dt.timedelta(days=7), dt.time(9, 5)))
    text = wait_notification(90)
    assert text and t("Heute ist dein Spritztag", "Today is your injection day") in text, text
    ok("Nach einem Neustart kommt die Erinnerung von allein")

    # --- App wurde beendet und der Alarm gelöscht: zwei Wochen später um 11 Uhr geöffnet
    set_clock(dt.datetime.combine(day + dt.timedelta(days=14), dt.time(8, 30)))
    time.sleep(2)
    sh(f"am force-stop {PKG}")  # löscht auch Alarm und Hinweise
    set_clock(dt.datetime.combine(day + dt.timedelta(days=14), dt.time(11, 0)))
    time.sleep(2)
    launch()
    text = wait_notification(20)
    assert text and t("Heute ist dein Spritztag", "Today is your injection day") in text, text
    ok("Verpasste Erinnerung wird nachgeholt")

    # --- Alles löschen
    tap(t("Einstellungen", "Settings")) if not any(match(n, t("Sprache", "Language")) for n in nodes()) else None
    scroll_to(t("Alle Daten löschen", "Delete all data"))
    tap(t("Alle Daten löschen", "Delete all data"))
    tap(t("Alles löschen", "Delete everything"))
    find(t("Willkommen bei Pendia", "Welcome to Pendia"))
    rest = sh(f"ls {FILES} /data/data/{PKG}/cache/reports; cat {FILES}/*.json")
    assert ".pdf" not in rest and "defekt" not in rest and "BELLY" not in rest, rest
    ok("Alles gelöscht, keine Reste")

    # --- Sicherung bei der Einrichtung einspielen, wie auf einem neuen Handy
    tap(t("Ich habe das gelesen und verstanden", "I have read and understood this"))
    restore = t("Sicherung einspielen", "Restore a backup")
    scroll_to(restore)
    shot("11_einspielen")
    tap(restore)
    time.sleep(3)
    shot("12_dateidialog")
    tap("pendia_backup_…")
    time.sleep(2)
    shot("13_bestaetigen")
    x1, y1, x2, y2 = box([n for n in nodes() if match(n, restore)][-1])
    sh(f"input tap {(x1 + x2) // 2} {(y1 + y2) // 2}")
    find(t("NÄCHSTE SPRITZE", "NEXT INJECTION"))
    assert data() == before, "Eingespielte Daten weichen ab"
    shot("14_eingespielt")
    ok("Sicherung bei der Einrichtung eingespielt, Daten identisch")

    crash = sh("logcat -d -b crash", check=False)
    assert PKG not in crash, crash
    ok("Kein Absturz im Protokoll")


boot = ""
try:
    main()
finally:
    for name, cmd in {
        "logcat": f"logcat -d -v time | grep -iE 'pendia|system_server|Watchdog|FATAL|AndroidRuntime|AlarmManager|BOOT_COMPLETED'",
        "benachrichtigungen": "dumpsys notification --noredact",
        "alarme": "dumpsys alarm | grep -B3 -A12 pendia",
        "zustand": f"date; echo 'system_server vorher {boot} jetzt'; pidof system_server; cat /data/data/{PKG}/shared_prefs/erinnerung.xml; ls -l {FILES}",
    }.items():
        (OUT / f"api{API}_{name}.txt").write_text(sh(cmd, check=False))
print("GERÄTETEST BESTANDEN")
