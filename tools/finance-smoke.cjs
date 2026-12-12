// Test accounting helpers directly from the shipped finance HTML, without browser or data.
const fs = require('node:fs');
const vm = require('node:vm');
const assert = require('node:assert/strict');
const file = fs.readFileSync('app/src/finance/assets/finance_pro.html','utf8');
function between(a,b) {
  const start=file.indexOf(a), end=file.indexOf(b,start+1);
  assert(start>=0&&end>start,`Missing source markers: ${a}`);
  return file.slice(start,end);
}
const source = [between('const PERSONAL_EXPENSE_TYPES =','// Seed data'),between('function safeTallyName(', '\n'),between('function accountLedgerForEntry(', 'function groupForLedger('),between('function voucherTypeForEntry(', 'function buildVoucherXMLForEntries(')].join('\n');
const ctx = vm.createContext({});
vm.runInContext(source,ctx);
const run=(f,e)=>vm.runInContext(`${f}(${JSON.stringify(e)})`,ctx);
const t=(type,extra={})=>({TransactionType:type,Account:'Bank',Person:'A',...extra});
const cases=[['Income',1,false,true],['Expense',-1,true,false],['Transfer',0,false,false],['Journal',0,false,false],['Loan_Given',-1,false,false],['Loan_Recovery',1,false,false],['Loan_Received',1,false,false],['Loan_Repayment',-1,false,false],['Investment',-1,false,false],['Liability_Payment',-1,false,false],['Reimbursement',-1,false,false]];
for(const [type,d,expense,income] of cases){assert.equal(run('cashDirection',t(type)),d,type);assert.equal(run('isPersonalExpenseEntry',t(type)),expense,type);assert.equal(run('isIncomeEntry',t(type)),income,type);}
for(const [type,dr,cr] of [['Loan_Given','A - Receivable','Bank'],['Loan_Recovery','Bank','A - Receivable'],['Loan_Received','Bank','A - Loan'],['Loan_Repayment','A - Loan','Bank']]){const r=run('entryAccountingPair',t(type));assert.equal(r.debit,dr);assert.equal(r.credit,cr);}
const transfer=run('entryAccountingPair',t('Transfer',{DebitLedger:'Cash',CreditLedger:'Bank'}));assert.equal(transfer.debit,'Cash');assert.equal(transfer.credit,'Bank');assert.equal(transfer.voucher,'Contra');
console.log('44 finance helper assertions passed. No full ledger/UI validation claimed.');
