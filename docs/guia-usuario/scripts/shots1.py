"""Primera tanda de capturas de Pulsia (local, cuenta demo) en tamaño celular."""
import json, sys, urllib.request
from pathlib import Path
from playwright.sync_api import sync_playwright

BASE = "http://localhost:3000"
OUT = Path(sys.argv[1])
OUT.mkdir(parents=True, exist_ok=True)

req = urllib.request.Request(BASE + "/api/auth/login", method="POST",
                             data=json.dumps({"email": "demo@salud.test", "password": "demo12345"}).encode(),
                             headers={"Content-Type": "application/json"})
token = json.load(urllib.request.urlopen(req))["token"]

with sync_playwright() as p:
    browser = p.chromium.launch(channel="chrome")
    ctx = browser.new_context(viewport={"width": 390, "height": 844}, device_scale_factor=2,
                              color_scheme="light", locale="es-AR", timezone_id="America/Argentina/Buenos_Aires")
    page = ctx.new_page()

    # Pantalla de login, sin sesión
    page.goto(BASE + "/")
    page.evaluate("localStorage.setItem('pulsia.theme','light')")
    page.reload(); page.wait_for_timeout(800)
    page.screenshot(path=OUT / "01-login.png")
    page.get_by_role("button", name="Crear cuenta").first.click(); page.wait_for_timeout(300)
    page.screenshot(path=OUT / "02-registro.png")

    # Con sesión
    page.evaluate(f"localStorage.setItem('pulsia.token', {json.dumps(token)})")
    for name, path in [("03-hoy", "/"), ("04-semana", "/semana"), ("05-medicacion", "/medicacion"),
                       ("06-signos", "/signos"), ("07-informe", "/signos/informe"),
                       ("08-telegram", "/telegram"), ("09-cuenta", "/cuenta")]:
        page.goto(BASE + path); page.wait_for_timeout(1200)
        page.screenshot(path=OUT / f"{name}.png")
        page.screenshot(path=OUT / f"{name}-full.png", full_page=True)
    browser.close()
print("ok")
