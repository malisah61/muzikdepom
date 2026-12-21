#!/usr/bin/env python3
"""Telefona gidecek APK'yı emülatörde bir kullanıcı gibi dener.

Sınadıkları: uygulama açılıyor mu, parça ve radyo çalıyor mu, ana ekrana dönünce ve ekran kapanınca
çalmaya devam ediyor mu, YouTube oynatıcısı açılıyor mu, küçük pencere ve geçişler çalışıyor mu.
Ekran görüntüleri `ekranlar/` klasörüne, özet `ekranlar/rapor.md` dosyasına yazılır.

YouTube, bulut sunucularına video vermiyor ("robot olmadığını doğrula"). Bu yüzden iki deneme var:
asıl APK ile gerçek kaynaklar, `deneme` derlemesiyle (taklit YouTube oynatıcısı) iki oynatıcı arasındaki geçişler.

Kullanım: araclar/emulator_denemesi.py app-release.apk app-deneme.apk
"""

import os
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

APP = "com.mehmetalisahin.muzikdepom"
PKG = APP
MAIN = f"{PKG}/{APP}.MainActivity"
OUT = "ekranlar"
VIDEO = "https://youtu.be/jNQXAC9IVRw"

report = []
failures = []


def adb(*args, binary=False, timeout=90):
    try:
        done = subprocess.run(["adb", *args], capture_output=True, timeout=timeout)
    except subprocess.TimeoutExpired:
        return b"" if binary else ""
    return done.stdout if binary else done.stdout.decode("utf-8", "replace")


def shell(command, timeout=90):
    return adb("shell", command, timeout=timeout)


def shot(name):
    data = adb("exec-out", "screencap", "-p", binary=True)
    if data:
        with open(f"{OUT}/{name}.png", "wb") as file:
            file.write(data)


def check(name, ok, detail=""):
    line = f"- {'GEÇTİ' if ok else 'KALDI'}: {name}" + (f" ({detail})" if detail else "")
    print(line, flush=True)
    report.append(line)
    if not ok:
        failures.append(name)
    return ok


def note(text):
    print("  " + text, flush=True)
    report.append("  " + text)


def nodes():
    for _ in range(5):
        if "dumped" in shell("uiautomator dump /sdcard/ekran.xml 2>&1"):
            raw = adb("exec-out", "cat", "/sdcard/ekran.xml", binary=True)
            try:
                return list(ET.fromstring(raw).iter("node"))
            except ET.ParseError:
                pass
        time.sleep(1.5)
    return []


def box(node):
    x1, y1, x2, y2 = map(int, re.findall(r"\d+", node.get("bounds")))
    return x1, y1, x2, y2


def find(text, exact=True, tree=None):
    for node in tree if tree is not None else nodes():
        for value in (node.get("text", ""), node.get("content-desc", "")):
            if (value == text) if exact else (text.lower() in value.lower()):
                x1, y1, x2, y2 = box(node)
                if x2 > x1 and y2 > y1:
                    return node
    return None


def wait_for(text, seconds=30, exact=True):
    end = time.time() + seconds
    while time.time() < end:
        node = find(text, exact)
        if node is not None:
            return node
        time.sleep(1.5)
    return None


def tap(node):
    x1, y1, x2, y2 = box(node)
    shell(f"input tap {(x1 + x2) // 2} {(y1 + y2) // 2}")
    time.sleep(1.2)


def tap_text(text, seconds=20, exact=True):
    node = wait_for(text, seconds, exact)
    if node is None:
        note(f"“{text}” ekranda bulunamadı")
        return False
    tap(node)
    return True


def to_tab(name):
    """Açık oynatıcıyı, klavyeyi ve alt sayfaları kapatıp istenen sekmeye gider."""
    for _ in range(5):
        node = find(name)
        if node is not None and find("Depom") is not None:
            tap(node)
            return True
        shell("input keyevent 4")
        time.sleep(1.5)
    note(f"{name} sekmesine gidilemedi")
    return False


def session():
    """Uygulamanın medya oturumu: (durum, konum ms, açıklama)."""
    dump = shell("dumpsys media_session")
    for block in re.split(r"\n(?=\s{4,6}\S.*" + re.escape(PKG) + ")", dump):
        if PKG not in block:
            continue
        state = re.search(r"state=PlaybackState \{state=(?:\w+\()?(\d+)\)?, position=(-?\d+)", block)
        about = re.search(r"description=(.*)", block)
        if state:
            return int(state.group(1)), int(state.group(2)), (about.group(1).strip() if about else "")
    return 0, 0, ""


def audio_running():
    """Ses sistemine göre uygulama şu an gerçekten ses veriyor mu?"""
    uid = re.search(r"uid:(\d+)", shell(f"pm list packages -U {PKG}"))
    dump = shell("dumpsys audio")
    players = [line for line in dump.splitlines() if "AudioPlaybackConfiguration" in line]
    return any(uid and f"u/pid:{uid.group(1)}/" in line and "state:started" in line for line in players)


def wait_playing(seconds=40):
    end = time.time() + seconds
    while time.time() < end:
        if session()[0] == 3:
            return True
        time.sleep(1.5)
    return False


def crashes():
    log = adb("logcat", "-d", "-b", "crash")
    return log if PKG in log else ""


def scroll_up_to(text, tries=6):
    """Sayfayı başa doğru kaydırıp yazıyı ekranda arar (yavaş emülatörde tek kaydırma yetmiyor)."""
    for _ in range(tries):
        if find(text) is not None:
            return True
        shell("input swipe 540 700 540 2000 300")
        time.sleep(1.2)
    return find(text) is not None


def back_to_app():
    shell(f"am start -n {MAIN}")
    time.sleep(2.5)


def wake():
    shell("input keyevent 224")
    time.sleep(1)
    shell("wm dismiss-keyguard")
    time.sleep(1.5)


def start(apk, package):
    global PKG, MAIN
    PKG = package
    MAIN = f"{PKG}/{APP}.MainActivity"
    adb("install", "-r", "-g", apk, timeout=180)
    shell("settings put system screen_off_timeout 1800000")
    shell("settings put global window_animation_scale 1")
    adb("logcat", "-c")
    shell(f"am start -W -n {MAIN}")


def test_home():
    ok = wait_for("Türkçe müzik", 40) is not None
    check("Uygulama açılıyor", ok and not crashes())
    time.sleep(12)
    shot("01-ana-sayfa")
    shell("input swipe 540 1700 540 500 350")
    time.sleep(5)
    shot("02-ana-sayfa-devam")
    shell("input swipe 540 1700 540 300 350")
    time.sleep(5)
    shot("03-ana-sayfa-son")


def test_stream_in_background():
    back_to_app()
    to_tab("Ara")
    time.sleep(2)
    shot("04-ara")
    tap_text("Pop")
    if not tap_text("Çal", 40):
        shot("hata-tur")
        return check("Tür listesi açılıyor", False)
    playing = wait_playing()
    check("Audius parçası çalıyor", playing, session()[2])
    shot("05-liste-ve-mini-oynatici")
    shell(f"am start -n {MAIN} --ez oynaticiyi_ac true")
    time.sleep(4)
    shot("06-oynatici")

    shell("input keyevent 3")
    time.sleep(12)
    check("Ana ekrana dönünce çalmaya devam ediyor", session()[0] == 3 and audio_running())
    shell("cmd statusbar expand-notifications")
    time.sleep(3)
    shot("07-bildirim")
    shell("cmd statusbar collapse")
    time.sleep(1)

    shell("input keyevent 127")
    time.sleep(2)
    before = session()
    shell("input keyevent 126")
    time.sleep(2)
    shell("input keyevent 223")
    time.sleep(60)
    off = "Asleep" in shell("dumpsys power | grep mWakefulness=") or "Dozing" in shell("dumpsys power | grep mWakefulness=")
    alive = session()[0] == 3 and audio_running()
    shell("input keyevent 127")
    time.sleep(2)
    after = session()
    moved = (after[1] - before[1]) / 1000
    changed = before[2] != after[2]
    check(
        "Ekran kapalıyken çalmaya devam ediyor",
        off and alive and (changed or moved > 50),
        f"ekran kapalı={off}, {'parça değişti' if changed else f'{moved:.0f} saniye ilerledi'}",
    )
    shell("input keyevent 126")
    time.sleep(3)
    shell("input keyevent 224")
    time.sleep(3)
    title = session()[2]
    shell("input keyevent 87")
    time.sleep(6)
    check("Kilit ekranından sonraki parçaya geçiliyor", session()[2] != title, f"{title} → {session()[2]}")
    wake()


def test_turkish():
    """Türkçe türler: sayfa açılıyor, ilk birkaç radyodan en az ikisi gerçekten çalıyor mu?"""
    back_to_app()
    to_tab("Ana sayfa")
    scroll_up_to("Arabesk")
    tap_text("Arabesk")
    time.sleep(3)
    shot("08-arabesk")
    rows = [n for n in nodes() if "için seçenekler" in n.get("content-desc", "")]
    check("Arabesk radyoları listeleniyor", len(rows) >= 4, f"{len(rows)} satır")
    heard = []
    for row in rows[:4]:
        y1, y2 = box(row)[1], box(row)[3]
        shell(f"input tap 420 {(y1 + y2) // 2}")
        time.sleep(1)
        if wait_playing(20):
            time.sleep(2)
            heard.append(session()[2])
    check("Türkçe radyolar çalıyor", len(heard) >= 2, "; ".join(heard))
    shell("input keyevent 4")
    time.sleep(1)
    # Taş plak: ses adresi çalma anında bulunuyor
    shell("input swipe 950 640 150 640 250")
    time.sleep(1)
    if not tap_text("Taş plak", 6):
        shell("input swipe 950 640 150 640 250")
        tap_text("Taş plak", 6)
    if tap_text("Çal", 25):
        check("Taş plak çalıyor", wait_playing(45), session()[2])
    shot("08b-tas-plak")


def test_radio():
    back_to_app()
    to_tab("Ana sayfa")
    scroll_up_to("Türkiye radyoları")
    tree = nodes()
    title = find("Türkiye radyoları", tree=tree)
    if title is None:
        shot("hata-radyo")
        return check("Radyo bölümü görünüyor", False)
    y = box(title)[3] + 150
    shell(f"input tap 160 {y}")
    ok = wait_playing(45)
    time.sleep(8)
    check("Radyo çalıyor", ok and audio_running(), session()[2])
    tree = nodes()
    title = find("Türkiye radyoları", tree=tree)
    if title is not None:
        x1, y1, x2, y2 = box(title)
        shell(f"input tap 980 {(y1 + y2) // 2}")
    time.sleep(4)
    shot("09-radyolar")
    shell(f"am start -n {MAIN} --ez oynaticiyi_ac true")
    time.sleep(3)
    shot("10-radyo-oynatici")
    tap_text("Beğen")
    shell("input keyevent 4")
    time.sleep(1)


def test_search():
    to_tab("Ara")
    time.sleep(1)
    field = find("Şarkı, sanatçı, radyo ya da YouTube linki")
    if field is None:
        shot("hata-arama")
        return check("Arama kutusu bulunuyor", False)
    tap(field)
    shell("input text 'istanbul'")
    shell("input keyevent 66")
    ok = wait_for("Arka planda çalan şarkılar", 30) is not None
    time.sleep(10)
    shot("11-arama-sonuclari")
    check("Arama sonuç getiriyor", ok)


def choose_place(label):
    """"YouTube şarkıları nerede çalsın?" sorusunu yanıtlar. Telefonda YouTube uygulaması yoksa soru çıkmaz."""
    if wait_for("YouTube şarkıları nerede çalsın?", 6) is None:
        return False
    return tap_text(label, 5)


def top_app():
    found = re.search(r"(?:topResumedActivity|mResumedActivity|ResumedActivity).*? ([\w.]+)/", shell("dumpsys activity activities"))
    return found.group(1) if found else ""


def test_hand_over():
    """Premium yolu: YouTube şarkısı YouTube'un kendi uygulamasında açılmalı, buradaki müzik susmalı."""
    if not shell("pm path com.google.android.youtube").strip():
        return note("Bu emülatörde YouTube uygulaması yok, devretme sınanamadı")
    back_to_app()
    to_tab("Ana sayfa")
    shell("input swipe 540 600 540 2000 250")
    time.sleep(1)
    tap_text("Ayarlar")
    time.sleep(2)
    tap_text("YouTube uygulamasında", 8)
    shot("22-ayar-youtube")
    shell("input keyevent 4")
    adb("logcat", "-c")
    share(VIDEO)
    wait_for("Listeye ekle", 25)
    shot("23-paylas-premium")
    tap_text("Çal")
    time.sleep(8)
    shot("24-youtube-uygulamasi")
    sent = [line for line in adb("logcat", "-d").splitlines() if "START u0" in line and "com.google.android.youtube" in line]
    note(sent[0][:260] if sent else "YouTube'a giden istek günlükte yok")
    # Emülatördeki YouTube sürümü eski olduğu için kendisi tarayıcıya yönlendirebiliyor; isteğin ona ulaşması yeter.
    check("YouTube şarkısı YouTube uygulamasına devrediliyor", any("cmp=com.google.android.youtube/" in x for x in sent), f"öndeki uygulama: {top_app()}")
    check("Devredince buradaki müzik susuyor", session()[0] != 3)
    shell("am force-stop com.google.android.youtube")
    back_to_app()


def test_youtube():
    shell(f"am start -a android.intent.action.SEND -t text/plain --es android.intent.extra.TEXT '{VIDEO}' -n {MAIN}")
    ok = wait_for("Listeye ekle", 25) is not None
    time.sleep(2)
    shot("12-youtube-paylasildi")
    check("YouTube'dan paylaşılan video tanınıyor", ok)
    tap_text("Çal")
    time.sleep(2)
    shot("13-nerede-calsin")
    choose_place("Müzik Depom’un içinde")
    time.sleep(15)
    shot("14-youtube-oynatici")
    for line in adb("logcat", "-d").splitlines():
        if "MuzikDepom" in line and "YouTube" in line or "chromium" in line and "CONSOLE" in line:
            note(line[:400])
    state = web_audio = audio_running()
    note(f"YouTube sesi ses sisteminde görünüyor: {web_audio}")
    shell("input keyevent 4")
    time.sleep(3)
    shot("15-youtube-altta")
    shell("input keyevent 3")
    time.sleep(5)
    shot("16-kucuk-pencere")
    pip = "mode=pinned" in shell("dumpsys activity activities") or "pinned" in shell("dumpsys activity activities | grep -i windowingMode")
    if state:
        check("Küçük pencereye geçiyor", pip)
    else:
        note(f"YouTube bu sunucuda çalmadığı için küçük pencere sınanamadı (pencere={pip})")
    back_to_app()


def test_youtube_site():
    to_tab("Ara")
    if find("YouTube’da", exact=False) is None:
        tap_text("Aramayı temizle", 5)
    ok = tap_text("YouTube’da", 10, exact=False)
    time.sleep(22)
    shot("17-youtube-sitesi")
    check("Uygulama içi YouTube açılıyor", ok and find("YouTube") is not None)
    # İlk sonuca dokun: video değil, seçenekler açılmalı.
    shell("input tap 380 640")
    picked = wait_for("Listeye ekle", 15) is not None
    time.sleep(2)
    shot("17b-youtube-secim")
    note(f"Siteden video seçimi: {picked}")
    if picked:
        shell("input keyevent 4")
        time.sleep(1)


def pinned():
    return "pinned" in shell("dumpsys activity activities | grep -iE 'windowingMode|mWindowingMode|mode='")


def share(link):
    shell(f"am start -a android.intent.action.SEND -t text/plain --es android.intent.extra.TEXT '{link}' -n {MAIN}")


def on_stage():
    """Taklit YouTube oynatıcısı çalıyor mu? (Duraklat düğmesi görünür, medya oturumu ise susar.)"""
    return session()[0] != 3 and find("Duraklat") is not None


def open_player():
    shell(f"am start -n {MAIN} --ez oynaticiyi_ac true")
    time.sleep(2.5)


def to_video():
    """Önceki düğmesiyle sıranın başındaki videoya döner."""
    open_player()
    if not on_stage():
        # İlk basış parçayı başa alır, hemen ardından gelen ikincisi önceki parçaya geçer.
        node = wait_for("Önceki", 8)
        if node is not None:
            x1, y1, x2, y2 = box(node)
            shell(f"input tap {(x1 + x2) // 2} {(y1 + y2) // 2}; sleep 0.6; input tap {(x1 + x2) // 2} {(y1 + y2) // 2}")
            time.sleep(4)
    return on_stage()


def test_two_players():
    """Aynı sırada bir YouTube parçası ve bir Audius parçası: ekran açıkken biri, kapanınca diğeri çalmalı."""
    wait_for("Türkçe müzik", 40)
    share(VIDEO)
    wait_for("Listeye ekle", 25)
    tap_text("Çal")
    note(f"Nerede çalsın sorusu çıktı: {choose_place('Müzik Depom’un içinde')}")
    time.sleep(5)
    shot("30-taklit-oynatici")
    check("YouTube sahnesi çalıyor", on_stage())

    # Sıraya arka planda çalabilen bir parça ekle
    shell("input keyevent 4")
    time.sleep(1.5)
    shot("31-video-altta")
    to_tab("Ara")
    tap_text("Pop")
    wait_for("Karıştır", 30)
    more = find("için seçenekler", exact=False)
    if more is not None:
        tap(more)
        tap_text("Sıranın sonuna ekle", 8)
    time.sleep(1)

    # Videonun sonuna sar; bitince sıradaki parça kendiliğinden başlamalı
    open_player()
    bar = find("Parçanın neresinde")
    if bar is not None:
        x1, y1, x2, y2 = box(bar)
        shell(f"input tap {x1 + int((x2 - x1) * 0.94)} {(y1 + y2) // 2}")
    time.sleep(1)
    shot("32-video-sonu")
    moved = wait_playing(40)
    check("Video bitince sıradaki parça kendiliğinden başlıyor", moved, session()[2])
    check("Önceki düğmesi videoya dönüyor", to_video())

    # Kulaklık düğmesi
    shell("input keyevent 79")
    time.sleep(2)
    check("Kulaklık düğmesi videoyu duraklatıyor", find("Çal") is not None and not on_stage())
    shell("input keyevent 79")
    time.sleep(2)
    check("Kulaklık düğmesi videoyu sürdürüyor", on_stage())

    # Başka uygulamaya geçince küçük pencere
    shell("input keyevent 3")
    time.sleep(4)
    shot("33-kucuk-pencere")
    check("Başka uygulamaya geçince küçük pencere açılıyor", pinned())
    back_to_app()
    time.sleep(1)
    check("Uygulamaya dönünce küçük pencere büyüyor, video sürüyor", not pinned() and on_stage())

    # Geri tuşuyla çıkınca da küçük pencere
    shell("input keyevent 4")
    time.sleep(1)
    to_tab("Ana sayfa")
    shell("input keyevent 4")
    time.sleep(4)
    check("Geri tuşuyla çıkınca da küçük pencere açılıyor", pinned())
    back_to_app()

    # Karartma: ekran açık ve video çalıyor olmalı, ilk dokunuş yalnızca ekranı açmalı
    open_player()
    tap_text("Karart", 8)
    time.sleep(3)
    shot("33b-karartma")
    shell("settings put system screen_off_timeout 15000")
    time.sleep(22)
    awake = "Awake" in shell("dumpsys power | grep mWakefulness=")
    shell("settings put system screen_off_timeout 1800000")
    shell("input tap 540 1500")
    time.sleep(2)
    check("Karartılmışken ekran kapanmıyor, video sürüyor", awake and on_stage())

    # Ekran kapanınca video susmalı, sıradaki arka plan parçası çalmalı
    def screen_off(name):
        shell("input keyevent 223")
        time.sleep(8)
        quick = session()
        time.sleep(25)
        late = session()
        check(
            name,
            quick[0] == 3 and late[0] == 3 and audio_running(),
            f"{quick[2]} durum={quick[0]}, 25 sn sonra durum={late[0]}",
        )
        wake()

    screen_off("Ekran kapanınca videodan arka plan parçasına geçiyor")
    back_to_app()
    shot("34-ekran-acilinca")
    if to_video():
        shell("input keyevent 3")
        time.sleep(4)
        screen_off("Küçük pencere açıkken ekran kapanınca da geçiyor")
    back_to_app()


def test_resume_after_kill():
    """Uygulama tamamen kapatılıp açılınca son sıra yerinde durmalı, kendiliğinden çalmamalı."""
    before = session()[2]
    shell("input keyevent 127")
    time.sleep(2)
    shell(f"am force-stop {PKG}")
    time.sleep(2)
    back_to_app()
    time.sleep(6)
    after = session()
    check("Kapatılıp açılınca son sıra duruyor", after[0] != 3 and find("Çal") is not None, f"önce {before}, sonra {after[2]}")
    tap_text("Çal", 8)
    check("Kaldığı yerden çalıyor", wait_playing(30), session()[2])
    shot("35-kaldigi-yerden")


def test_shelf():
    to_tab("Depom")
    time.sleep(2)
    tap_text("Yeni liste")
    time.sleep(2)
    shell("input text 'Yolculuk'")
    time.sleep(1)
    tap_text("Kaydet")
    time.sleep(2)
    shot("18-yeni-liste")
    to_tab("Depom")
    time.sleep(2)
    shot("19-depom")
    check("Liste oluşturuluyor", find("Yolculuk") is not None)
    to_tab("Ana sayfa")
    shell("input swipe 540 600 540 2000 250")
    time.sleep(1)
    tap_text("Ayarlar")
    time.sleep(2)
    shot("20-ayarlar")


def run(steps):
    for step in steps:
        try:
            step()
        except Exception as error:  # bir adım çökse de diğerleri denensin
            check(step.__name__, False, repr(error))
        crash = crashes()
        if crash:
            check("Çökme yok", False, step.__name__)
            lines = [re.sub(r"^.*?AndroidRuntime: ", "", line) for line in crash.splitlines()]
            for line in [x for x in lines if "Caused by" in x or "Exception" in x][:6]:
                note(line[:300])
            with open(f"{OUT}/cokme-{step.__name__}.txt", "w") as file:
                file.write(crash)
            adb("logcat", "-c")
            adb("logcat", "-b", "crash", "-c")
            back_to_app()


def main():
    os.makedirs(OUT, exist_ok=True)
    report.append(f"# Android {shell('getprop ro.build.version.release').strip()}")
    start(sys.argv[1], APP)
    run([test_home, test_turkish, test_stream_in_background, test_radio, test_search, test_youtube, test_youtube_site, test_shelf, test_hand_over])
    shell(f"am force-stop {PKG}")
    if len(sys.argv) > 2:
        report.append("\n# Taklit oynatıcıyla geçişler")
        start(sys.argv[2], APP + ".deneme")
        run([test_two_players, test_resume_after_kill])
    with open(f"{OUT}/ses-sistemi.txt", "w") as file:
        file.write(shell("dumpsys audio")[:200000] + "\n=====\n" + shell("dumpsys media_session"))
    with open(f"{OUT}/gunluk.txt", "w") as file:
        keep = re.compile(r"MuzikDepom|chromium|cr_|AndroidRuntime|ExoPlayer|MediaSessionService|ForegroundService", re.I)
        file.write("\n".join(line for line in adb("logcat", "-d", timeout=120).splitlines() if keep.search(line)))
    with open(f"{OUT}/rapor.md", "w") as file:
        file.write("\n".join(report) + "\n")
    sys.exit(1 if failures else 0)


if __name__ == "__main__":
    main()
