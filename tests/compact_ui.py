from pathlib import Path
from playwright.sync_api import sync_playwright
root=Path(__file__).resolve().parents[1]
mock="""window.mockNative={available:true,ready:true,verified:false,model:'fixture.gguf',bytes:100,job:0,busy:false,picking:false,progress:100,detail:'fixture'};
window.NexusNative={state:()=>JSON.stringify(window.mockNative),generate:()=>{Object.assign(window.mockNative,{job:1,busy:true,phase:'generating',preview:''});return 1;},cancel:()=>{Object.assign(window.mockNative,{busy:false,error:'Cancelled',detail:'Cancelled'});},pickModel:()=>{},loadModel:()=>-1,unloadModel:()=>-1};"""
with sync_playwright() as pw:
    browser=pw.chromium.launch()
    page=browser.new_page(viewport={'width':390,'height':844},is_mobile=True,has_touch=True)
    page.add_init_script(mock)
    page.goto((root/'index.html').as_uri())
    q=page.locator('#question')
    q.fill('Selamat pagi')
    page.set_viewport_size({'width':390,'height':360})
    page.evaluate('window.nexusImeChanged(true)')
    page.wait_for_function("document.documentElement.classList.contains('ime-open')")
    page.wait_for_function("document.querySelector('.composer').getBoundingClientRect().bottom <= innerHeight + 1")
    assert q.is_visible() and page.locator('#send').is_visible()
    assert not page.locator('#mobileNav').is_visible()
    assert page.evaluate("document.documentElement.scrollWidth <= innerWidth")
    page.locator('#send').click()
    page.evaluate("Object.assign(window.mockNative,{preview:'Selamat pagi, apa khabar?'})")
    page.locator('#nativePreview').get_by_text('Selamat pagi, apa khabar?').wait_for()
    page.evaluate("Object.assign(window.mockNative,{busy:false,result:'Selamat pagi, apa khabar?',generated:8,inputTokens:20,detail:'Complete'})")
    page.wait_for_function("document.getElementById('status').textContent.includes('tok/s overall')")
    assert page.locator('#messages').get_by_text('Selamat pagi, apa khabar?').is_visible()
    page.evaluate('window.nexusImeChanged(false)')
    page.set_viewport_size({'width':390,'height':844})
    page.locator('#mobileMenuToggle').click()
    page.locator('#mobileNav').wait_for(state='visible')
    page.locator('#mobileMenuToggle').click()
    assert not page.locator('#mobileNav').is_visible()
    print('PASS compact viewport, composer, keyboard mode, native mock streaming, final metrics, navigation recovery')
    browser.close()
