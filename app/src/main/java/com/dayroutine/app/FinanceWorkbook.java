package com.dayroutine.app;

import java.io.*;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.*;
import java.util.zip.*;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.*;
import org.xml.sax.InputSource;

/** Bounded, offline reader for the value-only PLS transaction workbook. No formulas or external links are evaluated. */
public final class FinanceWorkbook {
    private static final String[] HEADERS = {"Date","Type","Description","Amount","Account","Category","Subcategory","Person","Reference","Income Source"};
    private static final String REL_NS="http://schemas.openxmlformats.org/officeDocument/2006/relationships";
    private static final int LIMIT=16*1024*1024;
    private FinanceWorkbook() {}
    private static void require(boolean ok,String msg) throws IOException { if(!ok) throw new IOException(msg); }
    private static Document xml(byte[] data) throws Exception {
        require(data!=null,"Workbook part missing");
        String text=new String(data,StandardCharsets.UTF_8);
        require(!text.contains("\u0000")&&!text.toUpperCase(Locale.ROOT).contains("<!DOCTYPE")&&!text.toUpperCase(Locale.ROOT).contains("<!ENTITY"),"Unsupported XML declaration");
        DocumentBuilderFactory f=DocumentBuilderFactory.newInstance(); f.setNamespaceAware(true); f.setExpandEntityReferences(false);
        return f.newDocumentBuilder().parse(new InputSource(new StringReader(text.startsWith("\uFEFF")?text.substring(1):text)));
    }
    private static NodeList nodes(Element e,String local) {return e.getElementsByTagNameNS("*",local);}
    private static String first(Element e,String local) { NodeList n=nodes(e,local);return n.getLength()==0?"":n.item(0).getTextContent(); }
    private static String richText(Element e){ StringBuilder s=new StringBuilder();NodeList n=nodes(e,"t");for(int i=0;i<n.getLength();i++)s.append(n.item(i).getTextContent());return s.toString(); }
    private static Map<String,byte[]> unpack(InputStream input) throws Exception {
        Map<String,byte[]> parts=new HashMap<>(); int total=0,count=0;
        try(ZipInputStream z=new ZipInputStream(new BufferedInputStream(input))) {
            for(ZipEntry e;(e=z.getNextEntry())!=null;) {
                require(++count<=300,"Too many workbook files"); if(e.isDirectory()) continue;
                String name=e.getName(); require(!name.contains("..")&&!parts.containsKey(name),"Invalid workbook ZIP path");
                require(!name.toLowerCase(Locale.ROOT).contains("vbaproject"),"Macro-enabled workbooks are not supported");
                ByteArrayOutputStream b=new ByteArrayOutputStream(); byte[] buf=new byte[8192];
                for(int n;(n=z.read(buf))!=-1;){total+=n;require(total<=LIMIT,"Workbook exceeds 16 MB unpacked limit");b.write(buf,0,n);} parts.put(name,b.toByteArray());
            }
        }
        return parts;
    }
    public static List<List<String>> read(InputStream input) throws Exception {
        Map<String,byte[]> parts=unpack(input);
        Element wb=xml(parts.get("xl/workbook.xml")).getDocumentElement(); boolean date1904=false;
        NodeList props=nodes(wb,"workbookPr");if(props.getLength()>0){String d=((Element)props.item(0)).getAttribute("date1904");date1904=d.equals("1")||d.equalsIgnoreCase("true");}
        String rid="";NodeList sheets=nodes(wb,"sheet");for(int i=0;i<sheets.getLength();i++){Element s=(Element)sheets.item(i);if(s.getAttribute("name").equals("Transactions"))rid=s.getAttributeNS(REL_NS,"id");}
        require(!rid.isEmpty(),"Transactions sheet not found. Use the supplied template.");
        Element rels=xml(parts.get("xl/_rels/workbook.xml.rels")).getDocumentElement();String path="";NodeList rr=nodes(rels,"Relationship");
        for(int i=0;i<rr.getLength();i++){Element r=(Element)rr.item(i);if(r.getAttribute("Id").equals(rid)){require(!r.getAttribute("TargetMode").equalsIgnoreCase("External"),"External sheet not allowed");String p=r.getAttribute("Target");path=p.startsWith("/")?p.substring(1):"xl/"+p;}}
        require(path.startsWith("xl/worksheets/")&&!path.contains(".."),"Unsupported sheet path");
        List<String> strings=new ArrayList<>();if(parts.containsKey("xl/sharedStrings.xml")){NodeList ss=nodes(xml(parts.get("xl/sharedStrings.xml")).getDocumentElement(),"si");for(int i=0;i<ss.getLength();i++)strings.add(richText((Element)ss.item(i)));}
        NodeList rows=nodes(xml(parts.get(path)).getDocumentElement(),"row");List<List<String>> out=new ArrayList<>();boolean header=false;
        for(int i=0;i<rows.getLength();i++){
            Element row=(Element)rows.item(i);int num=Integer.parseInt(row.getAttribute("r"));String[] cells=new String[HEADERS.length];Arrays.fill(cells,"");boolean nonblank=false;NodeList cc=nodes(row,"c");Set<Integer> seen=new HashSet<>();
            for(int j=0;j<cc.getLength();j++){
                Element c=(Element)cc.item(j);String ref=c.getAttribute("r"),type=c.getAttribute("t");String value=first(c,"v");
                require(ref.matches("[A-Z]+[0-9]+"),"Invalid cell reference at row "+num);int col=0;for(char ch:ref.replaceAll("[0-9]","").toCharArray()) {col=col*26+ch-'A'+1;require(col<=16384,"Invalid column");}
                require(nodes(c,"f").getLength()==0,"Formula found at "+ref+". Paste values instead.");require(!type.equals("e"),"Excel error at "+ref);
                if(type.equals("s")){int k=Integer.parseInt(value);require(k>=0&&k<strings.size(),"Invalid shared string");value=strings.get(k);}else if(type.equals("inlineStr"))value=richText(c);
                if(value.trim().isEmpty())continue;
                require(col<=HEADERS.length,"Unexpected data beyond template columns at "+ref);require(seen.add(col),"Duplicate cell at "+ref);require(value.length()<=512,"Cell too long at "+ref);
                if(num>1&&col==1&&(type.isEmpty()||type.equals("n"))){BigDecimal serial=new BigDecimal(value);int days=serial.intValueExact();require(days>=0&&days<=100000&& (date1904||days!=60),"Invalid date at "+ref);value=(date1904?LocalDate.of(1904,1,1):days<60?LocalDate.of(1899,12,31):LocalDate.of(1899,12,30)).plusDays(days).toString();}
                cells[col-1]=value.trim();nonblank=true;
            }
            if(num==1){require(!header&&Arrays.equals(cells,HEADERS),"Template headers do not match. Download a new template.");header=true;continue;}
            if(!nonblank)continue;require(header&&num>=2&&num<=1001&&out.size()<1000,"Maximum 1,000 transaction rows (rows 2–1001)");
            ArrayList<String> record=new ArrayList<>();record.add(Integer.toString(num));record.addAll(Arrays.asList(cells));out.add(record);
        }
        require(header,"Missing header row");return out;
    }
    /** Bank of Baroda format supplied by user: No, Date, Date, Narration, Debit, Credit, Balance, optional Ledger.
     * Preserves bank direction and statement order; no accounting classifications are assigned. */
    public static List<List<String>> readBank(InputStream input) throws Exception {
        Map<String,byte[]> parts=unpack(input);
        Element wb=xml(parts.get("xl/workbook.xml")).getDocumentElement();
        NodeList props=nodes(wb,"workbookPr");boolean date1904=props.getLength()>0 && Arrays.asList("1","true").contains(((Element)props.item(0)).getAttribute("date1904"));
        Element rels=xml(parts.get("xl/_rels/workbook.xml.rels")).getDocumentElement();
        List<String> strings=new ArrayList<>();if(parts.containsKey("xl/sharedStrings.xml")){NodeList ss=nodes(xml(parts.get("xl/sharedStrings.xml")).getDocumentElement(),"si");for(int i=0;i<ss.getLength();i++)strings.add(richText((Element)ss.item(i)));}
        NodeList sheets=nodes(wb,"sheet"), rr=nodes(rels,"Relationship");
        List<List<String>> found=null;
        for(int si=0;si<sheets.getLength();si++){
            Element sheet=(Element)sheets.item(si);String rid=sheet.getAttributeNS(REL_NS,"id"),path="";
            for(int i=0;i<rr.getLength();i++){Element rel=(Element)rr.item(i);if(rel.getAttribute("Id").equals(rid)&&!rel.getAttribute("TargetMode").equalsIgnoreCase("External")){String target=rel.getAttribute("Target");path=target.startsWith("/")?target.substring(1):"xl/"+target;}}
            if(!path.startsWith("xl/worksheets/")||path.contains("..")||!parts.containsKey(path))continue;
            NodeList rows=nodes(xml(parts.get(path)).getDocumentElement(),"row");require(rows.getLength()<=10000,"Statement worksheet too large");
            int[] cols=null;List<List<String>> out=new ArrayList<>();BigDecimal previous=null;int priorNo=-1;
            for(int i=0;i<rows.getLength();i++){
                Element row=(Element)rows.item(i);int num=Integer.parseInt(row.getAttribute("r"));
                String[] cells=new String[40];Arrays.fill(cells,"");Set<Integer> formulas=new HashSet<>();NodeList cc=nodes(row,"c");
                for(int j=0;j<cc.getLength();j++){
                    Element c=(Element)cc.item(j);String ref=c.getAttribute("r"),type=c.getAttribute("t"),value=first(c,"v");require(ref.matches("[A-Z]+[0-9]+"),"Invalid cell reference");int col=0;for(char ch:ref.replaceAll("[0-9]","").toCharArray()){col=col*26+ch-'A'+1;require(col<=16384,"Invalid column");}if(col>cells.length)continue;
                    if(nodes(c,"f").getLength()>0||type.equals("e"))formulas.add(col-1);
                    if(type.equals("s")){int k=Integer.parseInt(value);require(k>=0&&k<strings.size(),"Invalid shared string");value=strings.get(k);}else if(type.equals("inlineStr"))value=richText(c);
                    cells[col-1]=value.trim();
                }
                if(cols==null){cols=bankHeaders(cells);continue;}
                boolean blank=true;for(int col:cols)if(col>=0&&!cells[col].isEmpty())blank=false;if(blank)continue;
                // Repeated headers from page exports are not transaction rows.
                if(bankHeaders(cells)!=null)continue;
                for(int col:cols)if(col>=0)require(!formulas.contains(col),"Formula or Excel error at statement row "+num+"; paste values first");
                require(out.size()<1000,"Maximum 1,000 bank rows per import");
                int no=cols[0]<0?num:Integer.parseInt(cells[cols[0]]);require(no>0&&(cols[0]<0||priorNo<0||no==priorNo+1),"Missing or out-of-order transaction number at row "+num);priorNo=no;
                String date=bankDate(cells[cols[1]],date1904),secondDate=cols[2]<0||cells[cols[2]].isEmpty()?date:bankDate(cells[cols[2]],date1904);
                String narration=cells[cols[3]].replaceAll("[\\s\\p{Z}]+"," ").trim();require(!narration.isEmpty()&&narration.length()<=250&&!narration.matches(".*[<>].*"),"Unsupported narration at row "+num);
                BigDecimal debit=bankMoney(cells[cols[4]],true),credit=bankMoney(cells[cols[5]],true),balance=bankMoney(cells[cols[6]],false);
                require(debit.signum()>=0&&credit.signum()>=0&&((debit.signum()>0) != (credit.signum()>0)),"Exactly one debit or credit required at row "+num);
                require(previous==null||previous.subtract(debit).add(credit).compareTo(balance)==0,"Running balance mismatch at Excel row "+num);previous=balance;
                String label=cols[7]>=0?cells[cols[7]].replaceAll("[\\s\\p{Z}]+"," ").trim():"";require(label.length()<=250,"Ledger hint too long at row "+num);
                String key=bankKey(date,narration,debit.toPlainString(),credit.toPlainString(),balance.toPlainString());
                out.add(Arrays.asList(Integer.toString(num),Integer.toString(no),date,secondDate,narration,debit.toPlainString(),credit.toPlainString(),balance.toPlainString(),label,key));
            }
            if(cols!=null){require(found==null,"Multiple matching bank worksheets; provide one statement only");found=out;}
        }
        require(found!=null&&!found.isEmpty(),"No supported bank transaction table found. Use BOB statement (not Import Excel), with date, narration, debit, credit and balance columns.");return found;
    }
    // Match names rather than an exact column position. No classification is inferred.
    private static int[] bankHeaders(String[] cells) {
        int[] c=new int[8];Arrays.fill(c,-1);
        for(int i=0;i<cells.length;i++){
            String h=cells[i].toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
            if(Arrays.asList("no","sno","srno","serialno","slno","transactionno").contains(h)){if(c[0]>=0)return null;c[0]=i;}
            else if(Arrays.asList("date","transactiondate","txndate","postingdate","trandate","bookdate").contains(h)){if(c[1]<0)c[1]=i;else if(c[2]<0)c[2]=i;else return null;}
            else if(Arrays.asList("valuedate","effectivedate").contains(h)){if(c[2]>=0)return null;c[2]=i;}
            else if(Arrays.asList("narration","description","particulars","transactiondetails","transactiondescription","remarks").contains(h)){if(c[3]>=0)return null;c[3]=i;}
            else if(Arrays.asList("debit","debitamount","withdrawal","withdrawals","withdrawalamount","debitinr","withdrawalamt").contains(h)){if(c[4]>=0)return null;c[4]=i;}
            else if(Arrays.asList("credit","creditamount","deposit","deposits","depositamount","creditinr","depositamt").contains(h)){if(c[5]>=0)return null;c[5]=i;}
            else if(Arrays.asList("balance","runningbalance","closingbalance","balanceinr","balanceamount").contains(h)){if(c[6]>=0)return null;c[6]=i;}
            else if(Arrays.asList("ledger","ledgername").contains(h)){if(c[7]>=0)return null;c[7]=i;}
        }
        return c[1]>=0&&c[3]>=0&&c[4]>=0&&c[5]>=0&&c[6]>=0?c:null;
    }
    private static String bankKey(String...fields) throws Exception {
        java.security.MessageDigest md=java.security.MessageDigest.getInstance("SHA-256");for(String f:fields){md.update(f.getBytes(StandardCharsets.UTF_8));md.update((byte)0);}StringBuilder hex=new StringBuilder();for(byte b:md.digest())hex.append(String.format(Locale.ROOT,"%02x",b&255));return "BOB-"+hex;
    }
    private static BigDecimal bankMoney(String s,boolean blankZero) throws Exception {
        s=s.trim();if(s.isEmpty()&&blankZero)s="0";require(s.matches("-?(?:[0-9]+|[0-9]{1,3}(?:,[0-9]{3})+|[0-9]{1,2}(?:,[0-9]{2})*,[0-9]{3})(?:\\.[0-9]{1,16})?"),"Invalid bank amount");BigDecimal raw=new BigDecimal(s.replace(",","")),n=raw.setScale(2,java.math.RoundingMode.HALF_UP);require(raw.subtract(n).abs().compareTo(new BigDecimal("0.0000001"))<=0,"More than two monetary decimals");require(n.abs().compareTo(new BigDecimal("100000000000"))<=0,"Bank amount exceeds limit");return n;
    }
    private static String bankDate(String s,boolean date1904) throws Exception {
        LocalDate d;if(s.matches("[0-9]+(?:\\.0+)?")){int n=new BigDecimal(s).intValueExact();require(n>=0&&n<=100000&&(date1904||n!=60),"Invalid Excel date");d=(date1904?LocalDate.of(1904,1,1):n<60?LocalDate.of(1899,12,31):LocalDate.of(1899,12,30)).plusDays(n);}
        else if(s.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}"))d=LocalDate.parse(s);
        else {String[] p=s.split("[-/]");require(p.length==3&&p[2].length()==4,"Invalid statement date");d=LocalDate.of(Integer.parseInt(p[2]),Integer.parseInt(p[1]),Integer.parseInt(p[0]));}
        require(d.getYear()>=1900&&d.getYear()<=2199,"Statement date out of range");return d.toString();
    }
}
