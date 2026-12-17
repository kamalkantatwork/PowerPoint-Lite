package com.powerpointlite;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity {
    private static final int PICK_PPTX = 42;
    private final List<Slide> slides = new ArrayList<>();
    private SlideView slideView;
    private TextView status;
    private int current = 0;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION |
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        slides.addAll(demoSlides());
        buildUi();
        showSlide();
    }

    private void buildUi() {
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(Color.rgb(16,24,40));
        LinearLayout top=new LinearLayout(this);top.setGravity(Gravity.CENTER_VERTICAL);top.setPadding(12,6,12,6);
        TextView brand=new TextView(this);brand.setText("  PowerPoint Lite");brand.setTextColor(Color.WHITE);brand.setTextSize(19);brand.setTypeface(null,1);
        top.addView(brand,new LinearLayout.LayoutParams(0,54,1));
        Button open=button("Open PPTX");open.setOnClickListener(v->openPptx());top.addView(open);
        Button prev=button("‹");prev.setOnClickListener(v->{if(current>0){current--;showSlide();}});top.addView(prev);
        Button next=button("›");next.setOnClickListener(v->{if(current<slides.size()-1){current++;showSlide();}});top.addView(next);
        root.addView(top);

        slideView=new SlideView(this);root.addView(slideView,new LinearLayout.LayoutParams(-1,0,1));

        HorizontalScrollView toolsScroll=new HorizontalScrollView(this);toolsScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout tools=new LinearLayout(this);tools.setPadding(8,7,8,7);tools.setGravity(Gravity.CENTER_VERTICAL);
        addTool(tools,"Pointer",SlideView.Tool.LASER);addTool(tools,"Pen",SlideView.Tool.PEN);
        addTool(tools,"Highlight",SlideView.Tool.HIGHLIGHTER);addTool(tools,"Spotlight",SlideView.Tool.SPOTLIGHT);
        addTool(tools,"Magnify",SlideView.Tool.MAGNIFIER);addTool(tools,"Blackboard",SlideView.Tool.BLACKBOARD);
        addTool(tools,"Whiteboard",SlideView.Tool.WHITEBOARD);
        Button reveal=button("Reveal");reveal.setOnClickListener(v->slideView.toggleReveal());tools.addView(reveal);
        Button clear=button("Clear ink");clear.setOnClickListener(v->slideView.clearInk());tools.addView(clear);
        Button timer=button("Timer");timer.setOnClickListener(v->chooseTimer());tools.addView(timer);
        Button normal=button("Slide");normal.setOnClickListener(v->slideView.setTool(SlideView.Tool.NONE));tools.addView(normal);
        toolsScroll.addView(tools);root.addView(toolsScroll);
        status=new TextView(this);status.setTextColor(0xFFCBD5E1);status.setPadding(14,4,14,8);status.setTextSize(12);root.addView(status);
        setContentView(root);
    }

    private void addTool(LinearLayout row,String label,SlideView.Tool tool) {
        Button b=button(label);b.setOnClickListener(v->{slideView.setTool(tool);toast(label+" enabled");});row.addView(b);
    }
    private Button button(String text) {
        Button b=new Button(this);b.setText(text);b.setTextSize(12);b.setAllCaps(false);
        b.setTextColor(Color.WHITE);b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF3157D5));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,48);lp.setMargins(4,0,4,0);b.setLayoutParams(lp);return b;
    }
    private void showSlide() {
        if(slides.isEmpty())return;
        slideView.setSlide(slides.get(current),current+1,slides.size());
        status.setText("Slide "+(current+1)+" of "+slides.size()+"   •   Offline teaching tools ready");
    }
    private void openPptx() {
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("application/vnd.openxmlformats-officedocument.presentationml.presentation");
        startActivityForResult(i,PICK_PPTX);
    }
    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if(request==PICK_PPTX&&result==RESULT_OK&&data!=null&&data.getData()!=null) {
            Uri uri=data.getData();
            try {
                List<Slide> imported=PptxTextReader.read(this,uri);
                slides.clear();slides.addAll(imported);current=0;showSlide();
                toast("Imported "+slides.size()+" slides (text preview in Stage 1).");
            } catch(Exception ex) {
                new AlertDialog.Builder(this).setTitle("Could not open presentation")
                    .setMessage(ex.getMessage()==null?"Unsupported or damaged PPTX file.":ex.getMessage())
                    .setPositiveButton("OK",null).show();
            }
        }
    }
    private void chooseTimer() {
        String[] choices={"1 minute","3 minutes","5 minutes","10 minutes"};
        int[] secs={60,180,300,600};
        new AlertDialog.Builder(this).setTitle("Classroom countdown").setItems(choices,(d,which)->{
            slideView.setTimerSeconds(secs[which]);toast("Timer started");
        }).show();
    }
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    private List<Slide> demoSlides() {
        List<Slide> list=new ArrayList<>();
        Slide a=new Slide("Welcome to PowerPoint Lite");
        a.paragraphs.add("An offline presentation and classroom teaching companion.");
        a.paragraphs.add("Use the toolbar to try the laser pointer, pen, spotlight and timer.");
        list.add(a);
        Slide b=new Slide("Teaching tools");
        b.paragraphs.add("Laser pointer: guide attention.");
        b.paragraphs.add("Pen and highlighter: annotate the slide.");
        b.paragraphs.add("Spotlight and magnifier: focus on details.");
        b.paragraphs.add("Blackboard and whiteboard: write freely.");
        list.add(b);
        Slide c=new Slide("PPTX compatibility — Stage 1");
        c.paragraphs.add("This prototype imports slide text from .pptx files.");
        c.paragraphs.add("Full visual rendering, editing and saving back to PPTX are later development stages.");
        list.add(c);
        return list;
    }
}
