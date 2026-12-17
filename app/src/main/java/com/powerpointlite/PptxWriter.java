package com.powerpointlite;

import java.io.OutputStream;
import java.io.File;
import java.io.ByteArrayOutputStream;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Writes a clean, editable text-based PowerPoint package.
 * Complex objects, images, transitions and theme fidelity are not round-tripped.
 */
public final class PptxWriter {
    private PptxWriter() {}

    public static void write(OutputStream output, List<Slide> slides) throws Exception {
        if (slides == null || slides.isEmpty()) throw new IllegalArgumentException("There are no slides to export.");
        try (ZipOutputStream zip = new ZipOutputStream(output, StandardCharsets.UTF_8)) {
            entry(zip, "[Content_Types].xml", contentTypes(slides.size()));
            entry(zip, "_rels/.rels", "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\"><Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"ppt/presentation.xml\"/></Relationships>");
            entry(zip, "ppt/presentation.xml", presentation(slides.size()));
            entry(zip, "ppt/_rels/presentation.xml.rels", presentationRels(slides.size()));
            entry(zip, "ppt/slideMasters/slideMaster1.xml", master());
            entry(zip, "ppt/slideMasters/_rels/slideMaster1.xml.rels", "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\"><Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideLayout\" Target=\"../slideLayouts/slideLayout1.xml\"/><Relationship Id=\"rId2\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/theme\" Target=\"../theme/theme1.xml\"/></Relationships>");
            entry(zip, "ppt/slideLayouts/slideLayout1.xml", layout());
            entry(zip, "ppt/slideLayouts/_rels/slideLayout1.xml.rels", "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\"><Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideMaster\" Target=\"../slideMasters/slideMaster1.xml\"/></Relationships>");
            entry(zip, "ppt/theme/theme1.xml", theme());
            for (int i = 0; i < slides.size(); i++) {
                byte[] image=imageJpeg(slides.get(i).imagePath);
                if(image!=null) binaryEntry(zip,"ppt/media/image"+(i+1)+".jpg",image);
                entry(zip, "ppt/slides/slide" + (i + 1) + ".xml", slideXml(slides.get(i),image!=null));
                entry(zip, "ppt/slides/_rels/slide" + (i + 1) + ".xml.rels", slideRels(image!=null,i+1));
            }
            zip.finish();
        }
    }

    private static void entry(ZipOutputStream zip, String name, String xml) throws Exception {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(xml.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }
    private static void binaryEntry(ZipOutputStream zip,String name,byte[] bytes) throws Exception {
        zip.putNextEntry(new ZipEntry(name)); zip.write(bytes); zip.closeEntry();
    }
    private static byte[] imageJpeg(String path) {
        if(path==null || path.isEmpty()) return null;
        Bitmap bitmap=null;
        try {
            BitmapFactory.Options bounds=new BitmapFactory.Options(); bounds.inJustDecodeBounds=true;
            BitmapFactory.decodeFile(path,bounds);
            if(bounds.outWidth<=0 || bounds.outHeight<=0) return null;
            int sample=1;
            while(bounds.outWidth/sample>1600 || bounds.outHeight/sample>1200) sample*=2;
            BitmapFactory.Options options=new BitmapFactory.Options(); options.inSampleSize=sample;
            bitmap=BitmapFactory.decodeFile(path,options);
            if(bitmap==null) return null;
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();
            bitmap.compress(Bitmap.CompressFormat.JPEG,88,bytes);
            return bytes.toByteArray();
        } catch(Exception e) { return null; }
        finally { if(bitmap!=null && !bitmap.isRecycled()) bitmap.recycle(); }
    }
    private static String slideRels(boolean hasImage,int index) {
        String rel="<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\"><Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideLayout\" Target=\"../slideLayouts/slideLayout1.xml\"/>";
        if(hasImage) rel+="<Relationship Id=\"rId2\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/image\" Target=\"../media/image"+index+".jpg\"/>";
        return rel+"</Relationships>";
    }
    private static String contentTypes(int count) {
        StringBuilder s = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\"><Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/><Default Extension=\"xml\" ContentType=\"application/xml\"/><Override PartName=\"/ppt/presentation.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.presentationml.presentation.main+xml\"/><Override PartName=\"/ppt/slideMasters/slideMaster1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.presentationml.slideMaster+xml\"/><Override PartName=\"/ppt/slideLayouts/slideLayout1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.presentationml.slideLayout+xml\"/><Override PartName=\"/ppt/theme/theme1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.theme+xml\"/>");
        for (int i=1;i<=count;i++) s.append("<Override PartName=\"/ppt/slides/slide").append(i).append(".xml\" ContentType=\"application/vnd.openxmlformats-officedocument.presentationml.slide+xml\"/>");
        int insertAt=s.indexOf("<Override");
        if(insertAt<0) insertAt=s.length();
        s.insert(insertAt,"<Default Extension=\"jpg\" ContentType=\"image/jpeg\"/>");
        return s.append("</Types>").toString();
    }
    private static String presentation(int count) {
        StringBuilder ids=new StringBuilder();
        for(int i=1;i<=count;i++) ids.append("<p:sldId id=\"").append(255+i).append("\" r:id=\"rId").append(i).append("\"/>");
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><p:presentation xmlns:a=\"http://schemas.openxmlformats.org/drawingml/2006/main\" xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\" xmlns:p=\"http://schemas.openxmlformats.org/presentationml/2006/main\"><p:sldMasterIdLst><p:sldMasterId id=\"2147483648\" r:id=\"rId"+(count+1)+"\"/></p:sldMasterIdLst><p:sldIdLst>"+ids+"</p:sldIdLst><p:sldSz cx=\"12192000\" cy=\"6858000\" type=\"wide\"/><p:notesSz cx=\"6858000\" cy=\"9144000\"/><p:defaultTextStyle><a:defPPr><a:defRPr lang=\"en-US\"/></a:defPPr></p:defaultTextStyle></p:presentation>";
    }
    private static String presentationRels(int count) {
        StringBuilder s=new StringBuilder("<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">");
        for(int i=1;i<=count;i++) s.append("<Relationship Id=\"rId").append(i).append("\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/slide\" Target=\"slides/slide").append(i).append(".xml\"/>");
        return s.append("<Relationship Id=\"rId").append(count+1).append("\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideMaster\" Target=\"slideMasters/slideMaster1.xml\"/></Relationships>").toString();
    }
    private static String tree() {
        return "<p:spTree><p:nvGrpSpPr><p:cNvPr id=\"1\" name=\"\"/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr><p:grpSpPr><a:xfrm><a:off x=\"0\" y=\"0\"/><a:ext cx=\"0\" cy=\"0\"/><a:chOff x=\"0\" y=\"0\"/><a:chExt cx=\"0\" cy=\"0\"/></a:xfrm></p:grpSpPr>";
    }
    private static String master() {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><p:sldMaster xmlns:a=\"http://schemas.openxmlformats.org/drawingml/2006/main\" xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\" xmlns:p=\"http://schemas.openxmlformats.org/presentationml/2006/main\"><p:cSld>"+tree()+"</p:spTree></p:cSld><p:clrMap bg1=\"lt1\" tx1=\"dk1\" bg2=\"lt2\" tx2=\"dk2\" accent1=\"accent1\" accent2=\"accent2\" accent3=\"accent3\" accent4=\"accent4\" accent5=\"accent5\" accent6=\"accent6\" hlink=\"hlink\" folHlink=\"folHlink\"/><p:sldLayoutIdLst><p:sldLayoutId id=\"1\" r:id=\"rId1\"/></p:sldLayoutIdLst><p:txStyles><p:titleStyle/><p:bodyStyle/><p:otherStyle/></p:txStyles></p:sldMaster>";
    }
    private static String layout() {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><p:sldLayout xmlns:a=\"http://schemas.openxmlformats.org/drawingml/2006/main\" xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\" xmlns:p=\"http://schemas.openxmlformats.org/presentationml/2006/main\" type=\"blank\" preserve=\"1\"><p:cSld name=\"Blank\">"+tree()+"</p:spTree></p:cSld><p:clrMapOvr><a:masterClrMapping/></p:clrMapOvr></p:sldLayout>";
    }
    private static String theme() {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><a:theme xmlns:a=\"http://schemas.openxmlformats.org/drawingml/2006/main\" name=\"PowerPoint Lite\"><a:themeElements><a:clrScheme name=\"PowerPoint Lite\"><a:dk1><a:srgbClr val=\"172033\"/></a:dk1><a:lt1><a:srgbClr val=\"FFFFFF\"/></a:lt1><a:dk2><a:srgbClr val=\"44546A\"/></a:dk2><a:lt2><a:srgbClr val=\"E7E6E6\"/></a:lt2><a:accent1><a:srgbClr val=\"3157D5\"/></a:accent1><a:accent2><a:srgbClr val=\"ED7D31\"/></a:accent2><a:accent3><a:srgbClr val=\"70AD47\"/></a:accent3><a:accent4><a:srgbClr val=\"5B9BD5\"/></a:accent4><a:accent5><a:srgbClr val=\"A5A5A5\"/></a:accent5><a:accent6><a:srgbClr val=\"FFC000\"/></a:accent6><a:hlink><a:srgbClr val=\"0563C1\"/></a:hlink><a:folHlink><a:srgbClr val=\"954F72\"/></a:folHlink></a:clrScheme><a:fontScheme name=\"PowerPoint Lite\"><a:majorFont><a:latin typeface=\"Aptos Display\"/></a:majorFont><a:minorFont><a:latin typeface=\"Aptos\"/></a:minorFont></a:fontScheme><a:fmtScheme name=\"PowerPoint Lite\"><a:fillStyleLst><a:solidFill><a:schemeClr val=\"phClr\"/></a:solidFill></a:fillStyleLst><a:lnStyleLst><a:ln w=\"6350\"><a:solidFill><a:schemeClr val=\"phClr\"/></a:solidFill></a:ln></a:lnStyleLst><a:effectStyleLst><a:effectStyle><a:effectLst/></a:effectStyle></a:effectStyleLst><a:bgFillStyleLst><a:solidFill><a:schemeClr val=\"phClr\"/></a:solidFill></a:bgFillStyleLst></a:fmtScheme></a:themeElements></a:theme>";
    }
    private static String slideXml(Slide slide,boolean hasImage) {
        StringBuilder shapes=new StringBuilder(tree());
        String title=slide.title==null||slide.title.trim().isEmpty()?"Untitled slide":slide.title;
        int titleX=slide.titleAlignment==1?3000000:slide.titleAlignment==2?6096000:914400;
        int titleY=slide.layoutMode==2?2600000:685800;
        shapes.append(shape(2,"Title",titleX,titleY,slide.layoutMode==2?6096000:10363200,1200000,title,3600*slide.titleScale/100,slide.titleBold,slide.titleColor,slide.titleAlignment));
        StringBuilder body=new StringBuilder();
        if(slide.layoutMode!=1 && slide.paragraphs!=null) for(String line:slide.paragraphs) body.append("<a:p><a:pPr algn=\""+(slide.bodyAlignment==1?"ctr":slide.bodyAlignment==2?"r":"l")+"\""+(slide.bodyAlignment==0?" marL=\"342900\" indent=\"-228600\"":"")+">"+(slide.bodyAlignment==0?"<a:buChar char=\"•\"/>":"")+"</a:pPr><a:r><a:rPr lang=\"en-US\" sz=\""+(2200*slide.bodyScale/100)+"\" b=\""+(slide.bodyBold?1:0)+"\" i=\""+(slide.bodyItalic?1:0)+"\"><a:solidFill><a:srgbClr val=\""+String.format(java.util.Locale.US,"%06X",slide.bodyColor & 0xFFFFFF)+"\"/></a:solidFill></a:rPr><a:t xml:space=\"preserve\">").append(escape(line)).append("</a:t></a:r><a:endParaRPr lang=\"en-US\"/></a:p>");
        if(body.length()==0) body.append("<a:p><a:endParaRPr lang=\"en-US\"/></a:p>");
        shapes.append("<p:sp><p:nvSpPr><p:cNvPr id=\"3\" name=\"Content\"/><p:cNvSpPr/><p:nvPr/></p:nvSpPr><p:spPr><a:xfrm><a:off x=\"914400\" y=\"2057400\"/><a:ext cx=\"").append(hasImage?"5600000":"10363200").append("\" cy=\"4114800\"/></a:xfrm><a:prstGeom prst=\"rect\"><a:avLst/></a:prstGeom><a:noFill/><a:ln><a:noFill/></a:ln></p:spPr><p:txBody><a:bodyPr wrap=\"square\" "+(slide.layoutMode==3?"numCol=\"2\" spcCol=\"457200\" ":"")+"lIns=\"0\" rIns=\"0\" tIns=\"0\" bIns=\"0\"/><a:lstStyle/>").append(body).append("</p:txBody></p:sp>");
        int shapeId=5;
        for(SlideShape sh:slide.shapes) {
            if("table".equals(sh.type)) { shapes.append(tableShapes(shapeId,sh)); shapeId+=tableShapeCount(sh); }
            else if("chart".equals(sh.type)) { shapes.append(chartShapes(shapeId,sh)); shapeId+=chartShapeCount(sh); }
            else shapes.append(vectorShape(shapeId++,sh));
        }
        if(hasImage) shapes.append("<p:pic><p:nvPicPr><p:cNvPr id=\"4\" name=\"Slide image\"/><p:cNvPicPr><a:picLocks noChangeAspect=\"1\"/></p:cNvPicPr><p:nvPr/></p:nvPicPr><p:blipFill><a:blip r:embed=\"rId2\"/><a:stretch><a:fillRect/></a:stretch></p:blipFill><p:spPr><a:xfrm><a:off x=\""+(int)(slide.imageX*12192000)+"\" y=\""+(int)(slide.imageY*6858000)+"\"/><a:ext cx=\""+(int)(slide.imageWidth*12192000)+"\" cy=\""+(int)(slide.imageHeight*6858000)+"\"/></a:xfrm><a:prstGeom prst=\"rect\"><a:avLst/></a:prstGeom></p:spPr></p:pic>");
        shapes.append("</p:spTree>");
        String bg=String.format(java.util.Locale.US,"%06X",slide.backgroundColor & 0xFFFFFF);
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><p:sld xmlns:a=\"http://schemas.openxmlformats.org/drawingml/2006/main\" xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\" xmlns:p=\"http://schemas.openxmlformats.org/presentationml/2006/main\"><p:cSld><p:bg><p:bgPr><a:solidFill><a:srgbClr val=\""+bg+"\"/></a:solidFill><a:effectLst/></p:bgPr></p:bg>"+shapes+"</p:cSld><p:clrMapOvr><a:masterClrMapping/></p:clrMapOvr></p:sld>";
    }
    private static String vectorShape(int id,SlideShape s) {
        int x=(int)(s.x*12192000), y=(int)(s.y*6858000);
        int cx=(int)(s.width*12192000), cy=(int)(s.height*6858000);
        String q="\"";
        String geom="rectangle".equals(s.type)?"rect":"circle".equals(s.type)?"ellipse":"line".equals(s.type)?"line":"rightArrow";
        String color=String.format(java.util.Locale.US,"%06X",s.color & 0xFFFFFF);
        if("textbox".equals(s.type)) return "<p:sp><p:nvSpPr><p:cNvPr id="+q+id+q+" name="+q+"Text box"+q+"/><p:cNvSpPr/><p:nvPr/></p:nvSpPr><p:spPr><a:xfrm><a:off x="+q+x+q+" y="+q+y+q+"/><a:ext cx="+q+cx+q+" cy="+q+cy+q+"/></a:xfrm><a:prstGeom prst="+q+"rect"+q+"><a:avLst/></a:prstGeom><a:noFill/><a:ln><a:noFill/></a:ln></p:spPr><p:txBody><a:bodyPr wrap="+q+"square"+q+" lIns="+q+"91440"+q+" rIns="+q+"91440"+q+"/><a:lstStyle/><a:p><a:r><a:rPr lang="+q+"en-US"+q+" sz="+q+(s.textSize*75)+q+" b="+q+(s.bold?1:0)+q+" i="+q+(s.italic?1:0)+q+"><a:solidFill><a:srgbClr val="+q+String.format(java.util.Locale.US,"%06X",s.textColor & 0xFFFFFF)+q+"/></a:solidFill></a:rPr><a:t xml:space="+q+"preserve"+q+">"+escape(s.text)+"</a:t></a:r></a:p></p:txBody></p:sp>";
        String fill=("line".equals(s.type)||"arrow".equals(s.type))?"<a:noFill/>":"<a:solidFill><a:srgbClr val="+q+color+q+"/></a:solidFill>";
        String line="<a:ln w="+q+"19050"+q+"><a:solidFill><a:srgbClr val="+q+color+q+"/></a:solidFill></a:ln>";
        return "<p:sp><p:nvSpPr><p:cNvPr id="+q+id+q+" name="+q+s.type+q+"/><p:cNvSpPr/><p:nvPr/></p:nvSpPr><p:spPr><a:xfrm><a:off x="+q+x+q+" y="+q+y+q+"/><a:ext cx="+q+cx+q+" cy="+q+cy+q+"/></a:xfrm><a:prstGeom prst="+q+geom+q+"><a:avLst/></a:prstGeom>"+fill+line+"</p:spPr></p:sp>";
    }

    private static int tableShapeCount(SlideShape s) {
        String[] rows=(s.text==null?"":s.text).split("\\n",-1); int cols=1;
        for(String row:rows) cols=Math.max(cols,row.split("\\t",-1).length);
        return rows.length*cols;
    }
    private static String tableShapes(int startId,SlideShape s) {
        String[] rows=(s.text==null?"":s.text).split("\\n",-1);
        int cols=1; for(String row:rows) cols=Math.max(cols,row.split("\\t",-1).length);
        StringBuilder out=new StringBuilder(); int id=startId;
        int x0=(int)(s.x*12192000),y0=(int)(s.y*6858000),totalW=(int)(s.width*12192000),totalH=(int)(s.height*6858000);
        int cellW=Math.max(1,totalW/cols),cellH=Math.max(1,totalH/Math.max(1,rows.length));
        String border="808080";
        for(int r=0;r<rows.length;r++) {
            String[] cells=rows[r].split("\\t",-1);
            for(int col=0;col<cols;col++) {
                int x=x0+col*cellW,y=y0+r*cellH;
                String fill=r==0?String.format(java.util.Locale.US,"%06X",s.color&0xFFFFFF):"FFFFFF";
                String textColor=r==0?"FFFFFF":String.format(java.util.Locale.US,"%06X",s.textColor&0xFFFFFF);
                String value=col<cells.length?cells[col]:"";
                out.append("<p:sp><p:nvSpPr><p:cNvPr id=\"").append(id++).append("\" name=\"Table cell\"/><p:cNvSpPr/><p:nvPr/></p:nvSpPr><p:spPr><a:xfrm><a:off x=\"").append(x).append("\" y=\"").append(y).append("\"/><a:ext cx=\"").append(cellW).append("\" cy=\"").append(cellH).append("\"/></a:xfrm><a:prstGeom prst=\"rect\"><a:avLst/></a:prstGeom><a:solidFill><a:srgbClr val=\"").append(fill).append("\"/></a:solidFill><a:ln w=\"12700\"><a:solidFill><a:srgbClr val=\"").append(border).append("\"/></a:solidFill></a:ln></p:spPr><p:txBody><a:bodyPr wrap=\"square\" lIns=\"45720\" rIns=\"45720\" tIns=\"22860\" bIns=\"22860\" anchor=\"ctr\"/><a:lstStyle/><a:p><a:pPr/><a:r><a:rPr lang=\"en-US\" sz=\"1200\"><a:solidFill><a:srgbClr val=\"").append(textColor).append("\"/></a:solidFill></a:rPr><a:t xml:space=\"preserve\">").append(escape(value)).append("</a:t></a:r></a:p></p:txBody></p:sp>");
            }
        }
        return out.toString();
    }
    private static List<String[]> chartData(SlideShape s) {
        List<String[]> data=new java.util.ArrayList<>();
        for(String line:(s.text==null?"":s.text).split("\\n")) {
            String[] pair=line.split("\\t",2); if(pair.length<2) pair=line.split(",",2);
            if(pair.length<2) continue;
            try { Float.parseFloat(pair[1].trim()); data.add(new String[]{pair[0].trim(),pair[1].trim()}); } catch(Exception ignored) { }
        }
        return data;
    }
    private static int chartShapeCount(SlideShape s) { return chartData(s).size()*3; }
    private static String chartShapes(int startId,SlideShape s) {
        List<String[]> data=chartData(s); if(data.isEmpty()) return "";
        float max=1; for(String[] pair:data) try { max=Math.max(max,Float.parseFloat(pair[1])); } catch(Exception ignored) { }
        int id=startId; StringBuilder out=new StringBuilder();
        float slot=s.width*.84f/data.size(),barW=slot*.58f,base=s.y+s.height*.78f,top=s.y+s.height*.12f;
        for(int i=0;i<data.size();i++) {
            float value=Float.parseFloat(data.get(i)[1]),barH=(base-top)*Math.max(0,value)/max;
            float bx=s.x+s.width*.08f+slot*i+(slot-barW)/2f,by=base-barH;
            SlideShape bar=new SlideShape("rectangle",s.color,bx,by,barW,Math.max(.005f,barH));
            out.append(vectorShape(id++,bar));
            int labelX=(int)((s.x+s.width*.08f+slot*i)*12192000),labelY=(int)((base+s.height*.015f)*6858000);
            int labelW=(int)(slot*12192000),labelH=(int)(s.height*.10f*6858000);
            out.append(shape(id++,"Chart category",labelX,labelY,labelW,labelH,data.get(i)[0],900,false,s.textColor,1));
            int valueY=(int)(Math.max(top,by-s.height*.09f)*6858000);
            out.append(shape(id++,"Chart value",labelX,valueY,labelW,labelH,data.get(i)[1],900,false,s.textColor,1));
        }
        return out.toString();
    }

    private static String shape(int id,String name,int x,int y,int cx,int cy,String text,int size,boolean bold,int color,int alignment) {
        String align=alignment==1?"ctr":alignment==2?"r":"l";
        return "<p:sp><p:nvSpPr><p:cNvPr id=\""+id+"\" name=\""+name+"\"/><p:cNvSpPr/><p:nvPr/></p:nvSpPr><p:spPr><a:xfrm><a:off x=\""+x+"\" y=\""+y+"\"/><a:ext cx=\""+cx+"\" cy=\""+cy+"\"/></a:xfrm><a:prstGeom prst=\"rect\"><a:avLst/></a:prstGeom><a:noFill/><a:ln><a:noFill/></a:ln></p:spPr><p:txBody><a:bodyPr wrap=\"square\" lIns=\"0\" rIns=\"0\" tIns=\"0\" bIns=\"0\"/><a:lstStyle/><a:p><a:pPr algn=\""+align+"\"/><a:r><a:rPr lang=\"en-US\" sz=\""+size+"\" b=\""+(bold?1:0)+"\"><a:solidFill><a:srgbClr val=\""+String.format(java.util.Locale.US,"%06X",color & 0xFFFFFF)+"\"/></a:solidFill><a:latin typeface=\"Aptos Display\"/></a:rPr><a:t>"+escape(text)+"</a:t></a:r><a:endParaRPr lang=\"en-US\"/></a:p></p:txBody></p:sp>";
    }
    private static String escape(String s) {
        if(s==null)return "";
        return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;").replace("'","&apos;");
    }
}
