import os
from pathlib import Path
from playwright.sync_api import sync_playwright
root=Path(__file__).resolve().parents[1]
mock="""window.mockNative={available:true,ready:false,verified:false,model:'fixture.gguf',bytes:100,job:0,busy:false,picking:false,progress:100,detail:'fixture'};
window.received=[]; window.picks=0; window.copies=[];window.shares=[]; window.NexusNative={copyMessage:t=>window.copies.push(t),shareMessage:t=>window.shares.push(t),state:()=>JSON.stringify(window.mockNative),generate:(raw)=>{window.received.push(JSON.parse(raw));Object.assign(window.mockNative,{job:window.mockNative.job+1,busy:true,ready:true,phase:'generating',preview:'',result:'',error:''});return window.mockNative.job;},cancel:()=>{Object.assign(window.mockNative,{busy:false,error:'Cancelled',detail:'Cancelled'});},pickArtifact:()=>{window.picks++;},artifactReport:()=>'',pickModel:()=>{window.picks++;},downloadModel:()=>{window.picks++;},chooseInstalledModel:()=>{window.picks++;},loadModel:()=>-1,unloadModel:()=>-1};"""
with sync_playwright() as pw:
    opts={"executable_path":os.environ["NEXUS_CHROMIUM"]} if os.environ.get("NEXUS_CHROMIUM") else {}
    browser=pw.chromium.launch(**opts)
    page=browser.new_page(viewport={'width':390,'height':844},is_mobile=True,has_touch=True)
    page.add_init_script("try{localStorage.setItem('nexus.agent.profile','doctor')}catch{};"+mock)
    page.goto((root/'index.html').as_uri());page.wait_for_function("document.getElementById('mode').value==='auto'")
    print('chat area',page.locator('#messages').bounding_box()['height'])
    assert not page.locator('#mobileNav').is_visible(), 'navigation must be hidden until menu opened'
    assert page.locator('#mobileMenuToggle').is_visible()
    assert page.locator('#messages').bounding_box()['height'] > 650
    assert page.locator('#question').is_visible() and page.locator('#send').is_visible()
    page.locator('#mobileMenuToggle').click()
    assert page.locator('#mobileNav').is_visible()
    page.locator('#mobileNav [data-tab="models"]').click()
    assert not page.locator('#mobileNav').is_visible()
    assert page.locator('#view-models').is_visible()
    assert not page.locator('#ggufCatalog button').first.is_visible()
    page.locator('#ggufCatalog summary').click()
    page.locator('#ggufCatalog button').first.click()
    assert page.evaluate('window.picks')==1
    page.locator('#mobileMenuToggle').click();page.locator('#mobileNav [data-tab="agents"]').click()
    assert not page.get_by_text('Planned · not active').count()
    page.locator('#mobileMenuToggle').click();page.locator('#mobileNav [data-tab="chat"]').click()
    def send(q):
        page.locator('#question').fill(q);page.locator('#send').click()
        page.wait_for_function('window.mockNative.busy')
    def complete():
        page.evaluate("Object.assign(window.mockNative,{busy:false,result:'Fixture reply',generated:8,inputTokens:20,detail:'Complete'})")
        page.wait_for_function("document.getElementById('status').textContent.includes('tok/s overall')")
        page.locator('#send').wait_for(state='visible')
        page.wait_for_function("!document.getElementById('send').disabled")
    assert not page.evaluate('window.mockNative.ready')
    send('website nexus')
    assert page.evaluate("window.received.at(-1).at(-1).content")=='website nexus', 'stale doctor profile must not leak into ordinary chat'
    page.evaluate("Object.assign(window.mockNative,{preview:'Streaming fixture'})")
    page.locator('#nativePreview').get_by_text('Streaming fixture').wait_for()
    complete()
    page.get_by_role('button',name='Copy user message').click()
    page.get_by_role('button',name='Share assistant message').click()
    assert page.evaluate('window.copies.at(-1)')=='website nexus'
    assert page.evaluate('window.shares.at(-1)')=='Fixture reply'
    page.locator('#attach').click();page.get_by_role('button',name='Coding Doctor',exact=True).click()
    assert page.locator('#armedProfile').is_visible()
    send('repair code');assert '[Agent profile: doctor]' in page.evaluate("window.received.at(-1).at(-1).content")
    complete();assert not page.locator('#armedProfile').is_visible()
    send('normal chat');assert page.evaluate("window.received.at(-1).at(-1).content")=='normal chat'
    page.locator('#stop').click();page.wait_for_function("!document.getElementById('send').disabled")
    assert page.locator('#messages').get_by_text('Cancelled',exact=False).is_visible()
    page.set_viewport_size({'width':390,'height':360});page.evaluate('window.nexusImeChanged(true)')
    page.wait_for_function("document.documentElement.classList.contains('ime-open')")
    assert page.locator('#send').is_visible()
    assert page.evaluate("document.querySelector('.composer').getBoundingClientRect().bottom<=innerHeight+1")
    assert page.evaluate('document.documentElement.scrollWidth<=innerWidth')
    print('PASS chat-first navigation, model catalog, profile isolation, cancellation, keyboard')
    browser.close()
