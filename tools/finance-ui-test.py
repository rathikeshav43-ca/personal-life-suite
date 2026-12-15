"""Browser interaction tests of the shipped WebView HTML, not Android native UI.
Run: python -m pip install playwright; python -m playwright install chromium;
python tools/finance-ui-test.py --screenshots out
For a restricted local browser: use --executable /usr/bin/chromium --storage-shim.
The shim is test-only; reload persistence is simulated in this mode.
"""
from pathlib import Path
from playwright.sync_api import sync_playwright
import argparse, re, json
parser=argparse.ArgumentParser(); parser.add_argument('--screenshots',default='ui-test-results'); parser.add_argument('--executable'); parser.add_argument('--storage-shim',action='store_true'); args=parser.parse_args()
out=Path(args.screenshots); out.mkdir(parents=True,exist_ok=True)
html=Path('app/src/finance/assets/finance_pro.html').read_text(); routes=re.findall(r'"([a-z]+)" to "[^"]+"',Path('app/src/main/java/com/dayroutine/app/SuiteNavigation.kt').read_text())
assert len(routes)==len(set(routes))==15, routes
checks=[]; issues=[]
def check(ok,msg):
    checks.append((bool(ok),msg)); print(('PASS ' if ok else 'FAIL ')+msg)
shim='''<script>for(const k of ['localStorage','sessionStorage']){const data=new Map();Object.defineProperty(window,k,{value:{getItem:k=>data.get(k)??null,setItem:(k,v)=>data.set(k,String(v)),removeItem:k=>data.delete(k),clear:()=>data.clear()}})}</script>'''
def load(page,saved=None):
    if args.storage_shim:
        seed='<script>for(const [k,v] of Object.entries('+json.dumps(saved or {})+'))localStorage.setItem(k,v)</script>'
        page.set_content(html.replace('<head>','<head>'+shim+seed,1),wait_until='domcontentloaded')
    else:
        page.goto('http://finance-test.local/',wait_until='load')
    page.wait_for_function('typeof suiteNavigate==="function" && document.querySelector("#summaryCards").children.length>0')
def navigate(page,id):
    check(page.evaluate('(id)=>suiteNavigate(id)',id),f'open {id}')
    check(page.locator('.panel.active').count()==1 and page.locator('#panel-'+id).is_visible(),f'{id}: exactly one active panel')
    check(page.title()=='PLS-section:'+id,f'{id}: native title token')
def visible_overflow(page):
    return page.evaluate('''() => { const w=document.documentElement.clientWidth;return [...document.querySelectorAll('.panel.active *,#suitePeriod *')].filter(e=>{const r=e.getBoundingClientRect();if(!r.width||!r.height||getComputedStyle(e).visibility==='hidden'||e.closest('.table-wrap,.inv-table-wrap,.tally-ledger-list,.tally-table-wrap,table,svg,.trend-bars'))return false;return r.right>w+3||r.left< -3}).map(e=>({id:e.id,cls:String(e.className).slice(0,70),tag:e.tagName,right:Math.round(e.getBoundingClientRect().right)})).slice(0,10)}''')
with sync_playwright() as w:
    b=w.chromium.launch(executable_path=args.executable,args=['--no-sandbox'])
    for width,height in [(320,640),(360,720),(412,800),(768,1024)]:
        page=b.new_page(viewport={'width':width,'height':height},is_mobile=True,has_touch=True,device_scale_factor=1)
        errors=[];page.on('pageerror',lambda e:errors.append(str(e)))
        page.on('dialog',lambda d:d.accept())
        page.route('**/*',lambda r:r.fulfill(content_type='text/html',body=html) if r.request.url=='http://finance-test.local/' and not args.storage_shim else r.abort())
        load(page)
        for id in routes:
            navigate(page,id)
            dims=page.evaluate('({client:document.documentElement.clientWidth,scroll:document.documentElement.scrollWidth,visual:visualViewport.width})')
            check(dims['scroll']<=width+2 and dims['client']<=width+2 and dims['visual']<=width+2,f'{width}px {id}: no document-wide horizontal overflow {dims}')
            over=visible_overflow(page)
            if over: issues.append((width,id,over))
            if width==360 and id in ['dashboard','entries','accounts','data','returns']: page.screenshot(path=str(out/f'finance-{id}-{width}.png'))
        navigate(page,'dashboard')
        check(not page.evaluate("suiteNavigate('tally')") and page.locator('#panel-tally').count()==0,'Tally route and panel removed')
        check(not page.locator('.header').is_visible() and not page.locator('.tabs').is_visible() and page.locator('#suiteFinanceNav').count()==0,'no duplicate legacy or bottom navigation')
        check(not page.locator('#suitePeriod').evaluate('(el)=>el.open'),'report filters initially collapsed')
        if width==360:
            page.locator('#suitePeriod summary').click();check(page.locator('#reportingPreset').is_visible(),'expand reporting filter by touch-like click')
            page.locator('#suitePeriod summary').click();check(not page.locator('#reportingPreset').is_visible(),'collapse reporting filter')
            navigate(page,'people'); page.locator('#new-person-name').fill('Test Party');page.locator('button[onclick="addPerson()"]').click();check(page.evaluate('people.some(p=>p.name==="Test Party")'),'create person through visible form')
            navigate(page,'entries')
            check(not page.locator('#addEntryForm').is_visible(),'ledger opens without long entry form')
            navigate(page,'dashboard');page.get_by_role('button',name='Add transaction').click();check(page.locator('#addEntryForm').is_visible() and page.title()=='PLS-section:entries','dashboard add opens full transaction form')
            def entry(type,desc,amt,day,person=None):
                if not page.locator('#addEntryForm').is_visible(): page.locator('#newEntryToggle').click()
                page.locator('#inp-txtype').select_option(type);page.locator('#inp-date').fill(day);page.locator('#inp-desc').fill(desc);page.locator('#inp-amount').fill(str(amt));
                if person: page.locator('#inp-person').select_option(person)
                page.get_by_role('button',name='Save Transaction',exact=True).click()
                check(page.evaluate('(d)=>entries.some(e=>e.Description===d)',desc),f'save {type} from actual transaction form');check(not page.locator('#addEntryForm').is_visible(),'successful save returns to ledger')
            entry('Income','UI salary',10000,'2026-12-01');entry('Expense','UI groceries',1500,'2026-12-02');entry('Loan_Given','UI advance',2000,'2026-12-03','Test Party');entry('Loan_Recovery','UI recovery',500,'2026-12-04','Test Party');entry('Expense','November expense',300,'2026-11-15');
            check(page.evaluate('entries.filter(isIncomeEntry).reduce((a,e)=>a+e.Amount,0)')==10000,'income excludes loan recovery')
            check(page.evaluate('entries.filter(isPersonalExpenseEntry).reduce((a,e)=>a+e.Amount,0)')==1800,'expense excludes loan advance')
            check(page.evaluate('entries.reduce((a,e)=>a+cashDirection(e)*e.Amount,0)')==6700,'net cash movement includes loan advance and recovery')
            navigate(page,'dashboard'); page.locator('#suitePeriod summary').click();page.locator('#reportingPreset').select_option('custom');page.locator('#reportingFrom').fill('2026-12-01');page.locator('#reportingTo').fill('2026-12-31');page.locator('button[onclick="applyReportingPeriod()"]').click();
            check(page.evaluate('getReportingEntries().length')==4,'custom date filter excludes November transaction')
            check(page.locator('#heroCash').inner_text()=='₹7,000' and page.locator('#heroIncome').inner_text()=='₹10,000' and page.locator('#heroExpense').inner_text()=='₹1,500','dashboard agrees with recorded cash, income and expense calculations')
            page.locator('#suitePeriod summary').click();page.wait_for_timeout(3200);page.screenshot(path=str(out/'finance-dashboard-populated-360.png'))
            navigate(page,'entries');page.locator('#newEntryToggle').click();page.locator('#inp-desc').fill('Invalid amount');page.locator('#inp-amount').fill('0');page.get_by_role('button',name='Save Transaction',exact=True).click();check(page.evaluate('entries.length')==5,'reject zero amount')
            page.locator('#inp-desc').fill('Split test');page.locator('#inp-amount').fill('100');page.locator('#splitToggleBtn').click();page.locator('#splitRows input[type=number]').fill('60');page.get_by_role('button',name='Save Transaction',exact=True).click();check(page.evaluate('entries.length')==5,'reject mismatched split amounts')
            page.locator('#splitRows input[type=number]').fill('100');page.get_by_role('button',name='Save Transaction',exact=True).click();check(page.evaluate('entries.length')==6,'accept balanced split');check(page.evaluate('document.querySelectorAll("#splitRows .split-row").length')==0,'clear split lines after save')
            split=page.evaluate('entries.find(e=>e.Description.startsWith("Split test")).id');page.locator('[onclick="deleteEntry(\''+split+'\')"]').click();check(page.evaluate('entries.length')==5,'remove test split from active ledger');page.evaluate('trashBin=trashBin.filter(e=>!e.Description.startsWith("Split test"));saveTrash()')
            page.locator('#activityFilters .ledger-detail-toggle input').check();check(page.locator('#entryTable tr:not(:has(td[colspan])) td:nth-child(5)').first.is_visible(),'accounting details remain accessible');page.locator('#activityFilters .ledger-detail-toggle input').uncheck()
            page.wait_for_timeout(3200);page.screenshot(path=str(out/'finance-entries-populated-360.png'))
            page.locator('#searchBar').fill('UI groceries');page.wait_for_timeout(500); check(page.locator('#panel-entries tbody').inner_text().find('UI groceries')>=0,'transaction search renders matching record')
            target=page.evaluate('entries.find(e=>e.Description==="UI groceries").id');page.locator(f'[onclick="deleteEntry(\'{target}\')"]').click();check(page.evaluate('entries.length')==4 and page.evaluate('trashBin.length')==1,'delete via UI moves record to trash')
            navigate(page,'data');page.get_by_role('button',name='Open trash').click();page.get_by_role('button',name='Restore',exact=True).click();check(page.evaluate('entries.length')==5 and page.evaluate('trashBin.length')==0,'restore via UI returns record to ledger')
            check(page.evaluate('suiteBack()'),'close trash modal using back hook');check(not page.locator('#trashModal').is_visible(),'trash modal closed');check(page.evaluate('suiteBack()') and page.title()=='PLS-section:dashboard','back returns home')
            check(not page.evaluate('suiteNavigate("not-a-route")'),'invalid route rejected')
            saved=page.evaluate('Object.fromEntries(["ft_entries_v2","ft_reporting_period_v1","ft_people_v1"].map(k=>[k,localStorage.getItem(k)]))')
            if args.storage_shim:
                restored=b.new_page(viewport={"width":width,"height":height},is_mobile=True,has_touch=True);restored.route("**/*",lambda r:r.abort());restored.on("pageerror",lambda e:errors.append(str(e)));load(restored,saved)
            else: page.reload(wait_until='load');restored=page
            check(restored.evaluate('entries.length')==5 and restored.evaluate('people.length')==1,'saved records load again'+(' (storage shim)' if args.storage_shim else ' (browser storage)'))
            if restored is not page: restored.close()
        check(not errors,f'{width}px: no uncaught JavaScript errors: {errors}')
        page.close()
    b.close()
(out/'layout-observations.json').write_text(json.dumps(issues,indent=2));
(out/'results.txt').write_text('\n'.join(('PASS ' if ok else 'FAIL ')+msg for ok,msg in checks)+'\n')
print(f'{sum(ok for ok,_ in checks)}/{len(checks)} assertions passed; {len(issues)} panels with candidate overflow; see observations.')
assert all(ok for ok,_ in checks),'One or more assertions failed'
assert not issues,'Visible controls extend outside the viewport; see layout-observations.json'
