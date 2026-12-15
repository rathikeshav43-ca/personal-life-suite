"""Manual bank review regression; synthetic data only, actual browser clicks."""
from pathlib import Path
from playwright.sync_api import sync_playwright
import argparse
p=argparse.ArgumentParser();p.add_argument('--executable');p.add_argument('--storage-shim',action='store_true');p.add_argument('--screenshots',default='ui-test-results/bank');a=p.parse_args()
out=Path(a.screenshots);out.mkdir(parents=True,exist_ok=True)
html=Path('app/src/finance/assets/finance_pro.html').read_text(); results=[]
def ck(ok,msg):
 results.append(('PASS ' if ok else 'FAIL ')+msg);print(results[-1],flush=True);assert ok,msg
rows=[['3','6','2026-05-25','2026-05-25','Sample UPI debit','150.00','0.00','850.00','Groceries','BOB-'+'1'*64],['4','7','2026-05-25','2026-05-25','Sample salary','0.00','500.00','1350.00','Salary','BOB-'+'2'*64],['5','8','2026-05-26','2026-05-26','Sample own transfer','100.00','0.00','1250.00','','BOB-'+'3'*64]]
shim='''<script>for(const k of ['localStorage','sessionStorage']){const data=new Map();Object.defineProperty(window,k,{value:{getItem:k=>data.get(k)??null,setItem:(k,v)=>data.set(k,String(v)),removeItem:k=>data.delete(k),clear:()=>data.clear(),key:i=>[...data.keys()][i]??null,get length(){return data.size}}})}</script>'''
try:
 with sync_playwright() as w:
  b=w.chromium.launch(executable_path=a.executable,args=['--no-sandbox'])
  for width in [320,360,412,768]:
   page=b.new_page(viewport={'width':width,'height':600},is_mobile=True,has_touch=True);page.set_default_timeout(7000);errors=[];page.on('pageerror',lambda e:errors.append(str(e)));page.on('dialog',lambda d:d.accept());page.route('**/*',lambda r:r.fulfill(body=html,content_type='text/html') if not a.storage_shim and r.request.url=='http://finance-test.local/' else r.abort())
   if a.storage_shim:page.set_content(html.replace('<head>','<head>'+shim,1))
   else:page.goto('http://finance-test.local/')
   page.wait_for_function('typeof suitePreviewBank === "function" && document.querySelector("#summaryCards").children.length>0');l=page.locator;commit=l('#bankCommit');count=lambda:page.evaluate('entries.length')
   page.evaluate('rows=>suitePreviewBank(rows)',rows);ck(count()==0 and commit.is_disabled(),f'{width}: statement preview does not post');l('#bankAccount').select_option('Bank Account');ck(l('#bankType').input_value()=='' and l('#bankType option[value=Income]').count()==0,f'{width}: debit starts unclassified and no income choice')
   l('#bankType').select_option('Expense');l('#bankCat').select_option('Needs');l('#bankSub').select_option('Groceries & household provisions');l('#bankReview').get_by_role('button',name='✓ Confirm classification').click();ck(count()==0 and l('#bankJump').input_value()=='1' and commit.is_disabled(),f'{width}: confirm advances, no ledger post')
   l('#bankPause').click();page.evaluate('suiteResumeBank()');ck('1 classified' in l('#bankBody').inner_text(),f'{width}: saved draft resumes');l('#bankJump').select_option('1');ck(l('#bankType option[value=Expense]').count()==0,f'{width}: credit cannot be expense')
   l('#bankType').select_option('Income');l('#bankReview').get_by_role('button',name='✓ Confirm classification').click();ck('Select income source' in l('#bankError').inner_text(),f'{width}: income source required');l('#bankSource').select_option('Salary');l('#bankReview').get_by_role('button',name='✓ Confirm classification').click();ck(commit.is_disabled(),f'{width}: remaining row blocks posting');l('#bankExclude').select_option('transfer');l('#bankReview').get_by_role('button',name='Exclude this row').click();ck(commit.is_enabled() and count()==0,f'{width}: explicit exclusion completes review')
   ck(page.evaluate('''()=>{const m=document.querySelector('#bankReview .modal').getBoundingClientRect(),f=document.querySelector('#bankCommit').getBoundingClientRect();return m.left>=0&&m.right<=innerWidth+1&&f.bottom<=innerHeight+1&&f.height>=48}'''),f'{width}: post control reachable')
   if width==360:page.screenshot(path=str(out/'bank-review-360.png'))
   commit.click();ck(count()==2 and page.evaluate('entries.reduce((s,e)=>s+cashDirection(e)*e.Amount,0)')==350,f'{width}: only confirmed entries posted, cash direction correct');ck(page.evaluate('entries.every(e=>e.BankImportBatch&&e.BankRowKey&&e.ImportSource==="Bank of Baroda")'),f'{width}: bank metadata retained');page.evaluate('rows=>suitePreviewBank(rows)',rows);l('#bankAccount').select_option('Bank Account');ck('2 already imported' in l('#bankBody').inner_text() and commit.is_disabled(),f'{width}: re-import prevents duplicates');ck(not errors,f'{width}: no JS errors');page.close()
  b.close()
finally:
 (out/'bank-results.txt').write_text('\n'.join(results)+'\n');print(f'{sum(x.startswith("PASS") for x in results)}/{len(results)} checks passed')
