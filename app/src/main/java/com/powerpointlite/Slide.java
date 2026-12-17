package com.powerpointlite;

import android.graphics.Color;
import java.util.ArrayList;
import java.util.List;

public class Slide {
    public String title;
    public final List<String> paragraphs = new ArrayList<>();
    public String imagePath = "";
    public int backgroundColor = Color.WHITE;
    public int titleColor = Color.rgb(25,38,65);
    public int bodyColor = Color.rgb(55,65,81);
    public int layoutMode = 0;
    // 0 = left, 1 = centre, 2 = right
    public int titleAlignment = 0, bodyAlignment = 0;
    public int titleScale = 100, bodyScale = 100;
    public boolean titleBold = true, bodyBold = false, bodyItalic = false;
    public final List<SlideShape> shapes = new ArrayList<>();
    public Slide(String title) { this.title = title; }
}
