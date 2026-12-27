import sys
from pathlib import Path
from playwright.sync_api import sync_playwright
src = Path(sys.argv[1]).resolve(); out = sys.argv[2]
footer = ('<div style="width:100%;font-size:8px;color:#9b7f8c;font-family:Segoe UI,sans-serif;'
          'padding:0 16mm;display:flex;justify-content:space-between">'
          '<span>Pulsia · Guía para empezar</span><span><span class="pageNumber"></span> / <span class="totalPages"></span></span></div>')
with sync_playwright() as p:
    b = p.chromium.launch(channel="chrome"); page = b.new_page()
    page.goto(src.as_uri()); page.wait_for_load_state("networkidle")
    page.pdf(path=out, format="A4", print_background=True, display_header_footer=True,
             header_template="<div></div>", footer_template=footer,
             margin={"top": "16mm", "bottom": "18mm", "left": "16mm", "right": "16mm"})
    b.close()
print("ok")
