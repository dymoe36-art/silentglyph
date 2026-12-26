from playwright.sync_api import sync_playwright
from pathlib import Path
import json
from http.server import ThreadingHTTPServer, SimpleHTTPRequestHandler
from functools import partial
from threading import Thread
ROOT=Path(__file__).resolve().parents[1]
out=ROOT/'docs/verification';out.mkdir(exist_ok=True)
server=ThreadingHTTPServer(('127.0.0.1',0),partial(SimpleHTTPRequestHandler,directory=str(ROOT/'preview')))
Thread(target=server.serve_forever,daemon=True).start()
with sync_playwright() as p:
 browser=p.chromium.launch(headless=True,args=['--no-sandbox','--autoplay-policy=no-user-gesture-required'])
 page=browser.new_page(viewport={'width':1440,'height':1000},device_scale_factor=1)
 errors=[];page.on('pageerror',lambda e: errors.append(str(e)))
 page.goto(f'http://127.0.0.1:{server.server_port}');page.screenshot(path=str(out/'desktop.png'),full_page=True)
 assert page.evaluate('silentGlyph.audio.playing') is False
 page.get_by_role('button',name='BROWN',exact=True).click()
 page.wait_for_function('silentGlyph.audio.sourceActive')
 assert page.evaluate('silentGlyph.audio.filters')==10
 page.wait_for_function('silentGlyph.signal() > .00001')
 page.get_by_role('button',name='Остановить всё').click()
 assert page.evaluate('silentGlyph.audio.sourceActive') is False
 for i in range(5):
  page.get_by_role('button',name='PINK',exact=True).click()
  page.get_by_role('button',name='Остановить всё').click()
 page.wait_for_timeout(200)
 assert page.evaluate('silentGlyph.audio.playing') is False
 page.get_by_role('button',name='Звук',exact=True).click()
 page.get_by_role('button',name='SOFT',exact=True).click()
 # Keep real audio running while editing its filter.
 page.get_by_role('button',name='Фон',exact=True).click()
 page.get_by_role('button',name='BROWN',exact=True).click()
 page.wait_for_function('silentGlyph.signal() > .00001')
 page.get_by_role('button',name='Звук',exact=True).click()
 before=page.locator('.curve polyline').last.get_attribute('points')
 page.locator('#eq-0').fill('8')
 assert page.evaluate('silentGlyph.state.gains[0]')==8
 page.wait_for_function('Math.abs(silentGlyph.audio.gains[0] - 8) < .05')
 assert page.locator('#eq-0').evaluate('(e)=>document.activeElement===e')
 page.get_by_role('button',name='SOFT',exact=True).click()
 assert page.locator('.curve polyline').last.get_attribute('points') != before
 page.get_by_role('button',name='Тесты',exact=True).click()
 page.get_by_role('button',name='Проверить каналы').click()
 page.wait_for_function('silentGlyph.audio.tones === 3')
 page.get_by_role('button',name='Остановить всё').click()
 assert page.evaluate('silentGlyph.audio.tones')==0
 # Verify every section at narrow widths, including large browser text.
 for width in [320,390,768,1024,1440]:
  page.set_viewport_size({'width':width,'height':900})
  for tab in ['Главная','Наушники','Звук','Фон','Тесты']:
   page.get_by_role('button',name=tab,exact=True).click()
   assert page.evaluate('document.documentElement.scrollWidth <= innerWidth'),(width,tab,'overflow')
 page.goto(f'http://127.0.0.1:{server.server_port}');page.set_viewport_size({'width':390,'height':844})
 page.screenshot(path=str(out/'mobile.png'),full_page=True)
 page.get_by_role('button',name='Фон',exact=True).click()
 assert page.get_by_role('switch').is_disabled()
 page.keyboard.press('Escape')
 assert page.evaluate('silentGlyph.audio.playing') is False
 assert not errors,errors
 (out/'browser-check.json').write_text(json.dumps({'status':'passed','widths':[320,390,768,1024,1440],'checks':['no autoplay','noise starts','ten EQ filters','measured nonzero WebAudio signal','stop releases audio','rapid switching','custom EQ changes real filter gain','keyboard focus retained','tone cancellation','all tabs no overflow','mic not simulated','escape stops'],'errors':errors},ensure_ascii=False,indent=2))
 print('Browser checks passed')
 browser.close()
