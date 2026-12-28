/* CRONCH Labs / crabcakes97. SPDX-License-Identifier: GPL-3.0-or-later */
package projekt.substratum.modernoms;
import java.io.*;
import java.util.*;
import java.util.regex.*;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.*;
import org.xml.sax.InputSource;

/** Strict parser for AAPT2's verified public overlayable declarations, and literal scalar theme resources. */
public final class PublicScalarCompiler {
    private PublicScalarCompiler(){}
    private static final Pattern GROUP=Pattern.compile("^name=\"([A-Za-z0-9_.-]+)\" actor=\"([^\"]*)\"$");
    private static final Pattern POLICY=Pattern.compile("^  policies=\"([^\"]+)\"$");
    private static final Pattern ITEM=Pattern.compile("^    ([a-z_]+/[A-Za-z][A-Za-z0-9_]*)$");
    public static Map<String,String> publicResources(String dump) {
        if(dump==null||dump.length()>1024*1024)throw new IllegalArgumentException("Overlayable inventory size");
        Map<String,String> found=new LinkedHashMap<>();
        String group=null;boolean allow=false;
        for(String line:dump.split("\\R")){
            Matcher a=GROUP.matcher(line),b=POLICY.matcher(line),c=ITEM.matcher(line);
            if(a.matches()){group=a.group(2).isEmpty()?a.group(1):null;allow=false;}
            else if(b.matches()){allow=group!=null&&Arrays.asList(b.group(1).split("[|, ]+")).contains("public");}
            else if(c.matches()&&allow){String old=found.put(c.group(1),group);if(old!=null&&!old.equals(group))throw new IllegalArgumentException("Ambiguous public resource");}
            else if(line.startsWith("name=")){group=null;allow=false;}
        }
        return found;
    }
    public static Map<String,String> parseValues(String xml) throws Exception {
        if(xml==null||xml.length()>65536||xml.contains("<!DOCTYPE")||xml.contains("<!ENTITY"))throw new IllegalArgumentException("Unsupported XML");
        DocumentBuilderFactory f=DocumentBuilderFactory.newInstance();f.setExpandEntityReferences(false);
        try{f.setFeature("http://apache.org/xml/features/disallow-doctype-decl",true);}catch(javax.xml.parsers.ParserConfigurationException ignored){}
        Document d=f.newDocumentBuilder().parse(new InputSource(new StringReader(xml)));
        if(!"resources".equals(d.getDocumentElement().getTagName()))throw new IllegalArgumentException("Expected resources element");
        Map<String,String> out=new LinkedHashMap<>();
        NodeList nodes=d.getDocumentElement().getChildNodes();
        for(int i=0;i<nodes.getLength();i++){
            Node n=nodes.item(i);if(n.getNodeType()!=Node.ELEMENT_NODE)continue;Element e=(Element)n;
            String type=e.getTagName(),name=e.getAttribute("name");
            if(!name.matches("[A-Za-z][A-Za-z0-9_]*")||e.getAttributes().getLength()!=1)throw new IllegalArgumentException("Only ordinary scalar names supported");
            for(Node k=e.getFirstChild();k!=null;k=k.getNextSibling())if(k.getNodeType()==Node.ELEMENT_NODE)throw new IllegalArgumentException("Complex resource unsupported");
            String value=e.getTextContent().trim();
            if(!valid(type,value))throw new IllegalArgumentException("Unsupported literal: "+type+"/"+name);
            if(out.put(type+"/"+name,value)!=null)throw new IllegalArgumentException("Duplicate resource");
        }
        return out;
    }
    private static boolean valid(String type,String v){
        switch(type){
        case "color":return v.matches("#(?:[A-Fa-f0-9]{6}|[A-Fa-f0-9]{8})");
        case "dimen":return v.matches("-?[0-9]{1,5}(?:\\.[0-9]{1,3})?(?:dp|sp|px|pt|in|mm)");
        case "integer":return v.matches("-?[0-9]{1,9}");
        case "bool":return v.equals("true")||v.equals("false");
        case "string":return v.matches("[A-Za-z0-9 .,!?+_()/-]{1,160}");
        default:return false;
        }
    }
    public static final class Rendered {
        public final String group,values,map;
        Rendered(String group,String values,String map){this.group=group;this.values=values;this.map=map;}
    }
    public static Rendered render(Map<String,String> policy, Map<String,String> input){
        if(input==null||input.isEmpty()||input.size()>100)throw new IllegalArgumentException("Expected 1–100 literal resources");
        String group=null;int i=0;StringBuilder v=new StringBuilder("<resources>"),m=new StringBuilder("<overlay>");
        for(Map.Entry<String,String> e:input.entrySet()){
            String[] parts=e.getKey().split("/",-1);
            if(parts.length!=2||!parts[1].matches("[A-Za-z][A-Za-z0-9_]*")||!valid(parts[0],e.getValue()))throw new IllegalArgumentException("Invalid literal");
            String allowed=policy.get(e.getKey());
            if(allowed==null||!allowed.matches("[A-Za-z0-9_.-]+"))throw new IllegalArgumentException("Resource not declared public: "+e.getKey());
            if(group==null)group=allowed;else if(!group.equals(allowed))throw new IllegalArgumentException("Multiple overlayable groups not yet supported");
            String own="cronch_r"+(++i);String type=parts[0];
            v.append('<').append(type).append(" name=\"").append(own).append("\">").append(e.getValue()).append("</").append(type).append('>');
            m.append("<item target=\"").append(e.getKey()).append("\" value=\"@").append(type).append('/').append(own).append("\"/>");
        }
        return new Rendered(group,v.append("</resources>").toString(),m.append("</overlay>").toString());
    }
}
