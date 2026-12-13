from pathlib import Path
p=Path(__file__).resolve().parent
(p/'index.html').write_text((p/'template.html').read_text().replace('/*CORE*/',(p/'core.js').read_text()).replace('/*GRAPH*/',(p/'graph.js').read_text()).replace('/*UPGRADE*/',(p/'upgrade.js').read_text()).replace('/*APP*/',(p/'app.js').read_text()).replace('/*NATIVE_POLICY*/',(p/'native-policy.js').read_text()).replace('/*NATIVE*/',(p/'native.js').read_text()),encoding='utf-8')
