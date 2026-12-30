# Run with python and playwright; CHROMIUM_PATH is optional.
from pathlib import Path
from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer
from functools import partial
from threading import Thread
from os import environ
from playwright.sync_api import sync_playwright

class QuietHandler(SimpleHTTPRequestHandler):
    def log_message(self, *args):
        pass

def serve(directory):
    server=ThreadingHTTPServer(('127.0.0.1',0),partial(QuietHandler,directory=str(directory)))
    Thread(target=server.serve_forever,daemon=True).start()
    return server,f'http://127.0.0.1:{server.server_port}/'

def launch(playwright):
    kw={'args':['--no-sandbox']}
    if environ.get('CHROMIUM_PATH'):
        kw['executable_path']=environ['CHROMIUM_PATH']
    return playwright.chromium.launch(**kw)

with sync_playwright() as playwright:
    server,url=serve(Path(__file__).resolve().parent)
    browser=launch(playwright)
    try:
        page=browser.new_page(viewport={'width':1280,'height':900})
        errors=[]
        page.on('pageerror',lambda error:errors.append(str(error)))
        page.route('https://fonts.googleapis.com/**',lambda route:route.abort())
        page.route('https://fonts.gstatic.com/**',lambda route:route.abort())
        page.goto(url)
        page.wait_for_timeout(500)
        assert page.evaluate('NeonPageMotion.nearestPage(345,300)')==1
        assert page.evaluate('NeonPageMotion.nearestPage(-100,300)')==0
        assert 0<page.evaluate('NeonPageMotion.decay(144)')<page.evaluate('NeonPageMotion.decay(72)')<1
        page.locator('.tab').nth(2).click()
        page.wait_for_function("Math.abs(document.querySelector('#pages').scrollLeft-2*document.querySelector('#pages').clientWidth)<=1")
        assert page.locator('.tab').nth(2).get_attribute('aria-selected')=='true'
        box=page.locator('.page').nth(2).locator('.row').first.bounding_box()
        page.mouse.move(box['x']+30,box['y']+30);page.mouse.down()
        page.mouse.move(box['x']+box['width']-10,box['y']+30,steps=12);page.mouse.up()
        page.wait_for_timeout(600)
        assert page.locator('#list').evaluate("(e)=>!e.classList.contains('off')")
        offset=page.locator('#pages').evaluate('(e)=>e.scrollLeft/e.clientWidth')
        assert abs(offset-round(offset))<.01 and round(offset)<2,offset
        page.locator('.page').nth(round(offset)).locator('.row').first.click()
        page.wait_for_timeout(450)
        assert page.locator('#timer').evaluate("(e)=>!e.classList.contains('off')")
        # Timer starts and pauses independently of the page controller.
        page.locator('#go').click()
        page.wait_for_timeout(250)
        assert "PAUSE" in page.locator('#go').inner_text()
        page.locator('#go').click()
        assert "RESUME" in page.locator('#go').inner_text()
        page.locator('#back').click();page.wait_for_timeout(500)
        page.emulate_media(reduced_motion='reduce')
        page.locator('.tab').nth(2).click()
        assert page.locator('#pages').evaluate("(e)=>Math.abs(e.scrollLeft-2*e.clientWidth)<1&&!e.classList.contains('controlled-scroll')")
        assert not errors,errors
        # Native touchscreen scroll remains a browser gesture, not mouse emulation.
        mobile=browser.new_page(viewport={'width':390,'height':844},is_mobile=True,has_touch=True)
        mobile.route('https://fonts.googleapis.com/**',lambda route:route.abort())
        mobile.route('https://fonts.gstatic.com/**',lambda route:route.abort())
        mobile.goto(url)
        mobile.wait_for_timeout(400)
        g=mobile.locator('.page').first.locator('.row').first.bounding_box()
        x=g['x']+g['width']-25;y=g['y']+g['height']/2
        cdp=mobile.context.new_cdp_session(mobile)
        cdp.send('Input.dispatchTouchEvent',{'type':'touchStart','touchPoints':[{'x':x,'y':y}]})
        for j in range(1,13):
            cdp.send('Input.dispatchTouchEvent',{'type':'touchMove','touchPoints':[{'x':x-j*(g['width']-50)/12,'y':y}]})
            mobile.wait_for_timeout(20)
        cdp.send('Input.dispatchTouchEvent',{'type':'touchEnd','touchPoints':[]})
        mobile.wait_for_function("document.querySelector('#pages').scrollLeft > document.querySelector('#pages').clientWidth*.6")
        assert mobile.locator('#list').evaluate("(e)=>!e.classList.contains('off')")
        assert mobile.locator('#pages').evaluate("(e)=>!e.classList.contains('controlled-scroll')")
        print('Exponential settle / nearest page / no false click / timer start and pause / reduced motion / native touch swipe: PASS')
    finally:
        browser.close();server.shutdown()
