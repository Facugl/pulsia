import json, sys, urllib.request
from pathlib import Path
from playwright.sync_api import sync_playwright
BASE = "http://localhost:3000"; OUT = Path(sys.argv[1])
req = urllib.request.Request(BASE + "/api/auth/login", method="POST",
    data=json.dumps({"email": "demo@salud.test", "password": "demo12345"}).encode(), headers={"Content-Type": "application/json"})
token = json.load(urllib.request.urlopen(req))["token"]
with sync_playwright() as p:
    b = p.chromium.launch(channel="chrome")
    ctx = b.new_context(viewport={"width": 390, "height": 844}, device_scale_factor=2, color_scheme="light", locale="es-AR")
    page = ctx.new_page()
    page.goto(BASE + "/"); page.evaluate(f"localStorage.setItem('pulsia.theme','light'); localStorage.setItem('pulsia.token', {json.dumps(token)})")
    page.goto(BASE + "/telegram"); page.wait_for_timeout(1000)
    page.evaluate("document.querySelectorAll('a.btn').forEach(a => { if (a.textContent.includes('@')) a.textContent = 'Abrir @PulsitoAppBot'; })")
    page.locator("section.card").first.screenshot(path=OUT / "11-telegram-card.png")
    page.screenshot(path=OUT / "08-telegram.png")
    b.close()
print("ok")
