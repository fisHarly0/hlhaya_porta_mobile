package com.hlhaya.porta;

import java.io.*;
import java.nio.*;
import java.nio.charset.*;
import java.util.*;
import java.util.zip.*;
import javax.xml.parsers.SAXParserFactory;
import org.xml.sax.*;
import org.xml.sax.helpers.DefaultHandler;

/** 只在用户确认摘录后写入草稿。页码用 UTF-16 偏移内部计算，不能切断代理对。 */
final class DraftMaterial {
    static final int FILE_LIMIT=4194304, TEXT_LIMIT=1048576, PAGE=6000, MAX_DRAFT=8000;
    final List<String> pages;
    final int length;

    private DraftMaterial(String value) throws IOException {
        if(value.length()>TEXT_LIMIT || value.trim().isEmpty()) throw new IOException("EMPTY_OR_LARGE");
        for(int i=0;i<value.length();i++) {
            char c=value.charAt(i);
            if(c<32 && c!='\t' && c!='\r' && c!='\n') throw new IOException("BINARY");
        }
        length=value.length();
        ArrayList<String> parts=new ArrayList<>();
        for(int start=0;start<length;) {
            int end=Math.min(start+PAGE,length);
            if(end<length) {
                int next=value.lastIndexOf('\n',end-1)+1;
                if(next>=start+PAGE/2) end=next;
                else if(Character.isLowSurrogate(value.charAt(end))) end--;
            }
            parts.add(value.substring(start,end));
            start=end;
        }
        pages=Collections.unmodifiableList(parts);
    }
    static DraftMaterial speech(String text) throws IOException {
        if(text==null || text.length()>MAX_DRAFT) throw new IOException("SPEECH_LIMIT");
        return new DraftMaterial(text.trim());
    }
    static DraftMaterial read(InputStream stream) throws Exception {
        byte[] bytes=ChatFiles.bytes(stream,FILE_LIMIT);
        boolean zip=bytes.length>=4 && bytes[0]=='P' && bytes[1]=='K' && bytes[2]==3 && bytes[3]==4;
        String content=zip?docx(bytes):decode(bytes);
        return new DraftMaterial(content.replace("\r\n","\n").replace('\r','\n'));
    }
    private static String decode(byte[] data) throws IOException {
        boolean bom=data.length>=2 && ((data[0]==-1 && data[1]==-2) || (data[0]==-2 && data[1]==-1));
        Charset cs=bom?StandardCharsets.UTF_16:StandardCharsets.UTF_8;
        String text=cs.newDecoder().decode(ByteBuffer.wrap(data)).toString();
        return text.startsWith("\ufeff") ? text.substring(1) : text;
    }

    static String append(String draft,String excerpt) throws IOException {
        if(excerpt==null || excerpt.trim().isEmpty() || excerpt.indexOf('\0')!=-1) throw new IOException("EMPTY");
        String value=draft.isEmpty()?excerpt:draft+"\n\n"+excerpt;
        if(value.length()>MAX_DRAFT) throw new IOException("DRAFT_LIMIT");
        return value;
    }
    private static String docx(byte[] bytes) throws Exception {
        try(ZipInputStream zip=new ZipInputStream(new ByteArrayInputStream(bytes))) {
            int budget=8*1024*1024;
            byte[] block=new byte[8192], document=null;
            for(int entry=0;;entry++) {
                ZipEntry item=zip.getNextEntry();
                if(item==null) break;
                if(entry>=256) throw new IOException("ZIP_LIMIT");
                boolean target="word/document.xml".equals(item.getName());
                if(target && document!=null) throw new IOException("DUPLICATE");
                ByteArrayOutputStream out=target?new ByteArrayOutputStream():null;
                for(int n;(n=zip.read(block))!=-1;) {
                    budget-=n;
                    if(budget<0 || (target && out.size()+n>FILE_LIMIT)) throw new IOException("ZIP_LIMIT");
                    if(target) out.write(block,0,n);
                }
                if(target) document=out.toByteArray();
            }
            if(document==null) throw new IOException("NO_DOCUMENT");
            return xml(decode(document));
        }
    }
    // DOCX 正文只取可见段落文字。拒绝 DTD、外部实体和其他资源引用，不写临时文件。
    private static String xml(String text) throws Exception {
        if(text.contains("<!DOCTYPE") || text.contains("<!ENTITY") || text.indexOf('\0')!=-1)
            throw new IOException("UNSAFE_XML");
        SAXParserFactory parser=SAXParserFactory.newInstance();
        parser.setNamespaceAware(true);
        StringBuilder out=new StringBuilder();
        parser.newSAXParser().parse(new InputSource(new StringReader(text)),new DefaultHandler() {
            int depth,run,hidden;
            private boolean word(String uri) {
                return "http://schemas.openxmlformats.org/wordprocessingml/2006/main".equals(uri) ||
                       "http://purl.oclc.org/ooxml/wordprocessingml/main".equals(uri);
            }
            @Override public InputSource resolveEntity(String pub,String system) throws SAXException {
                throw new SAXException("ENTITY");
            }
            @Override public void startElement(String uri,String name,String full,Attributes a) throws SAXException {
                if(++depth>96) throw new SAXException("DEPTH");
                if(!word(uri)) return;
                if(name.equals("del")) hidden++;
                if(hidden!=0) return;
                if(name.equals("t")) run=depth;
                if(name.equals("tab")) out.append('\t');
                if(name.equals("br") || name.equals("cr")) out.append('\n');
            }
            @Override public void characters(char[] data,int at,int count) throws SAXException {
                if(out.length()+count>TEXT_LIMIT) throw new SAXException("TEXT_LIMIT");
                if(run==depth && hidden==0) out.append(data,at,count);
            }
            @Override public void endElement(String uri,String name,String full) {
                if(word(uri)) {
                    if(name.equals("del")) hidden--;
                    if(name.equals("p") && hidden==0) out.append('\n');
                }
                if(run==depth) run=0;
                depth--;
            }
        });
        return out.toString();
    }
}
