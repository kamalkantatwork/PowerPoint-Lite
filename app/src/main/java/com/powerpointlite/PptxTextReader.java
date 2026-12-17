package com.powerpointlite;

import android.content.Context;
import android.net.Uri;
import android.util.Xml;

import org.xmlpull.v1.XmlPullParser;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Stage 1 PPTX text importer. Extracts text from ppt/slides/slideN.xml.
 * It intentionally does not claim full OOXML rendering or round-trip editing.
 */
public final class PptxTextReader {
    private PptxTextReader() {}

    public static List<Slide> read(Context context, Uri uri) throws Exception {
        List<SlideEntry> entries = new ArrayList<>();
        try (InputStream raw = context.getContentResolver().openInputStream(uri);
             ZipInputStream zip = new ZipInputStream(raw)) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                String name = entry.getName();
                if (name.matches("ppt/slides/slide[0-9]+\\.xml")) {
                    int number = Integer.parseInt(name.replaceAll("[^0-9]", ""));
                    XmlPullParser parser = Xml.newPullParser();
                    parser.setInput(zip, "UTF-8");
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
                    entries.add(new SlideEntry(number, slide));
                }
                zip.closeEntry();
            }
        }
        Collections.sort(entries, (a,b) -> Integer.compare(a.number, b.number));
        List<Slide> slides = new ArrayList<>();
        for (SlideEntry e : entries) slides.add(e.slide);
        if (slides.isEmpty()) throw new IllegalArgumentException("No readable PowerPoint slides were found.");
        return slides;
    }

    private static class SlideEntry {
        final int number; final Slide slide;
        SlideEntry(int number, Slide slide) { this.number = number; this.slide = slide; }
    }
}
