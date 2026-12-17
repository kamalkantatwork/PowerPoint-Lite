package com.powerpointlite;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public class MainActivity extends Activity {
    private static final int PICK_PPTX=42;
    private static final int PICK_IMAGE=45;
    private static final int CREATE_PDF=43;
    private static final int CREATE_PPTX=44;
    private final List<Slide> slides=new ArrayList<>();
    private LinearLayout root,top,left,thumbs,actions,tools,work;
    private TextView brand,status;
    private Button themeButton,presentButton;
    private SlideView canvas;
    private boolean darkMode,presenting;
    private int current=0;
    private String currentFile=null;

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        darkMode=getSharedPreferences("powerpoint_lite_settings",MODE_PRIVATE).getBoolean("dark_mode",false);
        slides.addAll(demoSlides());
        String last=getSharedPreferences("powerpoint_lite_settings",MODE_PRIVATE).getString("last_file",null);
        boolean restored=false;
        if(last!=null && new File(getFilesDir(),last).exists()) restored=loadFile(last,false);
        if(!restored && new File(getFilesDir(),"__recovery.json").exists()) {
            loadFile("__recovery.json",false); currentFile=null;
        }
        buildUi(); applyTheme(); refresh();
    }
    private void buildUi() {
        root=new LinearLayout(this); root.setOrientation(1); root.setPadding(8,6,8,6);
        top=new LinearLayout(this); top.setGravity(Gravity.CENTER_VERTICAL); top.setPadding(10,4,10,4);
        brand=new TextView(this); brand.setText("  POWERPOINT LITE"); brand.setTextSize(17); brand.setTypeface(null,1);
        top.addView(brand,new LinearLayout.LayoutParams(170,54));
        topButton("＋ New",this::newDeck); topButton("▣ Open",this::openSaved);
        topButton("Save",this::saveDeck); topButton("Import",this::openPptx);
        topButton("Export PDF",this::createPdf); topButton("Export PPTX",this::createPptx);
        themeButton=button("☾"); themeButton.setOnClickListener(v->toggleTheme()); top.addView(themeButton);
        presentButton=button("▶ Present"); presentButton.setOnClickListener(v->setPresenting(!presenting)); top.addView(presentButton);
        HorizontalScrollView topScroll=new HorizontalScrollView(this);
        topScroll.setHorizontalScrollBarEnabled(false); topScroll.addView(top);
        root.addView(topScroll,new LinearLayout.LayoutParams(-1,-2));

        work=new LinearLayout(this); work.setOrientation(0); work.setPadding(0,8,0,8);
        left=new LinearLayout(this); left.setOrientation(1); left.setPadding(9,9,9,9);
        TextView label=new TextView(this); label.setText("SLIDES"); label.setTextSize(12); label.setTypeface(null,1);
        label.setPadding(8,4,4,10); left.addView(label);
        ScrollView scroll=new ScrollView(this); thumbs=new LinearLayout(this); thumbs.setOrientation(1); scroll.addView(thumbs);
        left.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        work.addView(left,new LinearLayout.LayoutParams(0,-1,0.25f));
        LinearLayout stage=new LinearLayout(this); stage.setGravity(Gravity.CENTER); stage.setPadding(10,8,8,8);
        canvas=new SlideView(this);
        canvas.setOnNavigationListener(new SlideView.OnNavigationListener(){ public void onPrevious(){previousSlide();} public void onNext(){nextSlide();} });
        canvas.setOnShapeChangedListener(()->autoSave());
        canvas.setOnImageChangedListener(()->{autoSave();toast("Image position saved.");});
        stage.addView(canvas,new LinearLayout.LayoutParams(-1,-1));
        work.addView(stage,new LinearLayout.LayoutParams(0,-1,0.75f));
        root.addView(work,new LinearLayout.LayoutParams(-1,0,1));

        actions=new LinearLayout(this); actions.setGravity(Gravity.CENTER); actions.setPadding(4,5,4,5);
        actionButton("＋ Add slide",this::addSlide); actionButton("✎ Edit",this::editSlide);
        actionButton("▣ Duplicate",this::duplicateSlide); actionButton("⌫ Delete",this::deleteSlide);
        actionButton("Move up",this::moveSlideUp); actionButton("Move down",this::moveSlideDown); actionButton("Add image",this::pickImage); actionButton("Image layout",this::chooseImageLayout);
        actionButton("Add text box",this::addTextBox); actionButton("Edit object",this::editSelectedObject); actionButton("Duplicate object",this::duplicateSelectedObject); actionButton("Bring forward",()->moveSelectedObject(true)); actionButton("Send backward",()->moveSelectedObject(false)); actionButton("Speaker notes",this::editSpeakerNotes); actionButton("Background",this::chooseBackground); actionButton("Text colour",this::chooseTextColor); actionButton("Typography",this::chooseTypography); actionButton("Alignment",this::chooseAlignment); actionButton("Layout",this::chooseLayout); actionButton("Add shape",this::addShape); actionButton("Add table",this::addTable); actionButton("Add chart",this::addChart); actionButton("Delete shape",this::deleteSelectedShape);
        HorizontalScrollView actionScroll=new HorizontalScrollView(this);
        actionScroll.setHorizontalScrollBarEnabled(false); actionScroll.addView(actions);
        root.addView(actionScroll,new LinearLayout.LayoutParams(-1,-2));

        HorizontalScrollView hs=new HorizontalScrollView(this); hs.setHorizontalScrollBarEnabled(false);
        tools=new LinearLayout(this); tools.setGravity(Gravity.CENTER_VERTICAL); tools.setPadding(5,4,5,4);
        toolButton("◀ Previous",this::previousSlide);
        toolButton("Next ▶",this::nextSlide);
        toolButton("Pointer",()->canvas.setTool(SlideView.Tool.LASER));
        toolButton("Pen",()->canvas.setTool(SlideView.Tool.PEN));
        toolButton("Highlight",()->canvas.setTool(SlideView.Tool.HIGHLIGHTER));
        toolButton("Spotlight",()->canvas.setTool(SlideView.Tool.SPOTLIGHT));
        toolButton("Magnify",()->canvas.setTool(SlideView.Tool.MAGNIFIER));
        toolButton("Blackboard",()->canvas.setTool(SlideView.Tool.BLACKBOARD));
        toolButton("Whiteboard",()->canvas.setTool(SlideView.Tool.WHITEBOARD));
        toolButton("Reveal",()->canvas.toggleReveal()); toolButton("Clear",()->canvas.clearInk());
        toolButton("Timer",this::chooseTimer); toolButton("Normal",()->canvas.setTool(SlideView.Tool.NONE));
        hs.addView(tools); root.addView(hs,new LinearLayout.LayoutParams(-1,-2));
        status=new TextView(this); status.setTextSize(11); status.setPadding(10,5,10,2); root.addView(status);
        setContentView(root);
    }
    private Button button(String s) {
        Button b=new Button(this); b.setText(s); b.setTextSize(11); b.setAllCaps(false);
        b.setTextColor(darkMode?0xFFF8FAFC:0xFF1E293B);
        android.graphics.drawable.GradientDrawable shape=new android.graphics.drawable.GradientDrawable();
        shape.setColor(darkMode?0xFF334155:0xFFE7EDF7); shape.setCornerRadius(14);
        shape.setStroke(1,darkMode?0xFF475569:0xFFD4DCE9); b.setBackground(shape);
        b.setPadding(9,2,9,2);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,42); p.setMargins(3,2,3,2); b.setLayoutParams(p); return b;
    }
    private void topButton(String s,Runnable r) { Button b=button(s); b.setOnClickListener(v->r.run()); top.addView(b); }
    private void actionButton(String s,Runnable r) { Button b=button(s); b.setOnClickListener(v->r.run()); actions.addView(b); }
    private void toolButton(String s,Runnable r) { Button b=button(s); b.setOnClickListener(v->r.run()); tools.addView(b); }
    private void refresh() {
        if(slides.isEmpty()) slides.add(new Slide("Untitled slide"));
        current=Math.max(0,Math.min(current,slides.size()-1)); thumbs.removeAllViews();
        for(int i=0;i<slides.size();i++) {
            final int n=i; String title=slides.get(i).title;
            if(title==null||title.trim().isEmpty()) title="Untitled";
            if(title.length()>22) title=title.substring(0,21)+"…";
            LinearLayout card=new LinearLayout(this); card.setOrientation(1); card.setPadding(5,5,5,5);
            card.setBackgroundColor(i==current?(darkMode?0xFF263B64:0xFFDCE8FF):(darkMode?0xFF263244:0xFFF8FAFC));
            TextView number=new TextView(this); number.setText((i==current?"●  ":"")+"SLIDE "+(i+1)); number.setTextSize(10);
            number.setTextColor(darkMode?0xFFCBD5E1:0xFF64748B); card.addView(number);
            TextView preview=new TextView(this); preview.setText(title); preview.setTextSize(12); preview.setTypeface(null,1);
            preview.setTextColor(darkMode?Color.WHITE:0xFF172033); preview.setMaxLines(2); preview.setPadding(3,5,3,5); card.addView(preview);
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,74); p.setMargins(2,4,2,4); thumbs.addView(card,p);
            card.setOnClickListener(v->{current=n;refresh();});
        }
        canvas.setSlide(slides.get(current),current+1,slides.size());
        status.setText("  Slide "+(current+1)+" of "+slides.size()+(currentFile==null?"     •     Unsaved":"     •     "+currentFile));
    }
    private void addSlide() {
        Slide s=new Slide("New slide"); s.paragraphs.add("Add your text here.");
        slides.add(s); current=slides.size()-1; refresh(); editSlide();
    }
    private void editSlide() {
        Slide s=slides.get(current); LinearLayout form=new LinearLayout(this); form.setOrientation(1); form.setPadding(16,4,16,2);
        EditText title=new EditText(this); title.setSingleLine(true); title.setHint("Slide title"); title.setText(s.title); form.addView(title);
        EditText body=new EditText(this); body.setMinLines(5); body.setGravity(Gravity.TOP); body.setHint("One bullet or paragraph per line");
        StringBuilder initial=new StringBuilder(); for(String line:s.paragraphs){if(initial.length()>0)initial.append("\n");initial.append(line);} body.setText(initial.toString()); form.addView(body);
        new AlertDialog.Builder(this).setTitle("Edit slide").setView(form).setNegativeButton("Cancel",null).setPositiveButton("Save",(d,w)->{
            s.title=title.getText().toString().trim(); s.paragraphs.clear();
            for(String line:body.getText().toString().split("\\n")) if(!line.trim().isEmpty()) s.paragraphs.add(line.trim());
            refresh(); autoSave();
        }).show();
    }
    private void duplicateSlide() {
        Slide old=slides.get(current),copy=new Slide((old.title==null?"Slide":old.title)+" (copy)");
        copy.imageX=old.imageX; copy.imageY=old.imageY; copy.imageWidth=old.imageWidth; copy.imageHeight=old.imageHeight; copy.speakerNotes=old.speakerNotes; copy.paragraphs.addAll(old.paragraphs); for(SlideShape sh:old.shapes) copy.shapes.add(sh.copy()); copy.imagePath=old.imagePath; copy.backgroundColor=old.backgroundColor; copy.titleColor=old.titleColor; copy.bodyColor=old.bodyColor; copy.layoutMode=old.layoutMode; copy.titleAlignment=old.titleAlignment; copy.bodyAlignment=old.bodyAlignment; copy.titleScale=old.titleScale; copy.bodyScale=old.bodyScale; copy.titleBold=old.titleBold; copy.bodyBold=old.bodyBold; copy.bodyItalic=old.bodyItalic; slides.add(current+1,copy); current++; refresh(); autoSave();
    }
    private void deleteSlide() {
        if(slides.size()==1){toast("At least one slide is required.");return;}
        new AlertDialog.Builder(this).setTitle("Delete this slide?").setNegativeButton("Cancel",null)
            .setPositiveButton("Delete",(d,w)->{slides.remove(current);current=Math.max(0,current-1);refresh();autoSave();}).show();
    }
    private void newDeck() {
        new AlertDialog.Builder(this).setTitle("New presentation").setMessage("Start a blank presentation? Save current work first if needed.")
            .setNegativeButton("Cancel",null).setPositiveButton("Create",(d,w)->{
                slides.clear();slides.add(new Slide("Untitled presentation"));current=0;currentFile=null;setPresenting(false);refresh();
            }).show();
    }
    private String safeName(String s){return s==null?"":s.trim().replaceAll("[^A-Za-z0-9_-]","_");}
    private boolean writeDeck(String name) {
        try {
            JSONArray arr=new JSONArray();
            for(Slide s:slides){JSONObject o=new JSONObject();o.put("title",s.title);o.put("imagePath",s.imagePath==null?"":s.imagePath);o.put("imageX",s.imageX);o.put("imageY",s.imageY);o.put("imageWidth",s.imageWidth);o.put("imageHeight",s.imageHeight);o.put("speakerNotes",s.speakerNotes);o.put("backgroundColor",s.backgroundColor);o.put("titleColor",s.titleColor);o.put("bodyColor",s.bodyColor);o.put("layoutMode",s.layoutMode);o.put("titleAlignment",s.titleAlignment);o.put("bodyAlignment",s.bodyAlignment);o.put("titleScale",s.titleScale);o.put("bodyScale",s.bodyScale);o.put("titleBold",s.titleBold);o.put("bodyBold",s.bodyBold);o.put("bodyItalic",s.bodyItalic);JSONArray sa=new JSONArray();for(SlideShape sh:s.shapes){JSONObject so=new JSONObject();so.put("type",sh.type);so.put("color",sh.color);so.put("x",sh.x);so.put("y",sh.y);so.put("width",sh.width);so.put("height",sh.height);so.put("text",sh.text);so.put("textColor",sh.textColor);so.put("textSize",sh.textSize);so.put("bold",sh.bold);so.put("italic",sh.italic);sa.put(so);}o.put("shapes",sa);JSONArray p=new JSONArray();for(String line:s.paragraphs)p.put(line);o.put("paragraphs",p);arr.put(o);}
            JSONObject deck=new JSONObject();deck.put("slides",arr);
            FileOutputStream out=openFileOutput(name,MODE_PRIVATE);out.write(deck.toString().getBytes(StandardCharsets.UTF_8));out.close();return true;
        } catch(Exception e){toast("Save failed: "+e.getMessage());return false;}
    }
    private void saveDeck() {
        EditText name=new EditText(this);name.setSingleLine(true);name.setHint("Presentation name");
        if(currentFile!=null)name.setText(currentFile.replace(".json",""));
        new AlertDialog.Builder(this).setTitle("Save presentation").setView(name).setNegativeButton("Cancel",null)
            .setPositiveButton("Save",(d,w)->{
                String n=safeName(name.getText().toString());if(n.isEmpty()){toast("Enter a name.");return;}
                currentFile=n+".json";
                if(writeDeck(currentFile)){
                    writeDeck("__recovery.json");
                    getSharedPreferences("powerpoint_lite_settings",MODE_PRIVATE).edit().putString("last_file",currentFile).apply();
                    refresh();toast("Presentation saved.");
                }
            }).show();
    }
    private void autoSave(){
        if(currentFile!=null) writeDeck(currentFile);
        writeDeck("__recovery.json");
    }

    @Override protected void onPause() {
        autoSave();
        super.onPause();
    }
    private void openSaved() {
        File[] files=getFilesDir().listFiles((dir,name)->name.endsWith(".json"));
        if(files==null||files.length==0){toast("No saved presentations yet.");return;}
        String[] names=new String[files.length];for(int i=0;i<files.length;i++)names[i]=files[i].getName().replace(".json","");
        new AlertDialog.Builder(this).setTitle("Open presentation").setItems(names,(d,n)->{
            if(loadFile(files[n].getName(),true)){currentFile=files[n].getName();setPresenting(false);refresh();}
        }).setNegativeButton("Cancel",null).show();
    }
    private boolean loadFile(String name,boolean notify) {
        try {
            File f=new File(getFilesDir(),name);byte[] bytes=new byte[(int)f.length()];
            FileInputStream in=openFileInput(name);int count=in.read(bytes);in.close();
            JSONObject deck=new JSONObject(new String(bytes,0,count,StandardCharsets.UTF_8));JSONArray arr=deck.getJSONArray("slides");
            List<Slide> loaded=new ArrayList<>();
            for(int i=0;i<arr.length();i++){JSONObject o=arr.getJSONObject(i);Slide s=new Slide(o.optString("title","Untitled slide"));s.imagePath=o.optString("imagePath","");s.imageX=(float)o.optDouble("imageX",.62);s.imageY=(float)o.optDouble("imageY",.28);s.imageWidth=(float)o.optDouble("imageWidth",.30);s.imageHeight=(float)o.optDouble("imageHeight",.42);s.speakerNotes=o.optString("speakerNotes","");s.backgroundColor=o.optInt("backgroundColor",Color.WHITE);s.titleColor=o.optInt("titleColor",Color.rgb(25,38,65));s.bodyColor=o.optInt("bodyColor",Color.rgb(55,65,81));s.layoutMode=o.optInt("layoutMode",0);s.titleAlignment=o.optInt("titleAlignment",0);s.bodyAlignment=o.optInt("bodyAlignment",0);s.titleScale=o.optInt("titleScale",100);s.bodyScale=o.optInt("bodyScale",100);s.titleBold=o.optBoolean("titleBold",true);s.bodyBold=o.optBoolean("bodyBold",false);s.bodyItalic=o.optBoolean("bodyItalic",false);JSONArray sa=o.optJSONArray("shapes");if(sa!=null)for(int k=0;k<sa.length();k++){JSONObject so=sa.getJSONObject(k);SlideShape sh=new SlideShape(so.optString("type","rectangle"),so.optInt("color",0xFF3157D5),(float)so.optDouble("x",.58),(float)so.optDouble("y",.35),(float)so.optDouble("width",.23),(float)so.optDouble("height",.22));sh.text=so.optString("text","");sh.textColor=so.optInt("textColor",0xFF172033);sh.textSize=so.optInt("textSize",26);sh.bold=so.optBoolean("bold",false);sh.italic=so.optBoolean("italic",false);s.shapes.add(sh);}JSONArray p=o.optJSONArray("paragraphs");if(p!=null)for(int j=0;j<p.length();j++)s.paragraphs.add(p.optString(j));loaded.add(s);}
            if(!loaded.isEmpty()){slides.clear();slides.addAll(loaded);current=0;currentFile=name;}
            if(notify)toast("Presentation opened.");return true;
        }catch(Exception e){if(notify)toast("Could not open presentation.");return false;}
    }
    private void setPresenting(boolean value) {
        presenting=value;
        left.setVisibility(value?View.GONE:View.VISIBLE);
        actions.setVisibility(value?View.GONE:View.VISIBLE);
        canvas.setPresentationMode(value);
        LinearLayout stage=(LinearLayout)work.getChildAt(1);
        LinearLayout.LayoutParams stageParams=(LinearLayout.LayoutParams)stage.getLayoutParams();
        stageParams.width=0; stageParams.weight=value?1f:.75f; stage.setLayoutParams(stageParams);
        presentButton.setText(value?"Exit show":"▶ Present");
        if(value) canvas.setTool(SlideView.Tool.NONE);
        refresh();
    }

    @Override public boolean dispatchKeyEvent(android.view.KeyEvent event) {
        if(presenting && event.getAction()==android.view.KeyEvent.ACTION_DOWN) {
            int key=event.getKeyCode();
            if(key==android.view.KeyEvent.KEYCODE_DPAD_RIGHT || key==android.view.KeyEvent.KEYCODE_PAGE_DOWN || key==android.view.KeyEvent.KEYCODE_SPACE) { nextSlide(); return true; }
            if(key==android.view.KeyEvent.KEYCODE_DPAD_LEFT || key==android.view.KeyEvent.KEYCODE_PAGE_UP) { previousSlide(); return true; }
            if(key==android.view.KeyEvent.KEYCODE_ESCAPE) { setPresenting(false); return true; }
        }
        return super.dispatchKeyEvent(event);
    }

    @Override public void onBackPressed() {
        if(presenting) setPresenting(false);
        else super.onBackPressed();
    }
    private void toggleTheme() {
        darkMode=!darkMode;getSharedPreferences("powerpoint_lite_settings",MODE_PRIVATE).edit().putBoolean("dark_mode",darkMode).apply();
        applyTheme();refresh();toast(darkMode?"Dark Mode on":"Light Mode on");
    }
    private void applyTheme() {
        root.setBackgroundColor(darkMode?0xFF0B1220:0xFFF1F4F9);
        top.setBackgroundColor(darkMode?0xFF111C2E:Color.WHITE);
        left.setBackgroundColor(darkMode?0xFF172235:0xFFE8EDF5);
        actions.setBackgroundColor(darkMode?0xFF111C2E:Color.WHITE);
        tools.setBackgroundColor(darkMode?0xFF111C2E:0xFFE8EDF5);
        brand.setTextColor(darkMode?Color.WHITE:0xFF172033);
        status.setTextColor(darkMode?0xFFB8C4D6:0xFF64748B);
        themeButton.setText(darkMode?"☀":"☾");
        canvas.setDarkMode(darkMode);
    }
    private void openPptx() {
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("application/vnd.openxmlformats-officedocument.presentationml.presentation");startActivityForResult(i,PICK_PPTX);
    }
    @Override protected void onActivityResult(int req,int res,Intent data) {
        super.onActivityResult(req,res,data);
        if(req==CREATE_PDF&&res==RESULT_OK&&data!=null&&data.getData()!=null) {
            writePdf(data.getData());
            return;
        }
        if(req==CREATE_PPTX&&res==RESULT_OK&&data!=null&&data.getData()!=null) {
            writePptx(data.getData());
            return;
        }
        if(req==PICK_IMAGE&&res==RESULT_OK&&data!=null&&data.getData()!=null) {
            importImage(data.getData());
            return;
        }
        if(req==PICK_PPTX&&res==RESULT_OK&&data!=null&&data.getData()!=null)try{
            List<Slide> imported=PptxTextReader.read(this,data.getData());slides.clear();slides.addAll(imported);current=0;currentFile=null;setPresenting(false);refresh();
            toast("Imported "+slides.size()+" slides (text and first image per slide where supported).");
        }catch(Exception e){new AlertDialog.Builder(this).setTitle("Could not open PPTX").setMessage(e.getMessage()).setPositiveButton("OK",null).show();}
    }

    private void chooseImageLayout() {
        Slide s=slides.get(current);
        if(s.imagePath==null || s.imagePath.isEmpty()) { toast("Add an image first."); return; }
        String[] options={"Move / resize image","Fit on right","Fit on left","Full slide","Remove image"};
        new AlertDialog.Builder(this).setTitle("Image layout").setItems(options,(d,n)->{
            if(n==0) {
                canvas.setTool(SlideView.Tool.IMAGE);
                toast("Drag the image to move it. Drag its bottom-right handle to resize. Tap Normal when finished.");
            } else if(n==1) {
                s.imageX=.62f; s.imageY=.25f; s.imageWidth=.30f; s.imageHeight=.48f;
                canvas.setTool(SlideView.Tool.NONE); refresh(); autoSave();
            } else if(n==2) {
                s.imageX=.08f; s.imageY=.25f; s.imageWidth=.30f; s.imageHeight=.48f;
                canvas.setTool(SlideView.Tool.NONE); refresh(); autoSave();
            } else if(n==3) {
                s.imageX=.04f; s.imageY=.04f; s.imageWidth=.92f; s.imageHeight=.92f;
                canvas.setTool(SlideView.Tool.NONE); refresh(); autoSave();
            } else {
                s.imagePath=""; s.imageX=.62f; s.imageY=.28f; s.imageWidth=.30f; s.imageHeight=.42f;
                canvas.setTool(SlideView.Tool.NONE); refresh(); autoSave();
            }
            if(n>0) toast("Image layout updated.");
        }).show();
    }

    private void pickImage() {
        Intent intent=new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("image/*");
        startActivityForResult(intent,PICK_IMAGE);
    }

    private void importImage(Uri source) {
        try {
            String type=getContentResolver().getType(source);
            String extension="img";
            if(type!=null && type.contains("/")) {
                String candidate=type.substring(type.indexOf('/')+1).replaceAll("[^A-Za-z0-9]","");
                if(!candidate.isEmpty()) extension=candidate;
            }
            File folder=new File(getFilesDir(),"slide_images");
            if(!folder.exists() && !folder.mkdirs()) throw new IOException("Could not create image storage.");
            File target=new File(folder,UUID.randomUUID().toString()+"."+extension);
            try(InputStream in=getContentResolver().openInputStream(source);
                OutputStream out=new FileOutputStream(target)) {
                if(in==null) throw new IOException("Could not read selected image.");
                byte[] buffer=new byte[8192]; int count;
                while((count=in.read(buffer))!=-1) out.write(buffer,0,count);
            }
            slides.get(current).imagePath=target.getAbsolutePath();
            refresh(); autoSave(); toast("Image added to this slide.");
        } catch(Exception e) {
            toast("Image could not be added: "+e.getMessage());
        }
    }

    private void createPdf() {
        Intent intent=new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/pdf");
        intent.putExtra(Intent.EXTRA_TITLE,"PowerPoint-Lite-Presentation.pdf");
        startActivityForResult(intent,CREATE_PDF);
    }
    private void writePdf(Uri destination) {
        PdfDocument pdf=new PdfDocument();
        try {
            Paint titlePaint=new Paint(Paint.ANTI_ALIAS_FLAG);
            titlePaint.setTypeface(Typeface.create("sans-serif-medium",Typeface.BOLD)); titlePaint.setTextSize(42);
            Paint bodyPaint=new Paint(Paint.ANTI_ALIAS_FLAG);
            bodyPaint.setTypeface(Typeface.create("sans-serif",Typeface.NORMAL)); bodyPaint.setTextSize(25);
            Paint footerPaint=new Paint(Paint.ANTI_ALIAS_FLAG); footerPaint.setColor(Color.GRAY); footerPaint.setTextSize(16);
            Paint accent=new Paint(Paint.ANTI_ALIAS_FLAG); accent.setColor(Color.rgb(49,87,213));
            for(int i=0;i<slides.size();i++) {
                PdfDocument.Page page=pdf.startPage(new PdfDocument.PageInfo.Builder(1280,720,i+1).create());
                android.graphics.Canvas pageCanvas=page.getCanvas();
                pageCanvas.drawColor(slides.get(i).backgroundColor);
                pageCanvas.drawRect(0,0,1280,14,accent);
                Slide slide=slides.get(i);
                titlePaint.setColor(slide.titleColor);
                titlePaint.setTypeface(Typeface.create("sans-serif-medium",slide.titleBold?Typeface.BOLD:Typeface.NORMAL));
                titlePaint.setTextSize(42f*slide.titleScale/100f);
                bodyPaint.setColor(slide.bodyColor);
                bodyPaint.setTypeface(Typeface.create("sans-serif",(slide.bodyBold?Typeface.BOLD:0)|(slide.bodyItalic?Typeface.ITALIC:0)));
                bodyPaint.setTextSize(25f*slide.bodyScale/100f);
                String heading=slide.title==null||slide.title.trim().isEmpty()?"Untitled slide":slide.title;
                titlePaint.setTextAlign(paintAlign(slide.titleAlignment));
                float titleX=alignmentX(slide.titleAlignment,82,1198);
                drawPdfWrapped(pageCanvas,heading,titleX,slide.layoutMode==2?300:125,1110,titlePaint,58);
                titlePaint.setTextAlign(Paint.Align.LEFT);
                float y=slide.layoutMode==2?390:220;
                if(slide.layoutMode==3) {
                    int split=(slide.paragraphs.size()+1)/2;
                    float leftY=y,rightY=y;
                    for(int n=0;n<slide.paragraphs.size();n++) {
                        boolean right=n>=split; float left=right?665:95, width=520;
                        bodyPaint.setTextAlign(paintAlign(slide.bodyAlignment));
                        float x=alignmentX(slide.bodyAlignment,left,left+width);
                        if(right) rightY=drawPdfWrapped(pageCanvas,slide.paragraphs.get(n),x,rightY,width,bodyPaint,40)+18;
                        else leftY=drawPdfWrapped(pageCanvas,slide.paragraphs.get(n),x,leftY,width,bodyPaint,40)+18;
                    }
                    y=Math.max(leftY,rightY); bodyPaint.setTextAlign(Paint.Align.LEFT);
                } else if(slide.layoutMode!=1) for(String paragraph:slide.paragraphs) {
                    bodyPaint.setTextAlign(paintAlign(slide.bodyAlignment));
                    float bodyX=alignmentX(slide.bodyAlignment,95,1185);
                    y=drawPdfWrapped(pageCanvas,paragraph,bodyX,y,1080,bodyPaint,40)+24;
                    bodyPaint.setTextAlign(Paint.Align.LEFT);
                    if(y>620) break;
                }
                drawPdfShapes(pageCanvas,slide);
                if(slide.imagePath!=null && !slide.imagePath.isEmpty()) {
                    Bitmap image=BitmapFactory.decodeFile(slide.imagePath);
                    if(image!=null) {
                        android.graphics.RectF imageRect=new android.graphics.RectF(82+slide.imageX*1116,50+slide.imageY*620,82+(slide.imageX+slide.imageWidth)*1116,50+(slide.imageY+slide.imageHeight)*620);
                        pageCanvas.drawBitmap(image,null,imageRect,null); image.recycle();
                    }
                }
                pageCanvas.drawText("PowerPoint Lite",82,680,footerPaint);
                pageCanvas.drawText((i+1)+" / "+slides.size(),1120,680,footerPaint);
                pdf.finishPage(page);
            }
            OutputStream out=getContentResolver().openOutputStream(destination);
            if(out==null) throw new IOException("Unable to open the selected destination.");
            pdf.writeTo(out); out.close();
            toast("PDF exported successfully.");
        } catch(Exception e) {
            toast("PDF export failed: "+e.getMessage());
        } finally {
            pdf.close();
        }
    }
    private void drawPdfShapes(android.graphics.Canvas c,Slide slide) {
        Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        for(SlideShape s:slide.shapes) {
            float x=82+s.x*1116,y=50+s.y*620,w=s.width*1116,h=s.height*620;
            paint.setColor(s.color);paint.setStrokeWidth(5);
            if("textbox".equals(s.type)) {
                paint.setColor(s.textColor); paint.setTextSize(s.textSize);
                paint.setTypeface(Typeface.create("sans-serif",(s.bold?Typeface.BOLD:0)|(s.italic?Typeface.ITALIC:0)));
                float ty=y+paint.getTextSize(); for(String line:(s.text==null?"":s.text).split("\\n")) { drawPdfWrapped(c,line,x+8,ty,w-16,paint,paint.getTextSize()*1.25f); ty+=paint.getTextSize()*1.35f; }
            } else if("table".equals(s.type)){drawPdfTable(c,new android.graphics.RectF(x,y,x+w,y+h),s);}
            else if("chart".equals(s.type)){drawPdfChart(c,new android.graphics.RectF(x,y,x+w,y+h),s);}
            } else if("circle".equals(s.type)){paint.setStyle(Paint.Style.FILL);c.drawOval(new android.graphics.RectF(x,y,x+w,y+h),paint);}
            else if("line".equals(s.type)){paint.setStyle(Paint.Style.STROKE);c.drawLine(x,y+h/2,x+w,y+h/2,paint);}
            else if("arrow".equals(s.type)){paint.setStyle(Paint.Style.STROKE);c.drawLine(x,y+h/2,x+w,y+h/2,paint);c.drawLine(x+w,y+h/2,x+w-24,y+h/2-18,paint);c.drawLine(x+w,y+h/2,x+w-24,y+h/2+18,paint);}
            else {paint.setStyle(Paint.Style.FILL);c.drawRoundRect(new android.graphics.RectF(x,y,x+w,y+h),12,12,paint);}
        }
    }

    private void drawPdfTable(android.graphics.Canvas c,android.graphics.RectF bounds,SlideShape shape) {
        String[] rows=(shape.text==null?"":shape.text).split("\\n",-1);
        int columns=1; for(String row:rows) columns=Math.max(columns,row.split("\\t",-1).length);
        float cellW=bounds.width()/columns,cellH=bounds.height()/Math.max(1,rows.length);
        Paint cellPaint=new Paint(Paint.ANTI_ALIAS_FLAG);
        Paint textPaint=new Paint(Paint.ANTI_ALIAS_FLAG); textPaint.setTextSize(Math.max(11f,Math.min(22f,cellH*.32f)));
        for(int r=0;r<rows.length;r++) {
            String[] cells=rows[r].split("\\t",-1);
            for(int col=0;col<columns;col++) {
                android.graphics.RectF cell=new android.graphics.RectF(bounds.left+col*cellW,bounds.top+r*cellH,bounds.left+(col+1)*cellW,bounds.top+(r+1)*cellH);
                cellPaint.setColor(r==0?shape.color:Color.WHITE); c.drawRect(cell,cellPaint);
                cellPaint.setColor(Color.GRAY); cellPaint.setStyle(Paint.Style.STROKE); cellPaint.setStrokeWidth(1.2f); c.drawRect(cell,cellPaint); cellPaint.setStyle(Paint.Style.FILL);
                textPaint.setColor(r==0?Color.WHITE:shape.textColor);
                String value=col<cells.length?cells[col]:"";
                while(value.length()>1 && textPaint.measureText(value)>cellW-10) value=value.substring(0,value.length()-1);
                if(col<cells.length && !value.equals(cells[col])) value=value+"…";
                c.drawText(value,cell.left+5,cell.centerY()+(textPaint.getTextSize()*.34f),textPaint);
            }
        }
    }
    private void drawPdfChart(android.graphics.Canvas c,android.graphics.RectF bounds,SlideShape shape) {
        List<String> labels=new ArrayList<>(); List<Float> values=new ArrayList<>(); float max=0;
        for(String line:(shape.text==null?"":shape.text).split("\\n")) {
            String[] pair=line.split("\\t",2); if(pair.length<2) pair=line.split(",",2);
            if(pair.length<2) continue;
            try { float value=Float.parseFloat(pair[1].trim()); labels.add(pair[0].trim()); values.add(value); max=Math.max(max,value); } catch(Exception ignored) { }
        }
        if(values.isEmpty()) return; max=Math.max(1,max);
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG); float left=bounds.left+bounds.width()*.08f,right=bounds.right-bounds.width()*.04f;
        float top=bounds.top+bounds.height()*.12f,base=bounds.top+bounds.height()*.78f;
        p.setColor(Color.GRAY);p.setStrokeWidth(2);c.drawLine(left,top,left,base,p);c.drawLine(left,base,right,base,p);
        float slot=(right-left)/values.size(),barW=slot*.58f;
        for(int i=0;i<values.size();i++) {
            float barH=(base-top)*Math.max(0,values.get(i))/max,cx=left+slot*(i+.5f);
            p.setColor(shape.color);c.drawRoundRect(new android.graphics.RectF(cx-barW/2,base-barH,cx+barW/2,base),5,5,p);
            p.setColor(shape.textColor);p.setTextAlign(Paint.Align.CENTER);p.setTextSize(Math.max(10f,Math.min(18f,bounds.height()*.10f)));
            c.drawText(String.valueOf(values.get(i)),cx,Math.max(top+p.getTextSize(),base-barH-5),p);
            String label=labels.get(i);while(label.length()>9)label=label.substring(0,label.length()-1);if(label.length()<labels.get(i).length())label=label+"…";
            c.drawText(label,cx,base+p.getTextSize()*1.35f,p);
        }
    }

    private Paint.Align paintAlign(int a) { return a==1?Paint.Align.CENTER:a==2?Paint.Align.RIGHT:Paint.Align.LEFT; }
    private float alignmentX(int a,float l,float r) { return a==1?(l+r)/2f:a==2?r:l; }

    private float drawPdfWrapped(android.graphics.Canvas pageCanvas,String text,float x,float y,float width,Paint paint,float lineHeight) {
        if(text==null) return y;
        StringBuilder line=new StringBuilder();
        for(String word:text.split("\\s+")) {
            String candidate=line.length()==0?word:line+" "+word;
            if(paint.measureText(candidate)>width&&line.length()>0) {
                pageCanvas.drawText(line.toString(),x,y,paint); y+=lineHeight; line.setLength(0); line.append(word);
            } else { if(line.length()>0) line.append(' '); line.append(word); }
        }
        if(line.length()>0) { pageCanvas.drawText(line.toString(),x,y,paint); y+=lineHeight; }
        return y;
    }


    private void createPptx() {
        Intent intent=new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/vnd.openxmlformats-officedocument.presentationml.presentation");
        intent.putExtra(Intent.EXTRA_TITLE,"PowerPoint-Lite-Presentation.pptx");
        startActivityForResult(intent,CREATE_PPTX);
    }
    private void writePptx(Uri destination) {
        try {
            OutputStream out=getContentResolver().openOutputStream(destination);
            if(out==null) throw new IOException("Unable to open the selected destination.");
            PptxWriter.write(out,slides);
            out.close();
            toast("Editable PPTX exported. Text and slide order are included.");
        } catch(Exception e) {
            toast("PPTX export failed: "+e.getMessage());
        }
    }




    private void addTextBox() {
        SlideShape box=new SlideShape("textbox",0xFF3157D5,.22f,.35f,.52f,.22f);
        box.text="Edit this text"; box.textColor=0xFF172033; box.textSize=30;
        slides.get(current).shapes.add(box); refresh(); autoSave(); toast("Text box added. Select it and tap Edit object.");
    }
    private void addTable() {
        SlideShape table=new SlideShape("table",0xFF3157D5,.13f,.27f,.72f,.43f);
        table.textColor=Color.WHITE;
        table.text="Heading 1\tHeading 2\tHeading 3\nItem A\tValue A\tNotes\nItem B\tValue B\tNotes";
        slides.get(current).shapes.add(table); refresh(); autoSave();
        toast("Table added. Select it and use Edit object to change its cells.");
    }
    private void addChart() {
        SlideShape chart=new SlideShape("chart",0xFF3157D5,.13f,.22f,.74f,.56f);
        chart.text="Apples\\t12\\nBananas\\t8\\nOranges\\t15";
        slides.get(current).shapes.add(chart); refresh(); autoSave();
        toast("Bar chart added. Select it and use Edit object to change its data.");
    }
    private void editStructuredObject(SlideShape sh) {
        boolean table="table".equals(sh.type);
        EditText editor=new EditText(this); editor.setMinLines(5); editor.setGravity(Gravity.TOP);
        editor.setText(table?(sh.text==null?"":sh.text.replace("\t"," | ")):(sh.text==null?"":sh.text.replace("\t",", ")));
        editor.setHint(table?"One row per line; separate cells with |":"One category and number per line, e.g. Books, 12");
        new AlertDialog.Builder(this).setTitle(table?"Edit table cells":"Edit chart data")
            .setMessage(table?"Use | between columns and a new line for each row.":"Enter one category and numeric value per line.")
            .setView(editor).setNegativeButton("Cancel",null).setPositiveButton("Save",(d,n)->{
                String raw=editor.getText().toString(); StringBuilder normalized=new StringBuilder();
                for(String line:raw.split("\n")) {
                    if(line.trim().isEmpty()) continue;
                    String[] cells=table?line.split("\\|",-1):line.split("[,|\t]",2);
                    if(table) {
                        for(int i=0;i<cells.length;i++){if(i>0)normalized.append('\t');normalized.append(cells[i].trim());}
                    } else {
                        if(cells.length<2) continue;
                        try { Float.parseFloat(cells[1].trim()); }
                        catch(Exception invalid) { continue; }
                        normalized.append(cells[0].trim()).append('\t').append(cells[1].trim());
                    }
                    normalized.append('\n');
                }
                if(normalized.length()==0){toast(table?"Enter at least one table row.":"Enter valid category and numeric value pairs.");return;}
                sh.text=normalized.toString().trim(); refresh(); autoSave(); toast(table?"Table updated.":"Chart updated.");
            }).show();
    }

    private void editSelectedObject() {
        int index=canvas.getSelectedShapeIndex();
        if(index<0 || index>=slides.get(current).shapes.size()) { toast("Select an object first."); return; }
        SlideShape sh=slides.get(current).shapes.get(index);
        if("table".equals(sh.type)||"chart".equals(sh.type)) { editStructuredObject(sh); return; }
        if(!"textbox".equals(sh.type)) {
            String[] colors={"Blue","Red","Green","Orange","Black","White"};
            int[] values={0xFF3157D5,0xFFE53935,0xFF16834A,0xFFEF8B22,Color.BLACK,Color.WHITE};
            new AlertDialog.Builder(this).setTitle("Object colour").setItems(colors,(d,n)->{sh.color=values[n];refresh();autoSave();}).show();
            return;
        }
        EditText text=new EditText(this); text.setMinLines(3); text.setGravity(Gravity.TOP); text.setText(sh.text);
        new AlertDialog.Builder(this).setTitle("Edit text box").setView(text).setNegativeButton("Cancel",null)
            .setNeutralButton("Text style",(d,n)->{
                String[] styles={"Regular","Bold","Italic","Bold italic","Blue","Red","Green","Black"};
                new AlertDialog.Builder(this).setTitle("Text style").setItems(styles,(dd,k)->{
                    if(k<4){sh.bold=(k==1||k==3);sh.italic=(k==2||k==3);}
                    else sh.textColor=new int[]{0xFF3157D5,0xFFE53935,0xFF16834A,Color.BLACK}[k-4];
                    refresh();autoSave();
                }).show();
            }).setPositiveButton("Save",(d,n)->{sh.text=text.getText().toString();refresh();autoSave();}).show();
    }
    private void duplicateSelectedObject() {
        int index=canvas.getSelectedShapeIndex();
        if(index<0 || index>=slides.get(current).shapes.size()){toast("Select an object first.");return;}
        SlideShape copy=slides.get(current).shapes.get(index).copy();
        copy.x=Math.min(.78f,copy.x+.035f); copy.y=Math.min(.78f,copy.y+.035f);
        slides.get(current).shapes.add(index+1,copy); refresh(); autoSave(); toast("Object duplicated.");
    }
    private void moveSelectedObject(boolean forward) {
        List<SlideShape> objects=slides.get(current).shapes;
        int index=canvas.getSelectedShapeIndex(), target=forward?index+1:index-1;
        if(index<0 || index>=objects.size()){toast("Select an object first.");return;}
        if(target<0 || target>=objects.size()){toast("Object is already at that layer.");return;}
        Collections.swap(objects,index,target); refresh(); autoSave();
    }
    private void editSpeakerNotes() {
        Slide s=slides.get(current); EditText notes=new EditText(this);
        notes.setMinLines(5); notes.setGravity(Gravity.TOP); notes.setHint("Private notes for the presenter"); notes.setText(s.speakerNotes);
        new AlertDialog.Builder(this).setTitle("Speaker notes — slide "+(current+1)).setView(notes)
            .setNegativeButton("Cancel",null).setPositiveButton("Save",(d,n)->{s.speakerNotes=notes.getText().toString();autoSave();toast("Speaker notes saved on this device.");}).show();
    }

    private void addShape() {
        String[] types={"Rectangle","Circle","Arrow","Line"};
        new AlertDialog.Builder(this).setTitle("Add editable shape").setItems(types,(d,n)->{
            String[] colors={"Blue","Red","Green","Orange","Black","White"};
            int[] values={0xFF3157D5,0xFFE53935,0xFF16834A,0xFFEF8B22,Color.BLACK,Color.WHITE};
            new AlertDialog.Builder(this).setTitle("Shape colour").setItems(colors,(dialog,k)->{
                String type=new String[]{"rectangle","circle","arrow","line"}[n];
                float h=("line".equals(type)||"arrow".equals(type))?.05f:.22f;
                slides.get(current).shapes.add(new SlideShape(type,values[k],.57f,.35f,.23f,h));
                refresh();autoSave();toast(types[n]+" added.");
            }).show();
        }).show();
    }

    private void deleteSelectedShape() {
        if(canvas.deleteSelectedShape()) toast("Selected shape deleted.");
        else toast("Select a shape first. Switch to Normal mode, then tap a shape.");
    }

    private void chooseLayout() {
        String[] layouts={"Title and content","Title only","Centered title and content","Two columns"};
        new AlertDialog.Builder(this).setTitle("Slide layout").setItems(layouts,(d,n)->{
            Slide s=slides.get(current); s.layoutMode=n;
            if(n==2) { s.titleAlignment=1; s.bodyAlignment=1; }
            if(n==3) { s.titleAlignment=0; s.bodyAlignment=0; }
            refresh(); autoSave(); toast("Slide layout updated.");
        }).show();
    }
    private void chooseAlignment() {
        String[] targets={"Title alignment","Body text alignment"};
        new AlertDialog.Builder(this).setTitle("Choose text to align").setItems(targets,(d,target)->{
            String[] choices={"Left","Centre","Right"};
            int selected=target==0?slides.get(current).titleAlignment:slides.get(current).bodyAlignment;
            new AlertDialog.Builder(this).setTitle(target).setSingleChoiceItems(choices,selected,(dialog,which)->{
                Slide s=slides.get(current);
                if(target==0) s.titleAlignment=which; else s.bodyAlignment=which;
                dialog.dismiss(); refresh(); autoSave(); toast(targets[target]+" updated.");
            }).setNegativeButton("Cancel",null).show();
        }).show();
    }

    private void chooseTypography() {
        String[] options={"Title size: Small","Title size: Medium","Title size: Large","Title size: Extra large",
            "Body size: Small","Body size: Medium","Body size: Large","Body size: Extra large",
            "Toggle bold title","Toggle bold body","Toggle italic body"};
        new AlertDialog.Builder(this).setTitle("Text formatting").setItems(options,(d,n)->{
            Slide s=slides.get(current);
            if(n<4) s.titleScale=new int[]{80,100,120,140}[n];
            else if(n<8) s.bodyScale=new int[]{80,100,120,140}[n-4];
            else if(n==8) s.titleBold=!s.titleBold;
            else if(n==9) s.bodyBold=!s.bodyBold;
            else s.bodyItalic=!s.bodyItalic;
            refresh(); autoSave(); toast("Text formatting updated.");
        }).show();
    }

    private void chooseBackground() {
        String[] names={"White","Soft blue","Warm cream","Light grey","Midnight navy","Charcoal","Pale green"};
        int[] colors={Color.WHITE,0xFFEAF2FF,0xFFFFF4DF,0xFFF1F5F9,0xFF172033,0xFF263238,0xFFE8F5E9};
        new AlertDialog.Builder(this).setTitle("Slide background").setItems(names,(d,n)->{
            slides.get(current).backgroundColor=colors[n]; refresh(); autoSave(); toast("Slide background updated.");
        }).show();
    }
    private void chooseTextColor() {
        String[] names={"Classic dark","Navy blue","Deep green","Burgundy","White"};
        int[] colors={0xFF192641,0xFF1D4ED8,0xFF166534,0xFF9F1239,Color.WHITE};
        new AlertDialog.Builder(this).setTitle("Slide text colour").setItems(names,(d,n)->{
            Slide s=slides.get(current); s.titleColor=colors[n];
            s.bodyColor=colors[n]==Color.WHITE?0xFFE2E8F0:colors[n];
            refresh(); autoSave(); toast("Text colour updated.");
        }).show();
    }

    private void moveSlideUp() {
        if(current<=0) { toast("This slide is already first."); return; }
        Slide selected=slides.remove(current);
        current--;
        slides.add(current,selected);
        refresh();
        autoSave();
        toast("Slide moved up.");
    }

    private void moveSlideDown() {
        if(current>=slides.size()-1) { toast("This slide is already last."); return; }
        Slide selected=slides.remove(current);
        current++;
        slides.add(current,selected);
        refresh();
        autoSave();
        toast("Slide moved down.");
    }

    private void previousSlide() {
        if(current>0) { current--; refresh(); }
    }
    private void nextSlide() {
        if(current<slides.size()-1) { current++; refresh(); }
    }

    private void chooseTimer() {
        String[] choices={"1 minute","3 minutes","5 minutes","10 minutes"};int[] secs={60,180,300,600};
        new AlertDialog.Builder(this).setTitle("Classroom countdown").setItems(choices,(d,n)->{canvas.setTimerSeconds(secs[n]);toast("Timer started.");}).show();
    }
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    private List<Slide> demoSlides() {
        List<Slide> list=new ArrayList<>();
        Slide a=new Slide("Welcome to PowerPoint Lite");a.paragraphs.add("Create and edit presentations offline.");a.paragraphs.add("Add slides, write text, duplicate, delete and save.");list.add(a);
        Slide b=new Slide("Classroom teaching tools");b.paragraphs.add("Use the laser pointer, pen and highlighter.");b.paragraphs.add("Spotlight, magnifier, blackboard and whiteboard are available.");list.add(b);
        Slide c=new Slide("PPTX compatibility");c.paragraphs.add("Import slide text and the first embedded picture on each slide.");c.paragraphs.add("Edit supported text, images and shapes, then export to PPTX or PDF.");list.add(c);
        return list;
    }
}