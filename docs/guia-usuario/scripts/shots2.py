"""Segunda tanda: recortes de tarjetas y formularios (sheets) para la guía de usuario."""
import json, sys, urllib.request
from pathlib import Path
from playwright.sync_api import sync_playwright

BASE = "http://localhost:3000"
OUT = Path(sys.argv[1]); OUT.mkdir(parents=True, exist_ok=True)
HIDE_TABBAR = ".tabbar{display:none!important}"

req = urllib.request.Request(BASE + "/api/auth/login", method="POST",
                             data=json.dumps({"email": "demo@salud.test", "password": "demo12345"}).encode(),
                             headers={"Content-Type": "application/json"})
token = json.load(urllib.request.urlopen(req))["token"]


def card(page, title, name):
    """Recorta la tarjeta (section.card) cuyo título contiene `title`."""
    loc = page.locator("section.card", has=page.locator("h3", has_text=title)).first
    loc.scroll_into_view_if_needed()
    loc.screenshot(path=OUT / f"{name}.png")


def sheet(page, label, name):
    dlg = page.get_by_role("dialog", name=label)
    dlg.wait_for(); page.wait_for_timeout(400)
    page.screenshot(path=OUT / f"{name}.png")


with sync_playwright() as p:
    browser = p.chromium.launch(channel="chrome")
    ctx = browser.new_context(viewport={"width": 390, "height": 844}, device_scale_factor=2,
                              color_scheme="light", locale="es-AR", timezone_id="America/Argentina/Buenos_Aires")
    page = ctx.new_page()

    # --- Sin sesión: recuperar contraseña
    page.goto(BASE + "/"); page.evaluate("localStorage.setItem('pulsia.theme','light')"); page.reload()
    page.get_by_role("button", name="¿Olvidaste tu contraseña?").click(); page.wait_for_timeout(300)
    page.screenshot(path=OUT / "10-recuperar.png")

    # --- Con sesión
    page.evaluate(f"localStorage.setItem('pulsia.token', {json.dumps(token)})")

    # Telegram sin vincular
    page.goto(BASE + "/telegram"); page.wait_for_timeout(1000)
    page.locator("section.card").first.screenshot(path=OUT / "11-telegram-card.png")

    # Hoy: tarjetas
    page.goto(BASE + "/"); page.wait_for_timeout(1200); page.add_style_tag(content=HIDE_TABBAR)
    card(page, "Medicación de hoy", "12-hoy-medicacion")
    card(page, "Signos vitales", "13-hoy-signos")

    # Registrar presión y glucosa desde Hoy (con valores de ejemplo, sin guardar)
    page.get_by_role("button", name="＋ Presión").click()
    dlg = page.get_by_role("dialog", name="Registrar presión"); dlg.wait_for()
    nums = dlg.locator("input[type=number], input[inputmode=numeric]")
    if nums.count() >= 2:
        nums.nth(0).fill("125"); nums.nth(1).fill("82")
    sheet(page, "Registrar presión", "14-form-presion")
    page.keyboard.press("Escape"); page.wait_for_timeout(400)
    page.get_by_role("button", name="＋ Glucosa").click()
    dlg = page.get_by_role("dialog", name="Registrar glucosa"); dlg.wait_for()
    n = dlg.locator("input[type=number], input[inputmode=numeric], input[inputmode=decimal]")
    if n.count() >= 1:
        n.nth(0).fill("98")
    sheet(page, "Registrar glucosa", "15-form-glucosa")
    page.keyboard.press("Escape"); page.wait_for_timeout(400)

    # Medicación: formulario nuevo con ejemplo
    page.goto(BASE + "/medicacion"); page.wait_for_timeout(1000)
    page.get_by_role("button", name="＋ Nueva").click()
    dlg = page.get_by_role("dialog", name="Nueva medicación"); dlg.wait_for()
    dlg.get_by_placeholder("Ej: Siderblut").fill("Losartán")
    dlg.get_by_placeholder("Ej: 1 comprimido").fill("50 mg")
    dlg.get_by_placeholder("Ej: con el desayuno").fill("Con el desayuno")
    sheet(page, "Nueva medicación", "16-form-medicacion")
    page.keyboard.press("Escape"); page.wait_for_timeout(400)

    # Semana: cabecera y formularios de turno, estudio y comida
    page.goto(BASE + "/semana"); page.wait_for_timeout(1200)
    page.screenshot(path=OUT / "17-semana-top.png")
    page.add_style_tag(content=HIDE_TABBAR)
    for label, title, name in [("Agregar turnos", "Nuevo turno", "18-form-turno"),
                               ("Agregar estudios", "Nuevo estudio", "19-form-estudio"),
                               ("Agregar dieta", "Nueva comida", "20-form-comida")]:
        btn = page.get_by_role("button", name=label)
        btn.scroll_into_view_if_needed(); btn.click()
        sheet(page, title, name)
        page.keyboard.press("Escape"); page.wait_for_timeout(400)

    # Signos: parte de arriba con el gráfico
    page.goto(BASE + "/signos"); page.wait_for_timeout(1500)
    page.screenshot(path=OUT / "21-signos-top.png")

    # Informe
    page.goto(BASE + "/signos/informe"); page.wait_for_timeout(1500)
    page.screenshot(path=OUT / "22-informe-top.png")

    # Cuenta: recordatorios y objetivos
    page.goto(BASE + "/cuenta"); page.wait_for_timeout(1000); page.add_style_tag(content=HIDE_TABBAR)
    card(page, "Recordatorios de medición", "23-cuenta-recordatorios")
    card(page, "Mis objetivos", "24-cuenta-objetivos")
    browser.close()
print("ok")
