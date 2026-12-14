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
    public static List<List<String>> read(InputStream input) throws Exception {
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
}
