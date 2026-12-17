package com.powerpointlite;

import java.util.ArrayList;
import java.util.List;

public class Slide {
    public String title;
    public final List<String> paragraphs = new ArrayList<>();
    public String imagePath = "";
    public Slide(String title) { this.title = title; }
}
