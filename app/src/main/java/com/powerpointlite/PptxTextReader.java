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
                         name.matches("ppt/slides/slide[0-9]+\\.xml"))) {
                        ByteArrayOutputStream out = new ByteArrayOutputStream();
                        int count;
                        while ((count = zip.read(buffer)) != -1) out.write(buffer, 0, count);
                        parts.put(name, out.toByteArray());
                    }
                    zip.closeEntry();
                }
            }
        }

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
            if (xml != null) slides.add(parseSlide(xml, number++));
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
