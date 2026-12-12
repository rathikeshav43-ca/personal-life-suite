"""Form regression tests using browser interactions; shim is local test-only."""
from pathlib import Path
import argparse,json
from playwright.sync_api import sync_playwright
p=argparse.ArgumentParser();p.add_argument('--screenshots',default='ui-test-results/details');p.add_argument('--executable');p.add_argument('--storage-shim',action='store_true');a=p.parse_args()
out=Path(a.screenshots);out.mkdir(parents=True,exist_ok=True)
html=Path('app/src/finance/assets/finance_pro.html').read_text();results=[]
shim='''<script>for(const k of ['localStorage','sessionStorage']){const data=new Map();Object.defineProperty(window,k,{value:{getItem:k=>data.get(k)??null,setItem:(k,v)=>data.set(k,String(v)),removeItem:k=>data.delete(k),clear:()=>data.clear(),key:i=>[...data.keys()][i]??null,get length(){return data.size}}})}</script>'''
def check(ok,msg):
    results.append(('PASS ' if ok else 'FAIL ')+msg);print(results[-1],flush=True);assert ok,msg
try:
 with sync_playwright() as w:
    b=w.chromium.launch(executable_path=a.executable,args=['--no-sandbox'])
    for width,height in [(320,640),(360,720),(412,800),(768,1024)]:
      page=b.new_page(viewport={'width':width,'height':height},is_mobile=True,has_touch=True,device_scale_factor=1);page.set_default_timeout(5000);errors=[];page.on('pageerror',lambda e:errors.append(str(e)));page.on('dialog',lambda d:d.accept())
      page.route('**/*',lambda r:r.fulfill(body=html,content_type='text/html') if not a.storage_shim and r.request.url=='http://finance-test.local/' else r.abort())
      def load(seed=None):
        if a.storage_shim:page.set_content(html.replace('<head>','<head>'+shim+'<script>for(const [k,v] of Object.entries('+json.dumps(seed or {})+'))localStorage.setItem(k,v)</script>',1))
        else:page.goto('http://finance-test.local/')
        page.wait_for_function('typeof suiteNavigate==="function" && document.querySelector("#summaryCards").children.length>0')
      def loc(s):return page.locator(s)
      def click(s):loc(s).click()
      def sel(s,v):loc(s).select_option(v);check(loc(s).input_value()==v,f'{width}: {s} selected {v}')
      def nav(id):page.evaluate('(id)=>suiteNavigate(id)',id)
      def create(prefix,name,selector=None):
        field=loc(selector or '#'+prefix+'-subcat');parent=field.locator('..').locator('..');parent.get_by_role('button',name='Create expense category').click();parent.get_by_role('textbox',name='New expense category name').fill(name);parent.get_by_role('button',name='Save category').click();check(field.input_value()==name,f'{width}: new category selected immediately ({prefix})')
      def state():return page.evaluate('entries.map(e=>({id:e.id,desc:e.Description,cat:e.Category,sub:e["Sub Category"],amount:e.Amount}))')
      def edit(id):click(f'[onclick="openEditModal(\'{id}\')"]');check(loc('#editModal').is_visible(),f'{width}: editor opened')
      def fits():return page.evaluate('''() => {let m=document.querySelector('#editModal .modal').getBoundingClientRect(), f=document.querySelector('#editModal .edit-footer').getBoundingClientRect(), i=document.querySelector('#edit-amount').getBoundingClientRect(), s=document.querySelector('#editScroll').getBoundingClientRect();return m.width>=innerWidth*.85 && m.height>=innerHeight*.7 && f.bottom<=innerHeight+1 && i.height>=48 && s.height>=100 && m.right<=innerWidth+1;}''')
      load();nav('entries');click('#newEntryToggle');loc('#inp-desc').fill('petrol at station');loc('#inp-amount').fill('1250');check(loc('#inp-subcat').input_value()=='Fuel',f'{width}: smart rule suggests fuel')
      sel('#inp-cat','Wants_Lifestyle');sel('#inp-subcat','Hobbies & recreation');loc('#inp-desc').fill('petrol revised narration');check(loc('#inp-cat').input_value()=='Wants_Lifestyle' and loc('#inp-subcat').input_value()=='Hobbies & recreation',f'{width}: manual classification survives narration edits')
      create('inp','Study materials');loc('#inp-desc').fill('petrol description again');check(loc('#inp-subcat').input_value()=='Study materials',f'{width}: new category not overwritten')
      page.get_by_role('button',name='Save Transaction',exact=True).click();r=state()[0];id=r['id'];check(r['sub']=='Study materials' and r['cat']=='Wants_Lifestyle' and r['amount']==1250,f'{width}: saved entry has selected values')
      edit(id);check(fits(),f'{width}: full-sized edit form with reachable footer');check(loc('#edit-subcat').input_value()=='Study materials',f'{width}: saved category reopens correctly')
      if width==360:page.screenshot(path=str(out/'edit-full-360.png'))
      sel('#edit-cat','Needs');sel('#edit-subcat','Medicines');loc('#edit-amount').fill('1500');loc('#edit-desc').fill('Edited classification');page.get_by_role('button',name='Save changes').click();check(state()[0]['sub']=='Medicines' and state()[0]['cat']=='Needs' and state()[0]['amount']==1500,f'{width}: edit updates stored fields');check('Medicines' in loc('#entryTable').inner_text(),f'{width}: ledger displays updated classification')
      nav('dashboard');loc('#subCatChart').scroll_into_view_if_needed();check('Medicines' in loc('#subCatChart').text_content(),f'{width}: dashboard reflects changed category');nav('entries');edit(id);create('edit','Prescription delivery');page.get_by_role('button',name='Save changes').click();check(state()[0]['sub']=='Prescription delivery',f'{width}: create during edit and save')
      edit(id);sel('#edit-subcat','Electricity');page.get_by_role('button',name='Cancel',exact=True).click();check(state()[0]['sub']=='Prescription delivery',f'{width}: cancel preserves record')
      edit(id);loc('#edit-amount').fill('0');page.get_by_role('button',name='Save changes').click();check(loc('#editModal').is_visible() and state()[0]['amount']==1500,f'{width}: invalid edit stays open and preserves original');loc('#edit-amount').fill('1500');check(not loc('#editFeedback').is_visible(),f'{width}: stale validation feedback clears when corrected');page.set_viewport_size({'width':width,'height':360});check(fits(),f'{width}: editor fits shortened viewport')
      if width==360:page.screenshot(path=str(out/'edit-short-viewport-360.png'))
      page.set_viewport_size({'width':width,'height':height});page.get_by_role('button',name='Close editor').click();click('#newEntryToggle');sel('#inp-cat','Needs');check(loc('#inp-subcat option[value="Prescription delivery"]').count()==1,f'{width}: category reusable in new entry')
      if width==360:
        parent=loc('#inp-subcat').locator('..').locator('..');parent.get_by_role('button',name='Create expense category').click();parent.get_by_role('textbox',name='New expense category name').fill('');parent.get_by_role('button',name='Save category').click();check(parent.get_by_role('textbox',name='New expense category name').is_visible(),'blank category rejected');parent.get_by_role('button',name='Cancel category').click();create('inp','Prescription delivery');check(loc('#inp-subcat option[value="Prescription delivery"]').count()==1,'duplicate category reuses existing option');page.screenshot(path=str(out/'new-entry-category-360.png'))
      saved=page.evaluate('Object.fromEntries(Array.from({length:localStorage.length},(_,i)=>{const k=localStorage.key(i);return [k,localStorage.getItem(k)]}))')
      if a.storage_shim:
        page.close();page=b.new_page(viewport={"width":width,"height":height},is_mobile=True,has_touch=True,device_scale_factor=1);page.set_default_timeout(5000);page.on("pageerror",lambda e:errors.append(str(e)));page.route("**/*",lambda r:r.abort());load(saved)
      else:page.reload();page.wait_for_function('document.querySelector("#summaryCards").children.length>0')
      nav('entries');check(state()[0]['sub']=='Prescription delivery',f'{width}: saved classification reloads'+(' (simulated storage)' if a.storage_shim else ' (browser storage)'));edit(id);check(loc('#edit-subcat').input_value()=='Prescription delivery',f'{width}: category restored to edit selector');page.get_by_role('button',name='Close editor').click();click('#newEntryToggle');sel('#inp-cat','Needs');check(loc('#inp-subcat option[value="Prescription delivery"]').count()==1,f'{width}: independent category catalogue survives reload')
      if width==360:
        loc('#inp-desc').fill('Split custom test');loc('#inp-amount').fill('100');click('#splitToggleBtn');sel('#split-cat-1','Needs');create('split','Custom school supplies','#split-sub-1');loc('#split-amt-1').fill('100');page.get_by_role('button',name='Save Transaction',exact=True).click();check(any(r['sub']=='Custom school supplies' and r['amount']==100 for r in state()),'split uses custom category and saves total')
        nav('recurring');loc('#rec-desc').fill('Future recurring test');loc('#rec-amount').fill('50');loc('#rec-start').fill('2090-01-01');sel('#rec-cat','Needs');create('rec','Recurring stationery');page.get_by_role('button',name='Add Recurring').click();check(page.evaluate('recurringTxns.some(r=>r["Sub Category"]==="Recurring stationery" && r.Amount===50)'),'recurring entry stores custom category');loc('#recurList').scroll_into_view_if_needed();check('Recurring stationery' in loc('#recurList').text_content(),'recurring card displays stored subcategory')
        nav('rules');page.get_by_role('button',name='Add rule').click();idx=page.evaluate('rules.length-1');rule=loc('#rulesContainer .rule-row').last;rule.locator('input').fill('custom supplies');rule.locator('input').press('Tab');rule.locator('select').first.select_option('Needs');loc(f'#rule-subcat-{idx}').select_option('Custom school supplies');check(page.evaluate('(i)=>rules[i].subcat',idx)=='Custom school supplies','rule uses reusable category');nav('entries');click('#newEntryToggle');loc('#inp-desc').fill('custom supplies');check(loc('#inp-subcat').input_value()=='Custom school supplies','saved rule populates custom category')
      check(not errors,f'{width}: no uncaught JS errors {errors}');page.close()
    b.close()
finally:
 (out/'detail-results.txt').write_text('\n'.join(results)+'\n');print(f'{sum(x.startswith("PASS") for x in results)}/{len(results)} assertions passed',flush=True)
