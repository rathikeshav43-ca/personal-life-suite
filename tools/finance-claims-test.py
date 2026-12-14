"""Exercise claims and quick party creation through the mobile finance interface."""
from pathlib import Path
import argparse, json
from playwright.sync_api import sync_playwright
p=argparse.ArgumentParser();p.add_argument('--executable');p.add_argument('--screenshots',default='ui-test-results/claims');p.add_argument('--storage-shim',action='store_true');a=p.parse_args()
root=Path(a.screenshots);root.mkdir(parents=True,exist_ok=True)
html=Path('app/src/finance/assets/finance_pro.html').read_text();results=[]
shim='''<script>for(const k of ['localStorage','sessionStorage']){const data=new Map();Object.defineProperty(window,k,{value:{getItem:k=>data.get(k)??null,setItem:(k,v)=>data.set(k,String(v)),removeItem:k=>data.delete(k),clear:()=>data.clear(),key:i=>[...data.keys()][i]??null,get length(){return data.size}}})}</script>'''
def check(ok,msg):
 results.append(('PASS ' if ok else 'FAIL ')+msg);print(results[-1],flush=True);assert ok,msg
try:
 with sync_playwright() as w:
  browser=w.chromium.launch(executable_path=a.executable,args=['--no-sandbox'])
  for width in (320,360,412,768):
   page=browser.new_page(viewport={'width':width,'height':800},is_mobile=True,has_touch=True,device_scale_factor=1);page.set_default_timeout(5000);errors=[]
   page.on('pageerror',lambda e:errors.append(str(e)));page.on('dialog',lambda d:d.accept());page.route('**/*',lambda r:r.fulfill(body=html,content_type='text/html') if not a.storage_shim and r.request.url=='http://finance-test.local/' else r.abort())
   if a.storage_shim:page.set_content(html.replace('<head>','<head>'+shim,1))
   else:page.goto('http://finance-test.local/')
   page.wait_for_function('typeof suiteRenderClaims==="function" && document.querySelector("#summaryCards").children.length>0')
   loc=page.locator;page.evaluate("suiteNavigate('people')");loc('#newClaimBtn').click();check(loc('#inp-txtype').input_value()=='Reimbursement',f'{width}: new claim opens preselected recoverable entry')
   loc('#inp-desc').fill('Client visit taxi');loc('#inp-amount').fill('1500');grp=loc('#inp-person-group');grp.get_by_role('button',name='Create person or company').click();grp.get_by_role('textbox',name='New party name').fill('Example Employer');grp.get_by_role('button',name='Confirm new party').click();check(loc('#inp-person').input_value()=='Example Employer',f'{width}: new party immediately selected');check(loc('#inp-amount').input_value()=='1500',f'{width}: draft survives creation')
   grp.get_by_role('button',name='Create person or company').click();grp.get_by_role('textbox',name='New party name').fill('example employer');grp.get_by_role('button',name='Confirm new party').click();check(page.evaluate('people.length')==1,f'{width}: duplicate party reused')
   page.get_by_role('button',name='Save Transaction',exact=True).click();check(page.evaluate("entries.length===1 && entries[0].TransactionType==='Reimbursement' && entries[0].Amount===1500 && !isPersonalExpenseEntry(entries[0])"),f'{width}: claim posted once as receivable, not expense');page.evaluate("suiteNavigate('people')");loc('#claimList').get_by_role('button',name='Mark submitted',exact=True).click();check('Submitted' in loc('#claimList').inner_text(),f'{width}: submission status recorded')
   card=loc('#claimList .claim-card');card.locator('summary').click();card.get_by_label('Amount received').fill('1600');card.get_by_role('button',name='Save receipt').click();check(page.evaluate('entries.length')==1,f'{width}: over-recovery rejected');card.get_by_label('Amount received').fill('600');card.get_by_role('button',name='Save receipt').click();check(page.evaluate("entries.length===2 && entries[0].ClaimId===entries[1].id && entries[0].TransactionType==='Loan_Recovery' && !isIncomeEntry(entries[0]) && cashDirection(entries[0])===1"),f'{width}: linked receipt is non-income cash inflow');check('900.00' in loc('#claimList').inner_text() and 'Part received' in loc('#claimList').inner_text(),f'{width}: remaining amount and status correct')
   if width==360:page.screenshot(path=str(root/'claims-360.png'))
   card.locator('summary').click();card.get_by_role('button',name='Save receipt').click();check('Settled' in loc('#claimList').inner_text(),f'{width}: full settlement');check(page.evaluate('suiteClaimBalance(entries.find(e=>e.TransactionType==="Reimbursement")).outstanding')==0,f'{width}: balance zero')
   claim=page.evaluate('entries.find(e=>e.TransactionType==="Reimbursement").id');page.evaluate('(id)=>deleteEntry(id)',claim);check(page.evaluate('(id)=>entries.some(e=>e.id===id)',claim),f'{width}: linked claim cannot be deleted');receipt=page.evaluate('entries[0].id');page.evaluate('(id)=>deleteEntry(id)',receipt);check(page.evaluate('(id)=>suiteClaimBalance(entries.find(e=>e.id===id)).outstanding',claim)==90000,f'{width}: deleting receipt reopens balance');page.evaluate('restoreEntry(0)');check(page.evaluate('(id)=>suiteClaimBalance(entries.find(e=>e.id===id)).outstanding',claim)==0,f'{width}: restoring receipt reconciles balance')
   check(not errors,f'{width}: no browser exceptions {errors}');page.close()
  browser.close()
finally:
 (root/'claim-results.txt').write_text('\n'.join(results)+'\n');print(f'{sum(x.startswith("PASS") for x in results)}/{len(results)} assertions passed',flush=True)
