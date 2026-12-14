"""Browser exercise for the embedded template editor, using the web fallback storage."""
from pathlib import Path
import argparse
from playwright.sync_api import sync_playwright
p=argparse.ArgumentParser();p.add_argument('--executable');p.add_argument('--screenshots',default='ui-test-results/planner');a=p.parse_args();out=Path(a.screenshots);out.mkdir(parents=True,exist_ok=True)
html=Path('app/src/main/assets/index.html').read_text().replace("const EMBED=new URLSearchParams(location.search).get('embed');","const EMBED='sched';")
shim='<script>const m=new Map();Object.defineProperty(window,"localStorage",{value:{getItem:k=>m.get(k)??null,setItem:(k,v)=>m.set(k,String(v))}})</script>'
results=[]
def check(ok,msg):
 results.append(('PASS ' if ok else 'FAIL ')+msg);assert ok,msg
try:
 with sync_playwright() as w:
  b=w.chromium.launch(executable_path=a.executable,args=['--no-sandbox'])
  for width,height in [(320,620),(360,720),(360,380),(768,1024)]:
   page=b.new_page(viewport={'width':width,'height':height},is_mobile=True,has_touch=True);page.set_default_timeout(5000);page.route('**/*',lambda r:r.abort());errors=[];page.on('pageerror',lambda e:errors.append(str(e)));page.set_content(html.replace('<head>','<head>'+shim,1));page.evaluate("editSid='weekday';openItem('sched',null,'09:00','10:00')");l=page.locator
   l('#fName').fill('Study test');l('#fAlert [data-v="notify"]').click();l('#fLead [data-v="2"]').click();check(page.evaluate("getSeg('fLead')==='2'"),f'{width}x{height}: selects 2-minute reminder');check(page.evaluate("document.querySelector('#sheet .in').getBoundingClientRect().height>=innerHeight*.95"),f'{width}x{height}: full-height editor');l('#sheet button[onclick="saveItem()"]',).scroll_into_view_if_needed();check(l('#sheet button[onclick="saveItem()"]').is_visible(),f'{width}x{height}: save reachable');
   if width==360 and height==380:page.screenshot(path=str(out/'routine-short-360.png'))
   l('#sheet button[onclick="saveItem()"]').click();check(page.evaluate("S.schedules.weekday.items.some(x=>x.name==='Study test'&&x.lead===2&&x.alert==='notify')"),f'{width}x{height}: reminder persisted in template');page.evaluate("openItem('sched',S.schedules.weekday.items.find(x=>x.name==='Study test').id)");check(page.evaluate("getSeg('fLead')==='2'"),f'{width}x{height}: reminder reopens selected');l('#fLead [data-v="5"]').click();l('#sheet button[onclick="saveItem()"]').click();check(page.evaluate("JSON.parse(localStorage.getItem('routine')).schedules.weekday.items.some(x=>x.name==='Study test'&&x.lead===5)"),f'{width}x{height}: changes saved');check(not errors,f'{width}x{height}: no browser errors {errors}');page.close()
  b.close()
finally:
 (out/'planner-results.txt').write_text('\n'.join(results)+'\n');print(f'{sum(x.startswith("PASS") for x in results)}/{len(results)} assertions passed')
