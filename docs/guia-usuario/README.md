# Guía de usuario de Pulsia

[`Pulsia-Guia-de-uso.pdf`](Pulsia-Guia-de-uso.pdf) es la guía para quien usa la app: crear la cuenta, instalar la app en el celular, conectar a Pulsito en Telegram y registrar todo. Está pensada para personas sin conocimientos técnicos. Se puede mandar tal cual.

| Archivo | Qué es |
|---|---|
| `guia.html` | La fuente de la guía. Se edita acá y se vuelve a generar el PDF |
| `shots/` | Capturas de la app en tamaño celular, con la cuenta demo (datos ficticios) |
| `scripts/` | Los scripts que sacan las capturas y generan el PDF |

## Volver a generar el PDF

Hace falta Python, Google Chrome y Playwright. Playwright usa el Chrome instalado, así que no descarga otro navegador:

```bash
python -m venv .venv-guia
.venv-guia/Scripts/python -m pip install playwright      # en Linux/macOS: .venv-guia/bin/python
```

Si solo cambiaste textos de `guia.html`, alcanza con:

```bash
.venv-guia/Scripts/python docs/guia-usuario/scripts/render.py docs/guia-usuario/guia.html docs/guia-usuario/Pulsia-Guia-de-uso.pdf
```

## Volver a sacar las capturas

Hacelo si cambió algo de la app que se ve en la guía. Con la app local levantada y la cuenta demo cargada:

```bash
docker compose up -d --build
python scripts/seed_demo.py
.venv-guia/Scripts/python docs/guia-usuario/scripts/shots1.py docs/guia-usuario/shots   # pantallas completas
.venv-guia/Scripts/python docs/guia-usuario/scripts/shots2.py docs/guia-usuario/shots   # tarjetas y formularios
.venv-guia/Scripts/python docs/guia-usuario/scripts/shots3.py docs/guia-usuario/shots   # pestaña Telegram
```

Algunas cosas a tener en cuenta:

- **Pestaña Telegram.** En local, el botón muestra el bot de prueba del `.env`. `shots3.py` lo reemplaza en la captura por **`@PulsitoAppBot`**, el bot de producción. Si cambia el usuario del bot, actualizalo en ese script y en `guia.html`.
- **Capturas sin usar.** `shots1.py` también genera capturas que la guía no usa: las de página completa (`*-full.png`) y algunas pantallas enteras. Borralas antes del commit; la guía usa solo las que aparecen en `guia.html`.
- **Datos de las capturas.** Usá siempre la cuenta demo, nunca una cuenta con datos reales: las capturas se suben al repo.
