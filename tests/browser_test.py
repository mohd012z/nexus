from playwright.sync_api import sync_playwright
from pathlib import Path
import json
p=Path(__file__).resolve().parents[1]
with sync_playwright() as pw:
 b=pw.chromium.launch(executable_path='/usr/bin/chromium',args=['--no-sandbox'])
 for w,h in [(390,844),(932,430),(1440,900)]:
  page=b.new_page(viewport={'width':w,'height':h}); errors=[]; page.on('pageerror',lambda e: errors.append(str(e)))
  page.goto('http://127.0.0.1:8765/'); page.locator('#question').fill('/calc 6*7');page.locator('#send').click();page.locator('#messages').get_by_text('Hasil: 42').wait_for()
  def tab(v):page.locator(f'[data-tab="{v}"]:visible').click()
  tab('workflow');page.get_by_role('button',name='Run graph',exact=True).click();page.wait_for_function("JSON.parse(localStorage.getItem('nexus-v7-checkpoint') || '{}').done?.n2?.text === '108'");page.reload();tab('workflow');page.get_by_role('button',name='Resume saved',exact=True).click();page.wait_for_function("document.querySelectorAll('.dag-node[data-state=done]').length === 2");page.get_by_role('button',name='Clear checkpoint',exact=True).click();assert page.evaluate("localStorage.getItem('nexus-v7-checkpoint') === null");page.locator('#flowTemplate').select_option('calculator');page.locator('#runFlow').click();assert '108' in page.locator('#flowResult').inner_text()
  page.locator('#flowFile').set_input_files({'name':'test.json','mimeType':'application/json','buffer':json.dumps({'name':'Sample','nodes':[{'name':'External','type':'n8n-nodes-base.httpRequest'}],'connections':{}}).encode()});page.locator('#flowMode').get_by_text('Inspection only').wait_for() if False else page.wait_for_function("document.getElementById('runFlow').disabled")
  assert page.locator('#runFlow').is_disabled();page.locator('#resetFlow').click();assert not page.locator('#runFlow').is_disabled()
  tab('knowledge');page.locator('#files').set_input_files({'name':'manual.txt','mimeType':'text/plain','buffer':b'Waveball maintenance schedule daily'});page.wait_for_function("document.getElementById('docCount').textContent==='1'");page.locator('#docQuery').fill('Waveball');page.locator('#docSearch').click();assert 'manual.txt' in page.locator('#docHits').inner_text()
  tab('chat');page.locator('#newMobile' if w<=720 else '#newSide').click();page.locator('#question').fill('/calc 2+3');page.locator('#send').click();assert 'Hasil: 5' in page.locator('#messages').inner_text();page.reload();assert 'Hasil: 5' in page.locator('#messages').inner_text()
  for v in ['chat','workflow','agents','knowledge','models']:
   tab(v);assert page.evaluate('document.documentElement.scrollWidth <= innerWidth'),(w,v)
  assert not errors,errors
  tab('chat');page.screenshot(path=str(p/f'preview-{w}.png'));print(f'PASS {w}x{h}: chat, workflow, inert n8n import, knowledge, persistence, five tabs, viewport width, no JS errors')
  page.close()
 b.close()
