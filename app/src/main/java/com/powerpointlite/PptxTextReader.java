package com.powerpointlite;

import android.content.Context;
import android.net.Uri;
import android.util.Xml;

import org.xmlpull.v1.XmlPullParser;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Text importer for PPTX files. Uses presentation relationships to preserve
 * the actual slide sequence instead of assuming filenames define the order.
 * It does not perform full OOXML visual rendering.
 */
public final class PptxTextReader {
    private static final String REL_NS =
        "http://schemas.openxmlformats.org/officeDocument/2006/relationships";

    private PptxTextReader() {}

    public static List<Slide> read(Context context, Uri uri) throws Exception {
        Map<String, byte[]> parts = new HashMap<>();
        try (InputStream raw = context.getContentResolver().openInputStream(uri)) {
            if (raw == null) throw new IllegalArgumentException("Unable to open this PowerPoint file.");
            try (ZipInputStream zip = new ZipInputStream(raw)) {
                ZipEntry entry;
                byte[] buffer = new byte[8192];
                while ((entry = zip.getNextEntry()) != null) {
                    String name = entry.getName();
                    if (!entry.isDirectory() &&
                        (name.equals("ppt/presentation.xml") ||
                         name.equals("ppt/_rels/presentation.xml.rels") ||
                         name.matches("ppt/slides/slide[0-9]+\\.xml") ||
                         name.matches("ppt/slides/_rels/slide[0-9]+\\.xml\\.rels") ||
                         name.startsWith("ppt/media/"))) {
                        ByteArrayOutputStream out = new ByteArrayOutputStream();
                        int count;
                        while ((count = zip.read(buffer)) != -1) out.write(buffer, 0, count);
                        parts.put(name, out.toByteArray());
                    }
                    zip.closeEntry();
                }
            }
        }

        long[] slideSize = readSlideSize(parts.get("ppt/presentation.xml"));
        List<String> orderedPaths = presentationSlideOrder(parts);
        if (orderedPaths.isEmpty()) {
            List<String> fallback = new ArrayList<>();
            for (String name : parts.keySet()) {
                if (name.matches("ppt/slides/slide[0-9]+\\.xml")) fallback.add(name);
            }
            Collections.sort(fallback, new Comparator<String>() {
                @Override public int compare(String a, String b) {
                    return Integer.compare(slideNumber(a), slideNumber(b));
                }
            });
            orderedPaths = fallback;
        }

        List<Slide> slides = new ArrayList<>();
        int number = 1;
        for (String path : orderedPaths) {
            byte[] xml = parts.get(path);
            if (xml != null) {
                Slide slide=parseSlide(xml,number);
                attachFirstImage(context,parts,path,slide,number,slideSize[0],slideSize[1]);
                slides.add(slide); number++;
            }
        }
        if (slides.isEmpty()) {
            throw new IllegalArgumentException("No readable PowerPoint slides were found.");
        }
        return slides;
    }

    private static List<String> presentationSlideOrder(Map<String, byte[]> parts) {
        List<String> result = new ArrayList<>();
        byte[] presentation = parts.get("ppt/presentation.xml");
        byte[] relationships = parts.get("ppt/_rels/presentation.xml.rels");
        if (presentation == null || relationships == null) return result;

        try {
            Map<String, String> targets = new HashMap<>();
            XmlPullParser relParser = Xml.newPullParser();
            relParser.setInput(new ByteArrayInputStream(relationships), "UTF-8");
            int event;
            while ((event = relParser.next()) != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG && "Relationship".equals(relParser.getName())) {
                    String id = relParser.getAttributeValue(null, "Id");
                    String target = relParser.getAttributeValue(null, "Target");
                    String type = relParser.getAttributeValue(null, "Type");
                    if (id != null && target != null && type != null && type.endsWith("/slide")) {
                        targets.put(id, normalizeSlideTarget(target));
                    }
                }
            }

            XmlPullParser slideParser = Xml.newPullParser();
            slideParser.setInput(new ByteArrayInputStream(presentation), "UTF-8");
            Set<String> seen = new LinkedHashSet<>();
            while ((event = slideParser.next()) != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG && "sldId".equals(slideParser.getName())) {
                    String relationshipId = slideParser.getAttributeValue(REL_NS, "id");
                    if (relationshipId == null) {
                        relationshipId = slideParser.getAttributeValue(null, "r:id");
                    }
                    String target = targets.get(relationshipId);
                    if (target != null && seen.add(target)) result.add(target);
                }
            }
        } catch (Exception ignored) {
            result.clear();
        }
        return result;
    }


    private static long[] readSlideSize(byte[] presentation) {
        long width=12192000L, height=6858000L;
        if(presentation==null) return new long[]{width,height};
        try {
            XmlPullParser parser=Xml.newPullParser(); parser.setInput(new ByteArrayInputStream(presentation),"UTF-8");
            int event;
            while((event=parser.next())!=XmlPullParser.END_DOCUMENT) {
                if(event==XmlPullParser.START_TAG && "sldSz".equals(parser.getName())) {
                    width=parseLong(parser.getAttributeValue(null,"cx"),width);
                    height=parseLong(parser.getAttributeValue(null,"cy"),height);
                    break;
                }
            }
        } catch(Exception ignored) { }
        return new long[]{Math.max(1,width),Math.max(1,height)};
    }

    // Imports the first picture on each slide; the current slide model supports one image.
    private static void attachFirstImage(Context context,Map<String,byte[]> parts,String slidePath,Slide slide,int number,long slideWidth,long slideHeight) {
        String relPath=slidePath.substring(0,slidePath.lastIndexOf('/')+1)+"_rels/"+slidePath.substring(slidePath.lastIndexOf('/')+1)+".rels";
        byte[] relBytes=parts.get(relPath), slideBytes=parts.get(slidePath);
        if(relBytes==null || slideBytes==null) return;
        try {
            Map<String,String> targets=new HashMap<>();
            XmlPullParser relParser=Xml.newPullParser(); relParser.setInput(new ByteArrayInputStream(relBytes),"UTF-8");
            int event;
            while((event=relParser.next())!=XmlPullParser.END_DOCUMENT) {
                if(event==XmlPullParser.START_TAG && "Relationship".equals(relParser.getName())) {
                    String id=relParser.getAttributeValue(null,"Id"), target=relParser.getAttributeValue(null,"Target"), type=relParser.getAttributeValue(null,"Type");
                    if(id!=null && target!=null && type!=null && type.endsWith("/image")) targets.put(id,normalizePartTarget("ppt/slides",target));
                }
            }
            String imageRel=null; long x=0,y=0,cx=0,cy=0; boolean inPic=false;
            XmlPullParser parser=Xml.newPullParser(); parser.setInput(new ByteArrayInputStream(slideBytes),"UTF-8");
            while((event=parser.next())!=XmlPullParser.END_DOCUMENT) {
                if(event==XmlPullParser.START_TAG && "pic".equals(parser.getName())) inPic=true;
                else if(inPic && event==XmlPullParser.START_TAG && "blip".equals(parser.getName())) {
                    imageRel=parser.getAttributeValue(REL_NS,"embed");
                    if(imageRel==null) imageRel=parser.getAttributeValue(null,"r:embed");
                } else if(inPic && event==XmlPullParser.START_TAG && "off".equals(parser.getName())) {
                    x=parseLong(parser.getAttributeValue(null,"x"),0); y=parseLong(parser.getAttributeValue(null,"y"),0);
                } else if(inPic && event==XmlPullParser.START_TAG && "ext".equals(parser.getName())) {
                    cx=parseLong(parser.getAttributeValue(null,"cx"),0); cy=parseLong(parser.getAttributeValue(null,"cy"),0);
                } else if(inPic && event==XmlPullParser.END_TAG && "pic".equals(parser.getName())) break;
            }
            String mediaPath=targets.get(imageRel); byte[] image=mediaPath==null?null:parts.get(mediaPath);
            if(image==null || image.length==0) return;
            String extension=mediaPath.substring(mediaPath.lastIndexOf('.')+1).replaceAll("[^A-Za-z0-9]","");
            if(extension.isEmpty()) extension="img";
            java.io.File folder=new java.io.File(context.getFilesDir(),"pptx_import_images");
            if(!folder.exists() && !folder.mkdirs()) return;
            java.io.File output=new java.io.File(folder,"slide_"+number+"_"+System.currentTimeMillis()+"."+extension);
            try(java.io.FileOutputStream stream=new java.io.FileOutputStream(output)) { stream.write(image); }
            slide.imagePath=output.getAbsolutePath();
            if(cx>0 && cy>0) {
                slide.imageX=Math.max(0f,Math.min(.94f,(float)x/(float)slideWidth));
                slide.imageY=Math.max(0f,Math.min(.94f,(float)y/(float)slideHeight));
                slide.imageWidth=Math.max(.06f,Math.min(1f-slide.imageX,(float)cx/(float)slideWidth));
                slide.imageHeight=Math.max(.06f,Math.min(1f-slide.imageY,(float)cy/(float)slideHeight));
            }
        } catch(Exception ignored) { }
    }
    private static String normalizePartTarget(String base,String target) {
        String value=target.replace('\\', '/');
        java.util.List<String> segments=new java.util.ArrayList<>();
        if(!value.startsWith("/")) for(String part:base.split("/")) if(!part.isEmpty()) segments.add(part);
        for(String part:value.split("/")) {
            if(part.isEmpty() || ".".equals(part)) continue;
            if("..".equals(part)) { if(!segments.isEmpty()) segments.remove(segments.size()-1); }
            else segments.add(part);
        }
        StringBuilder out=new StringBuilder();
        for(String part:segments) { if(out.length()>0) out.append('/'); out.append(part); }
        return out.toString();
    }
    private static long parseLong(String value,long fallback) {
        try { return Long.parseLong(value); } catch(Exception ignored) { return fallback; }
    }

    private static String normalizeSlideTarget(String target) {
        String value = target.replace('\\', '/');
        List<String> segments = new ArrayList<>();
        if (!value.startsWith("/")) segments.add("ppt");
        for (String part : value.split("/")) {
            if (part.length() == 0 || ".".equals(part)) continue;
            if ("..".equals(part)) {
                if (!segments.isEmpty()) segments.remove(segments.size() - 1);
            } else {
                segments.add(part);
            }
        }
        StringBuilder normalized = new StringBuilder();
        for (String part : segments) {
            if (normalized.length() > 0) normalized.append('/');
            normalized.append(part);
        }
        return normalized.toString();
    }

    private static int slideNumber(String path) {
        String digits = path.replaceAll("[^0-9]", "");
        try { return Integer.parseInt(digits); }
        catch (Exception ignored) { return Integer.MAX_VALUE; }
    }

    private static Slide parseSlide(byte[] xml, int number) throws Exception {
        XmlPullParser parser = Xml.newPullParser();
        parser.setInput(new ByteArrayInputStream(xml), "UTF-8");
        List<String> texts = new ArrayList<>();
        StringBuilder paragraph = new StringBuilder();
        boolean inText = false;
        int event;
        while ((event = parser.next()) != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && "t".equals(parser.getName())) {
                inText = true;
            } else if (event == XmlPullParser.TEXT && inText) {
                paragraph.append(parser.getText());
            } else if (event == XmlPullParser.END_TAG && "t".equals(parser.getName())) {
                inText = false;
            } else if (event == XmlPullParser.END_TAG && "p".equals(parser.getName())) {
                String value = paragraph.toString().trim();
                if (!value.isEmpty()) texts.add(value);
                paragraph.setLength(0);
            }
        }

        Slide slide = new Slide(texts.isEmpty() ? "Slide " + number : texts.get(0));
        if (texts.size() > 1) slide.paragraphs.addAll(texts.subList(1, texts.size()));
        else if (!texts.isEmpty()) slide.paragraphs.add(texts.get(0));
        return slide;
    }
}
