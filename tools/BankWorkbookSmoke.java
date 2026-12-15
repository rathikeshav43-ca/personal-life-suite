import com.dayroutine.app.FinanceWorkbook;
import java.io.*;import java.util.*;import java.util.zip.*;import java.nio.charset.StandardCharsets;
/** Synthetic fixtures only; no private statements in repository. */
public final class BankWorkbookSmoke {
 static int passed=0;
 static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);passed++;System.out.println("PASS "+msg);}
 static String cell(String ref,String value){return "<c r=\""+ref+"\" t=\"inlineStr\"><is><t>"+value+"</t></is></c>";}
 static String row(int n,String... vals){StringBuilder s=new StringBuilder("<row r=\""+n+"\">");for(int i=0;i<vals.length;i++)s.append(cell(""+(char)('B'+i)+n,vals[i]));return s.append("</row>").toString();}
 static byte[] workbook(String body)throws Exception{ByteArrayOutputStream b=new ByteArrayOutputStream();try(ZipOutputStream z=new ZipOutputStream(b)){put(z,"xl/workbook.xml","<workbook xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\"><sheets><sheet name=\"Table 1\" r:id=\"r1\"/></sheets></workbook>");put(z,"xl/_rels/workbook.xml.rels","<Relationships><Relationship Id=\"r1\" Target=\"worksheets/sheet1.xml\"/></Relationships>");put(z,"xl/worksheets/sheet1.xml","<worksheet><sheetData>"+body+"</sheetData></worksheet>");}return b.toByteArray();}
 static void put(ZipOutputStream z,String name,String data)throws Exception{z.putNextEntry(new ZipEntry(name));z.write(data.getBytes(StandardCharsets.UTF_8));z.closeEntry();}
 static List<List<String>> read(String body)throws Exception{return FinanceWorkbook.readBank(new ByteArrayInputStream(workbook(body)));}
 static void reject(String body,String msg)throws Exception{boolean rejected=false;try{read(body);}catch(Exception ex){rejected=true;}check(rejected,msg);}
 public static void main(String[] args)throws Exception{
  String h=row(2,"No","Date","Date","Narration","Debit","Credit","Balance","Ledger"),r=row(3,"6","46167","46167","Sample debit","150.00","0","1,00,000.31","Existing hint"),c=row(4,"7","26-05-2026","26-05-2026","Sample credit","0","50","100050.310000000004","Salary");
  List<List<String>> a=read(h+r+c);check(a.size()==2,"two rows parsed");check(a.get(0).get(2).equals("2026-05-25"),"Excel serial date");check(a.get(0).get(7).equals("100000.31"),"Indian grouping");check(a.get(1).get(7).equals("100050.31"),"Excel floating-point noise normalized");check(a.get(0).get(8).equals("Existing hint"),"ledger hint preserved");check(a.get(0).get(9).equals(read(h+r+c).get(0).get(9)),"stable identity across imports");
  reject(h+r+row(4,"7","46168","46168","Bad balance","0","50","100051.31",""),"running balance mismatch blocked");reject(h+r+row(4,"8","46168","46168","Gap","0","50","100050.31",""),"statement sequence gap blocked");reject(h+row(3,"6","46167","46167","Double-sided","10","5","100000.31",""),"both debit and credit blocked");reject(h+row(3,"6","46167","46167","Fractional paisa","10.005","0","100000.31",""),"non-rounding fractional paisa blocked");reject(row(1,"Incorrect","headers"),"unsupported format rejected");
  String alt=row(1,"Description","Withdrawal Amount","Deposit Amount","Transaction Date","Running Balance");
  List<List<String>> variant=read(alt+row(2,"Sample debit","150","0","25/05/2026","100000.31")+alt.replace("r=\"1\"","r=\"3\"")+row(4,"Sample credit","0","50","26/05/2026","100050.31"));
  check(variant.size()==2,"reordered headers without serial or value date; repeated header ignored");
  check(variant.get(0).get(2).equals("2026-05-25"),"transaction date mapped");
  System.out.println(passed+" bank workbook assertions passed");
 }
}
