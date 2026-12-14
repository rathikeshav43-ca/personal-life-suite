"""Browser interaction checks for staged workbook rows; the native reader is tested separately."""
from pathlib import Path
from playwright.sync_api import sync_playwright
import argparse
p=argparse.ArgumentParser();p.add_argument('--executable');p.add_argument('--storage-shim',action='store_true');p.add_argument('--screenshots',default='ui-test-results/excel');a=p.parse_args()
out=Path(a.screenshots);out.mkdir(parents=True,exist_ok=True)
html=Path('app/src/finance/assets/finance_pro.html').read_text(); results=[]
def ck(ok,msg):
 results.append(('PASS ' if ok else 'FAIL ')+msg); print(results[-1],flush=True); assert ok,msg
rows=[['2','2026-12-01','Expense','Groceries','1500','Cash','Needs','Groceries & household provisions','','R-1',''],['3','2026-12-02','Income','Salary','10000','Bank Account','','','','R-2','Salary'],['4','2026-12-03','Investment','SIP','2000','Bank Account','Savings_Investment','Mutual funds / SIP','','R-3','']]
try:
 with sync_playwright() as w:
  b=w.chromium.launch(executable_path=a.executable,args=['--no-sandbox'])
  for width in [320,360,412,768]:
   page=b.new_page(viewport={'width':width,'height':720},is_mobile=True,has_touch=True); errors=[];page.on('pageerror',lambda e:errors.append(str(e)))
   page.route('**/*',lambda r:r.fulfill(body=html,content_type='text/html') if r.request.url=='http://finance-test.local/' and not a.storage_shim else r.abort())
   if a.storage_shim:
    shim='''<script>for(const k of ['localStorage','sessionStorage']){const data=new Map();Object.defineProperty(window,k,{value:{getItem:k=>data.get(k)??null,setItem:(k,v)=>data.set(k,String(v)),removeItem:k=>data.delete(k),clear:()=>data.clear(),key:i=>[...data.keys()][i]??null,get length(){return data.size}}})}</script>'''
    page.set_content(html.replace('<head>','<head>'+shim,1))
   else:page.goto('http://finance-test.local/')
   page.wait_for_function('typeof suitePreviewExcel === "function" && document.querySelector("#summaryCards").children.length>0')
   page.evaluate("suiteNavigate('data')")
   preview=lambda rows:page.evaluate('rows=>suitePreviewExcel(rows)',rows)
   commit=page.locator('#excelCommit'); summary=page.locator('#excelImportSummary'); count=lambda:page.evaluate('entries.length')
   invalid=rows[0].copy();invalid[0]='5';invalid[2]='Expense';invalid[4]='-25';preview(rows+[invalid]);ck(commit.is_disabled() and count()==0 and '1 invalid' in summary.inner_text(),f'{width}: invalid batch blocks saving')
   page.get_by_role('button',name='Cancel',exact=True).click();ck(not page.locator('#excelImportModal').is_visible() and count()==0,f'{width}: cancel leaves ledger unchanged')
   preview(rows);ck(count()==0 and commit.is_enabled() and 'Income ₹10000.00' in summary.inner_text() and 'Expenses ₹1500.00' in summary.inner_text(),f'{width}: preview totals without writing')
   ck(page.evaluate('''()=>{const m=document.querySelector('#excelImportModal .modal').getBoundingClientRect(),f=document.querySelector('#excelCommit').getBoundingClientRect();return m.left>=0&&m.right<=innerWidth+1&&f.bottom<=innerHeight+1&&f.height>=48}'''),f'{width}: confirmation reachable')
   if width==360:page.screenshot(path=str(out/'excel-preview-360.png'))
   commit.click();ck(count()==3 and page.evaluate('entries.filter(isPersonalExpenseEntry).reduce((s,e)=>s+e.Amount,0)')==1500,f'{width}: records saved with correct classification')
   preview(rows);ck(commit.is_disabled() and '3 duplicate(s)' in summary.inner_text() and count()==3,f'{width}: reimport skips duplicates')
   page.get_by_role('button',name='Close import').click();conflict=rows[0].copy();conflict[4]='2000';preview([conflict]);ck(commit.is_disabled() and '1 invalid' in summary.inner_text(),f'{width}: conflicting reference blocked')
   page.get_by_role('button',name='Close import').click();badcat=rows[0].copy();badcat[7]='Unlisted expense';badcat[9]='R-4';preview([badcat]);ck(commit.is_disabled() and 'Unknown subcategory' in page.locator('#excelImportRows').inner_text(),f'{width}: unknown category blocked')
   page.get_by_role('button',name='Close import').click();ck(not errors,f'{width}: no uncaught JavaScript errors');page.close()
  b.close()
finally:
 (out/'excel-results.txt').write_text('\n'.join(results)+'\n')
 print(f'{sum(x.startswith("PASS") for x in results)}/{len(results)} checks passed')
