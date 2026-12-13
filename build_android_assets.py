from pathlib import Path
import build
p=Path(__file__).resolve().parent
out=p/'android-assets'/'index.html';out.parent.mkdir(exist_ok=True)
csp="<meta http-equiv=\"Content-Security-Policy\" content=\"default-src 'none'; script-src 'unsafe-inline'; style-src 'unsafe-inline'; img-src data: blob:; connect-src 'none'; object-src 'none'; frame-src 'none'; base-uri 'none'; form-action 'none'\">"
out.write_text((p/'index.html').read_text().replace('<meta charset="utf-8">','<meta charset="utf-8">'+csp),encoding='utf-8')
