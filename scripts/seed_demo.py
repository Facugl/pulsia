"""
Crea (o recrea) una cuenta DEMO con un mes de datos ficticios para ver la app con información:
medicación con tomas marcadas, dieta, turnos, estudios, presión, glucosa, objetivos y horarios de aviso.

Uso (con la app levantada):
    python scripts/seed_demo.py                       # contra http://localhost:3000
    python scripts/seed_demo.py http://localhost:8080 # directo al backend

Si la cuenta demo ya existe, la borra y la vuelve a crear, así los datos quedan siempre
alrededor de la fecha de hoy. No toca ninguna otra cuenta. Los datos son inventados.
"""
import json
import random
import sys
import urllib.error
import urllib.request
from datetime import date, datetime, timedelta

# Credenciales de la cuenta demo (solo para probar en local)
DEMO_EMAIL = "demo@salud.test"
DEMO_PASSWORD = "demo12345"
DEMO_NAME = "Ana Demo"

BASE = (sys.argv[1] if len(sys.argv) > 1 else "http://localhost:3000").rstrip("/")
DAYS = 30
rnd = random.Random(42)  # siempre los mismos datos
sys.stdout.reconfigure(encoding="utf-8")  # acentos bien en la consola de Windows


def call(method, path, body=None, token=None, ok=(200, 201, 202, 204)):
    req = urllib.request.Request(BASE + path, method=method,
                                 data=json.dumps(body).encode() if body is not None else None)
    req.add_header("Content-Type", "application/json")
    if token:
        req.add_header("Authorization", "Bearer " + token)
    try:
        with urllib.request.urlopen(req) as res:
            raw = res.read()
            return json.loads(raw) if raw else None
    except urllib.error.HTTPError as e:
        if e.code in ok:
            return None
        raise SystemExit(f"{method} {path} -> {e.code}: {e.read().decode()[:300]}")


def login():
    try:
        return call("POST", "/api/auth/login", {"email": DEMO_EMAIL, "password": DEMO_PASSWORD})["token"]
    except SystemExit:
        return None


# ---------- Cuenta ----------
old = login()
if old:
    call("POST", "/api/account/delete", {"password": DEMO_PASSWORD}, old)
    print("Cuenta demo anterior borrada")
token = call("POST", "/api/auth/register", {"email": DEMO_EMAIL, "password": DEMO_PASSWORD, "name": DEMO_NAME})["token"]

now = datetime.fromisoformat(call("GET", "/api/time")["now"])  # hora de la app, no la de esta PC
today = now.date()
start = today - timedelta(days=DAYS - 1)
days = [start + timedelta(days=i) for i in range(DAYS)]
iso = lambda d: d.isoformat()


def past(d, hhmm):
    """True si ese día/hora ya pasó (no se cargan mediciones ni tomas futuras)."""
    return datetime.combine(d, datetime.strptime(hhmm, "%H:%M").time()) <= now


call("PUT", "/api/account/settings", {
    "bpReminderTime": "08:00", "glucoseReminderTime": "07:30",
    "targetSystolic": 130, "targetDiastolic": 85,
    "targetGlucoseFasting": 110, "targetGlucoseAfterMeal": 180,
}, token)

# ---------- Medicación ----------
meds = [
    {"name": "Enalapril", "dose": "10 mg", "times": ["08:00", "20:00"], "startDate": iso(start - timedelta(days=60)),
     "notes": "Para la presión"},
    {"name": "Metformina", "dose": "850 mg", "times": ["08:30", "21:00"], "startDate": iso(start - timedelta(days=60)),
     "notes": "Con el desayuno y la cena"},
    {"name": "Atorvastatina", "dose": "20 mg", "times": ["22:00"], "startDate": iso(start - timedelta(days=60))},
    {"name": "Vitamina D", "dose": "1 comprimido", "times": ["09:00"], "startDate": iso(start + timedelta(days=4))},
    {"name": "Amoxicilina", "dose": "500 mg", "times": ["08:00", "16:00", "23:00"],
     "startDate": iso(start + timedelta(days=8)), "endDate": iso(start + timedelta(days=14)),
     "notes": "Antibiótico por 7 días (infección de garganta)"},
]
forgot_days = {start + timedelta(days=n) for n in (3, 11, 19, 24)}  # días con olvidos (y presión más alta)
doses = 0
for m in meds:
    med = call("POST", "/api/medications", m, token)
    first = date.fromisoformat(m["startDate"])
    last = date.fromisoformat(m["endDate"]) if m.get("endDate") else today
    for d in days:
        if d < first or d > last:
            continue
        for t in m["times"]:
            if not past(d, t):
                continue
            missed = (d in forgot_days and t >= "20:00") or rnd.random() < 0.06
            if not missed:
                call("PUT", f"/api/medications/{med['id']}/doses", {"date": iso(d), "time": t, "taken": True}, token)
                doses += 1

# ---------- Presión arterial ----------
bp = 0
for i, d in enumerate(days):
    trend = round(8 * (1 - i / DAYS))  # mejora a lo largo del mes
    if rnd.random() < 0.88 and past(d, "07:40"):
        s, di = 128 + trend + rnd.randint(-7, 8), 82 + trend // 2 + rnd.randint(-5, 5)
        note = None
        if d in forgot_days:
            s, di, note = s + 22, di + 10, "Ayer me olvidé el enalapril de la noche"
        elif rnd.random() < 0.15:
            note = rnd.choice(["Al despertar", "Antes del desayuno", "Dormí mal"])
        t = f"07:{rnd.randint(20, 55):02d}"
        call("POST", "/api/vitals/blood-pressure",
             {"systolic": s, "diastolic": di, "measuredAt": f"{iso(d)}T{t}", "notes": note}, token)
        bp += 1
    if rnd.random() < 0.35 and past(d, "21:30"):
        s, di = 120 + trend + rnd.randint(-8, 6), 78 + rnd.randint(-5, 4)
        note = rnd.choice([None, None, "Después de caminar", "En reposo"])
        call("POST", "/api/vitals/blood-pressure",
             {"systolic": s, "diastolic": di, "measuredAt": f"{iso(d)}T21:{rnd.randint(0, 30):02d}", "notes": note}, token)
        bp += 1
# Un par de valores llamativos para que se vea "Valores a revisar"
call("POST", "/api/vitals/blood-pressure", {"systolic": 92, "diastolic": 58,
     "measuredAt": f"{iso(start + timedelta(days=16))}T18:10",
     "notes": "Mareo al levantarme rápido"}, token)
call("POST", "/api/vitals/blood-pressure", {"systolic": 168, "diastolic": 102,
     "measuredAt": f"{iso(start + timedelta(days=7))}T19:45", "notes": "Con dolor de cabeza, día de mucho estrés"}, token)
bp += 2

# ---------- Glucosa ----------
gl = 0
for i, d in enumerate(days):
    if i % 2 == 0 and past(d, "07:15"):
        v = 104 + rnd.randint(-10, 16) - i // 6
        call("POST", "/api/vitals/glucose", {"value": v, "moment": "FASTING",
             "measuredAt": f"{iso(d)}T07:{rnd.randint(5, 25):02d}"}, token)
        gl += 1
    if i % 5 == 2 and past(d, "15:00"):
        v = 150 + rnd.randint(-15, 30)
        call("POST", "/api/vitals/glucose", {"value": v, "moment": "AFTER_MEAL",
             "measuredAt": f"{iso(d)}T14:{rnd.randint(30, 59):02d}", "notes": rnd.choice([None, "Almuerzo con pastas"])}, token)
        gl += 1
call("POST", "/api/vitals/glucose", {"value": 226, "moment": "AFTER_MEAL",
     "measuredAt": f"{iso(start + timedelta(days=12))}T15:20", "notes": "Cumpleaños: torta y gaseosa"}, token)
call("POST", "/api/vitals/glucose", {"value": 68, "moment": "BEFORE_MEAL",
     "measuredAt": f"{iso(start + timedelta(days=21))}T12:40", "notes": "Temblor y sudor; comí un caramelo"}, token)
call("POST", "/api/vitals/glucose", {"value": 132, "moment": "BEDTIME",
     "measuredAt": f"{iso(start + timedelta(days=25))}T23:10"}, token)
gl += 3

# ---------- Dieta ----------
MENU = {
    "BREAKFAST": ["Té con leche descremada y 2 tostadas integrales con queso blanco", "Yogur natural con avena y banana",
                  "Café con leche y pan integral con palta", "Infusión y tostadas con ricota"],
    "LUNCH": ["Pollo a la plancha con ensalada de hojas y tomate", "Merluza al horno con puré de calabaza",
              "Lentejas guisadas con verduras", "Tarta de acelga (masa integral) y ensalada",
              "Carne magra con vegetales salteados", "Fideos integrales con salsa de tomate natural"],
    "SNACK": ["Manzana y un puñado de nueces", "Yogur descremado", "Té con 2 galletas de arroz", "Pera"],
    "DINNER": ["Sopa de verduras y omelette", "Wok de pollo y vegetales", "Calabaza rellena con queso",
               "Ensalada completa con huevo duro", "Pescado con verduras al vapor", "Zapallitos rellenos"],
}
week_end = today + timedelta(days=6 - today.weekday())  # domingo de esta semana: el plan llega hasta ahí
diet = 0
d = start
while d <= week_end:
    for meal, options in MENU.items():
        if meal == "SNACK" and rnd.random() < 0.3:
            continue
        done_by = {"BREAKFAST": "10:00", "LUNCH": "14:00", "SNACK": "18:00", "DINNER": "22:00"}[meal]
        completed = past(d, done_by) and rnd.random() < 0.85
        call("POST", "/api/diet", {"date": iso(d), "mealType": meal, "description": rnd.choice(options),
                                   "completed": completed}, token)
        diet += 1
    d += timedelta(days=1)

# ---------- Turnos ----------
appointments = [
    (start + timedelta(days=2), "09:30", "Dra. Laura Méndez", "Cardiología", "Sanatorio Central, piso 3, consultorio 12",
     "Llevar registro de presión", True),
    (start + timedelta(days=10), "17:00", "Dr. Martín Ríos", "Clínica médica", "Centro Médico Norte",
     "Control por la infección de garganta", True),
    (start + timedelta(days=17), "11:15", "Lic. Sofía Paz", "Nutrición", "Consultorios del Parque, PB",
     "Llevar el plan de comidas", True),
    (today + timedelta(days=3), "10:30", "Dra. Carolina Vega", "Endocrinología", "Sanatorio Central, piso 2",
     "Llevar el informe de glucosa y la hemoglobina glicosilada", False),
    (today + timedelta(days=11), "15:45", "Dr. Pablo Ortiz", "Oftalmología", "Instituto de la Visión",
     "Fondo de ojo anual", False),
]
for d, t, doctor, specialty, location, notes, completed in appointments:
    call("POST", "/api/appointments", {"date": iso(d), "time": t, "doctor": doctor, "specialty": specialty,
                                       "location": location, "notes": notes, "completed": completed}, token)

# ---------- Estudios ----------
studies = [
    (start + timedelta(days=1), "07:30", "Análisis de sangre completo", "En ayunas de 12 horas", True),
    (start + timedelta(days=2), "09:00", "Electrocardiograma", "Antes del turno de cardiología", True),
    (start + timedelta(days=18), "08:15", "Ecografía abdominal", "Ayuno de 6 horas, vejiga llena", True),
    (today + timedelta(days=2), "08:00", "Hemoglobina glicosilada (HbA1c)", "No hace falta ayuno", False),
    (today + timedelta(days=13), "09:30", "Holter de presión 24 h", "Ir con ropa cómoda; devolverlo al día siguiente",
     False),
]
for d, t, name, notes, completed in studies:
    call("POST", "/api/studies", {"date": iso(d), "time": t, "name": name, "notes": notes, "completed": completed}, token)

print(f"Cuenta demo lista ({DEMO_EMAIL}), datos del {start} al {today} y agenda hasta {today + timedelta(days=13)}:")
print(f"  {len(meds)} medicamentos y {doses} tomas marcadas, {bp} presiones, {gl} glucosas,")
print(f"  {diet} comidas, {len(appointments)} turnos y {len(studies)} estudios.")
print("La contraseña está al principio de este script.")
