package com.powerpointlite;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

public class SlideView extends View {
    public interface OnShapeChangedListener { void onShapeChanged(); }
    public interface OnImageChangedListener { void onImageChanged(); }
    public interface OnNavigationListener { void onPrevious(); void onNext(); }
    private OnShapeChangedListener shapeChangedListener;
    private OnImageChangedListener imageChangedListener;
    private OnNavigationListener navigationListener;
    private boolean presentationMode=false;
    private float gestureDownX,gestureDownY;
    private boolean movingImage=false, resizingImage=false;
    private int selectedShapeIndex=-1;
    private boolean resizingShape=false, movingShape=false;
    private float downX,downY,originalX,originalY,originalW,originalH;
    public enum Tool { NONE, IMAGE, LASER, PEN, HIGHLIGHTER, SPOTLIGHT, MAGNIFIER, BLACKBOARD, WHITEBOARD }
    private final Paint p = new Paint(3);
    private final List<Path> ink = new ArrayList<>();
    private final List<Integer> inkColors = new ArrayList<>();
    private final List<Float> inkWidths = new ArrayList<>();
    private Slide slide = new Slide("Welcome to PowerPoint Lite");
    private Bitmap slideImage;
    private Tool tool = Tool.NONE;
    private float pointerX = -100, pointerY = -100;
    private boolean pointerVisible = false;
    private int slideNumber = 1, slideCount = 1;
    private long timerEnd = 0;
    private String timerText = "";
    private boolean reveal = false;
    private boolean darkMode = false;

    public SlideView(Context context) { super(context); setLayerType(View.LAYER_TYPE_SOFTWARE, null); }
    public void setDarkMode(boolean enabled) { darkMode = enabled; invalidate(); }

    public void setSlide(Slide s, int number, int count) {
        slide = s; slideNumber = number; slideCount = count; selectedShapeIndex=-1; movingShape=false; resizingShape=false;
        if(slideImage!=null && !slideImage.isRecycled()) slideImage.recycle();
        slideImage=null;
        if(s.imagePath!=null && !s.imagePath.isEmpty()) {
            BitmapFactory.Options bounds=new BitmapFactory.Options(); bounds.inJustDecodeBounds=true;
            BitmapFactory.decodeFile(s.imagePath,bounds);
            if(bounds.outWidth>0 && bounds.outHeight>0) {
                int sample=1;
                while(bounds.outWidth/sample>1800 || bounds.outHeight/sample>1200) sample*=2;
                BitmapFactory.Options options=new BitmapFactory.Options(); options.inSampleSize=sample;
                slideImage=BitmapFactory.decodeFile(s.imagePath,options);
            }
        }
        ink.clear(); inkColors.clear(); inkWidths.clear(); invalidate();
    }
    public void setTool(Tool t) { tool = t; invalidate(); }
    public void setOnShapeChangedListener(OnShapeChangedListener listener) { shapeChangedListener=listener; }
    public void setOnImageChangedListener(OnImageChangedListener listener) { imageChangedListener=listener; }
    public void setOnNavigationListener(OnNavigationListener listener) { navigationListener=listener; }
    public void setPresentationMode(boolean enabled) { presentationMode=enabled; invalidate(); }
    public int getSelectedShapeIndex() { return selectedShapeIndex; }
    public boolean deleteSelectedShape() {
        if(selectedShapeIndex<0 || selectedShapeIndex>=slide.shapes.size()) return false;
        slide.shapes.remove(selectedShapeIndex); selectedShapeIndex=-1;
        invalidate(); if(shapeChangedListener!=null) shapeChangedListener.onShapeChanged();
        return true;
    }
    public Tool getTool() { return tool; }
    public void clearInk() { ink.clear(); inkColors.clear(); inkWidths.clear(); invalidate(); }
    public void setTimerSeconds(int seconds) {
        timerEnd = System.currentTimeMillis() + seconds * 1000L;
        postInvalidate();
    }
    public void toggleReveal() { reveal = !reveal; invalidate(); }

    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        float w=getWidth(), h=getHeight();
        c.drawColor(darkMode?Color.rgb(17,24,39):Color.rgb(242,245,250));
        RectF card = new RectF(w*.035f,h*.045f,w*.965f,h*.955f);
        p.setColor(slide.backgroundColor); p.setStyle(Paint.Style.FILL); c.drawRoundRect(card,22,22,p);
        drawSlideShapes(c,card);
        if (tool == Tool.BLACKBOARD) { c.drawColor(Color.rgb(22,48,39)); drawBoardLabel(c,w,h,"Blackboard"); drawInk(c); return; }
        if (tool == Tool.WHITEBOARD) { c.drawColor(Color.WHITE); drawBoardLabel(c,w,h,"Whiteboard"); drawInk(c); return; }

        float left=w*.09f, top=h*.15f, maxW=w*.82f;
        p.setColor(slide.titleColor); p.setTypeface(android.graphics.Typeface.create("sans-serif-medium",0));
        if(slide.layoutMode==2) top=h*.38f;
        p.setTextAlign(slide.titleAlignment==1?Paint.Align.CENTER:slide.titleAlignment==2?Paint.Align.RIGHT:Paint.Align.LEFT);
        left=slide.titleAlignment==1?w*.5f:slide.titleAlignment==2?w*.91f:left;
        p.setTextSize(Math.max(22,h*.075f)*slide.titleScale/100f); p.setTypeface(android.graphics.Typeface.create("sans-serif",slide.titleBold?android.graphics.Typeface.BOLD:android.graphics.Typeface.NORMAL)); p.setStyle(Paint.Style.FILL);
        drawWrapped(c, slide.title == null ? "Untitled slide" : slide.title, left, top, maxW, p);
        float y=top+Math.max(38,h*.11f);
        if(slide.layoutMode==2) y+=h*.04f;
        p.setTextAlign(slide.bodyAlignment==1?Paint.Align.CENTER:slide.bodyAlignment==2?Paint.Align.RIGHT:Paint.Align.LEFT);
        left=slide.bodyAlignment==1?w*.5f:slide.bodyAlignment==2?w*.91f:w*.09f;
        p.setTypeface(android.graphics.Typeface.create("sans-serif",0));
        p.setTextSize(Math.max(16,h*.042f)*slide.bodyScale/100f); p.setTypeface(android.graphics.Typeface.create("sans-serif", (slide.bodyBold?android.graphics.Typeface.BOLD:0) | (slide.bodyItalic?android.graphics.Typeface.ITALIC:0))); p.setColor(slide.bodyColor);
        if (!reveal && slide.layoutMode==3) {
            int split=(slide.paragraphs.size()+1)/2; float leftY=y,rightY=y,columnW=w*.36f;
            for(int i=0;i<slide.paragraphs.size();i++) {
                boolean right=i>=split; float columnLeft=right?w*.53f:w*.09f;
                p.setTextAlign(slide.bodyAlignment==1?Paint.Align.CENTER:slide.bodyAlignment==2?Paint.Align.RIGHT:Paint.Align.LEFT);
                float anchor=slide.bodyAlignment==1?columnLeft+columnW/2:slide.bodyAlignment==2?columnLeft+columnW:columnLeft;
                if(right) rightY=drawWrapped(c,"•  "+slide.paragraphs.get(i),anchor,rightY,columnW,p)+Math.max(10,h*.025f);
                else leftY=drawWrapped(c,"•  "+slide.paragraphs.get(i),anchor,leftY,columnW,p)+Math.max(10,h*.025f);
            }
            y=Math.max(leftY,rightY);
        } else if (!reveal && slide.layoutMode!=1) {
            for (String line : slide.paragraphs) {
                y=drawWrapped(c, "•  "+line, left, y, maxW, p)+Math.max(12,h*.035f);
                if (y>h*.78f) break;
            }
        } else if(reveal) {
            p.setColor(Color.rgb(96,165,250)); p.setTextSize(Math.max(18,h*.05f));
            c.drawText("Content hidden — tap Reveal to show",left,y,p);
        }
        if(slideImage!=null && !slideImage.isRecycled()) {
            RectF imageRect=imageRect(w,h);
            p.setStyle(Paint.Style.FILL); c.drawBitmap(slideImage,null,imageRect,p);
            if(tool==Tool.IMAGE) {
                p.setColor(Color.rgb(37,99,235)); p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(Math.max(3f,w*.004f)); c.drawRect(imageRect,p);
                p.setStyle(Paint.Style.FILL);
                float handle=Math.max(16f,w*.018f);
                p.setColor(Color.WHITE); c.drawCircle(imageRect.right,imageRect.bottom,handle,p);
                p.setColor(Color.rgb(37,99,235)); p.setStyle(Paint.Style.STROKE);
                c.drawCircle(imageRect.right,imageRect.bottom,handle,p); p.setStyle(Paint.Style.FILL);
            }
        }
        p.setTextAlign(Paint.Align.LEFT);
        drawInk(c);
        p.setColor(darkMode?Color.LTGRAY:Color.GRAY); p.setTextSize(Math.max(11,h*.025f));
        c.drawText(slideNumber+" / "+slideCount,w*.88f,h*.91f,p);

        if (tool==Tool.SPOTLIGHT && pointerVisible) {
            p.setColor(0xCC000000); c.drawRect(0,0,w,h,p);
            p.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.CLEAR));
            c.drawCircle(pointerX,pointerY,Math.min(w,h)*.12f,p);
            p.setXfermode(null);
        } else if (tool==Tool.LASER && pointerVisible) {
            p.setColor(Color.RED); p.setShadowLayer(16,0,0,Color.RED);
            c.drawCircle(pointerX,pointerY,Math.max(7,h*.012f),p); p.clearShadowLayer();
        } else if (tool==Tool.MAGNIFIER && pointerVisible) {
            p.setColor(0x553157D5); p.setStyle(Paint.Style.FILL);
            c.drawCircle(pointerX,pointerY,Math.min(w,h)*.13f,p);
            p.setColor(Color.rgb(49,87,213)); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(4);
            c.drawCircle(pointerX,pointerY,Math.min(w,h)*.13f,p); p.setStyle(Paint.Style.FILL);
        }
        if (timerEnd>0) {
            long remain=Math.max(0,(timerEnd-System.currentTimeMillis())/1000);
            timerText=String.format(java.util.Locale.US,"%02d:%02d",remain/60,remain%60);
            p.setColor(darkMode?Color.rgb(55,65,81):Color.rgb(20,30,50)); p.setTextSize(Math.max(16,h*.04f));
            c.drawRoundRect(new RectF(w*.78f,h*.06f,w*.94f,h*.13f),12,12,p);
            p.setColor(Color.WHITE); c.drawText(timerText,w*.81f,h*.11f,p);
            if (remain>0) postInvalidateDelayed(500);
        }
    }

    private RectF imageRect(float w,float h) {
        RectF card=new RectF(w*.035f,h*.045f,w*.965f,h*.955f);
        return new RectF(card.left+slide.imageX*card.width(),card.top+slide.imageY*card.height(),card.left+(slide.imageX+slide.imageWidth)*card.width(),card.top+(slide.imageY+slide.imageHeight)*card.height());
    }

    private void drawSlideShapes(Canvas c,RectF card) {
        for(int index=0;index<slide.shapes.size();index++) {
            SlideShape s=slide.shapes.get(index);
            float x=card.left+s.x*card.width(), y=card.top+s.y*card.height();
            float rw=s.width*card.width(), rh=s.height*card.height();
            p.setColor(s.color); p.setStrokeWidth(Math.max(3f,card.width()*.006f));
            p.setStyle(("line".equals(s.type)||"arrow".equals(s.type))?Paint.Style.STROKE:Paint.Style.FILL);
            RectF r=new RectF(x,y,x+rw,y+rh);
            if("textbox".equals(s.type)) {
                p.setStyle(Paint.Style.FILL); p.setColor(s.textColor);
                p.setTextSize(Math.max(12f,Math.min(54f,s.textSize*card.width()/900f)));
                p.setTypeface(android.graphics.Typeface.create("sans-serif",(s.bold?android.graphics.Typeface.BOLD:0)|(s.italic?android.graphics.Typeface.ITALIC:0)));
                String[] lines=(s.text==null?"":s.text).split("\\n");
                float baseline=y+p.getTextSize()*1.25f;
                for(String line:lines) { String remaining=line; while(!remaining.isEmpty()) {
                    int cut=remaining.length(); while(cut>1 && p.measureText(remaining.substring(0,cut))>rw) cut--;
                    c.drawText(remaining.substring(0,cut),x+6,baseline,p); baseline+=p.getTextSize()*1.3f; remaining=remaining.substring(cut);
                }}
                p.setColor(s.color); p.setStyle(Paint.Style.STROKE); c.drawRoundRect(r,6,6,p);
            } else if("table".equals(s.type)) drawTable(c,r,s);
            else if("chart".equals(s.type)) drawChart(c,r,s);
            } else if("circle".equals(s.type)) c.drawOval(r,p);
            else if("line".equals(s.type)) c.drawLine(x,y+rh/2,x+rw,y+rh/2,p);
            else if("arrow".equals(s.type)) {
                float ey=y+rh/2, head=Math.max(14f,Math.min(rw*.22f,rh*.65f));
                c.drawLine(x,ey,x+rw,ey,p); c.drawLine(x+rw,ey,x+rw-head,ey-head,p); c.drawLine(x+rw,ey,x+rw-head,ey+head,p);
            } else c.drawRoundRect(r,Math.min(12,rh*.12f),Math.min(12,rh*.12f),p);
            if(index==selectedShapeIndex && tool==Tool.NONE) {
                p.setColor(Color.rgb(37,99,235)); p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(Math.max(2f,card.width()*.004f));
                c.drawRect(r,p); p.setStyle(Paint.Style.FILL);
                float handle=Math.max(12f,card.width()*.014f);
                c.drawCircle(r.right,r.bottom,handle,p);
            }
        }
        p.setStyle(Paint.Style.FILL);
    }
    private void drawTable(Canvas c,RectF bounds,SlideShape shape) {
        String[] rows=(shape.text==null?"":shape.text).split("\\n",-1);
        int columns=1;
        for(String row:rows) columns=Math.max(columns,row.split("\\t",-1).length);
        if(rows.length==0 || columns==0) return;
        float cellW=bounds.width()/columns, cellH=bounds.height()/rows.length;
        for(int r=0;r<rows.length;r++) {
            String[] cells=rows[r].split("\\t",-1);
            for(int col=0;col<columns;col++) {
                RectF cell=new RectF(bounds.left+col*cellW,bounds.top+r*cellH,bounds.left+(col+1)*cellW,bounds.top+(r+1)*cellH);
                p.setStyle(Paint.Style.FILL); p.setColor(r==0?shape.color:Color.WHITE); c.drawRect(cell,p);
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.4f); p.setColor(Color.GRAY); c.drawRect(cell,p);
                p.setStyle(Paint.Style.FILL); p.setColor(r==0?Color.WHITE:shape.textColor);
                p.setTextSize(Math.max(9f,Math.min(18f,cellH*.34f)));
                String value=col<cells.length?cells[col]:"";
                while(value.length()>1 && p.measureText(value)>cellW-10) value=value.substring(0,value.length()-1);
                if(col<cells.length && !value.equals(cells[col])) value=value+"…";
                c.drawText(value,cell.left+5,cell.centerY()+p.getTextSize()*.34f,p);
            }
        }
    }
    private void drawChart(Canvas c,RectF bounds,SlideShape shape) {
        List<String> labels=new ArrayList<>(); List<Float> values=new ArrayList<>(); float max=0;
        for(String line:(shape.text==null?"":shape.text).split("\\n")) {
            String[] pair=line.split("\\t",2);
            if(pair.length<2) pair=line.split(",",2);
            if(pair.length<2) continue;
            try { float value=Float.parseFloat(pair[1].trim()); labels.add(pair[0].trim()); values.add(value); max=Math.max(max,value); }
            catch(Exception ignored) { }
        }
        if(values.isEmpty()) return;
        max=Math.max(1,max);
        float left=bounds.left+bounds.width()*.08f, right=bounds.right-bounds.width()*.04f;
        float top=bounds.top+bounds.height()*.12f, base=bounds.top+bounds.height()*.78f;
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2); p.setColor(Color.GRAY); c.drawLine(left,top,left,base,p); c.drawLine(left,base,right,base,p);
        float slot=(right-left)/values.size(), barW=slot*.58f;
        for(int i=0;i<values.size();i++) {
            float barH=(base-top)*Math.max(0,values.get(i))/max;
            float cx=left+slot*(i+.5f);
            p.setStyle(Paint.Style.FILL); p.setColor(shape.color);
            c.drawRoundRect(new RectF(cx-barW/2,base-barH,cx+barW/2,base),5,5,p);
            p.setColor(shape.textColor); p.setTextSize(Math.max(9f,Math.min(15f,bounds.height()*.10f))); p.setTextAlign(Paint.Align.CENTER);
            c.drawText(String.valueOf(values.get(i)),cx,Math.max(top+p.getTextSize(),base-barH-5),p);
            String label=labels.get(i); while(label.length()>9) label=label.substring(0,label.length()-1);
            if(label.length()<labels.get(i).length()) label=label+"…";
            c.drawText(label,cx,base+p.getTextSize()*1.35f,p);
        }
        p.setTextAlign(Paint.Align.LEFT); p.setStyle(Paint.Style.FILL);
    }

    private void drawBoardLabel(Canvas c,float w,float h,String label) {
        p.setColor(tool==Tool.BLACKBOARD?Color.WHITE:Color.DKGRAY); p.setTextSize(24);
        c.drawText(label+" — draw with your finger",w*.05f,h*.08f,p);
    }
    private float drawWrapped(Canvas c,String text,float x,float y,float width,Paint paint) {
        if (text==null) return y;
        String[] words=text.split("\\s+"); String line="";
        float lineHeight=paint.getTextSize()*1.35f;
        for(String word:words) {
            String test=line.isEmpty()?word:line+" "+word;
            if(paint.measureText(test)>width && !line.isEmpty()) { c.drawText(line,x,y,paint); y+=lineHeight; line=word; }
            else line=test;
        }
        if(!line.isEmpty()){c.drawText(line,x,y,paint); y+=lineHeight;}
        return y;
    }
    private void drawInk(Canvas c) {
        for(int i=0;i<ink.size();i++){p.setColor(inkColors.get(i));p.setStrokeWidth(inkWidths.get(i));p.setStyle(Paint.Style.STROKE);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);c.drawPath(ink.get(i),p);}
        p.setStyle(Paint.Style.FILL);
    }
    @Override public boolean onTouchEvent(MotionEvent e) {
        float x=e.getX(),y=e.getY();
        if(presentationMode && tool==Tool.NONE) {
            if(e.getActionMasked()==MotionEvent.ACTION_DOWN) {
                gestureDownX=x; gestureDownY=y; return true;
            }
            if(e.getActionMasked()==MotionEvent.ACTION_UP) {
                float dx=x-gestureDownX, dy=y-gestureDownY;
                if(Math.abs(dx)>Math.max(55f,getWidth()*.08f) && Math.abs(dx)>Math.abs(dy)*1.2f) {
                    if(navigationListener!=null) { if(dx<0) navigationListener.onNext(); else navigationListener.onPrevious(); }
                } else if(Math.abs(dx)<getWidth()*.08f && Math.abs(dy)<getHeight()*.08f) {
                    if(navigationListener!=null) {
                        if(x<getWidth()*.28f) navigationListener.onPrevious();
                        else if(x>getWidth()*.72f) navigationListener.onNext();
                    }
                }
                return true;
            }
            return true;
        }
        if(tool==Tool.LASER||tool==Tool.SPOTLIGHT||tool==Tool.MAGNIFIER) {
            pointerX=x;pointerY=y;pointerVisible=e.getAction()!=MotionEvent.ACTION_UP; invalidate(); return true;
        }
        if(tool==Tool.IMAGE) return handleImageTouch(e,x,y);
        if(tool==Tool.NONE) return handleShapeTouch(e,x,y);
        if(tool==Tool.PEN||tool==Tool.HIGHLIGHTER||tool==Tool.BLACKBOARD||tool==Tool.WHITEBOARD) {
            if(e.getAction()==MotionEvent.ACTION_DOWN) {
                Path path=new Path();path.moveTo(x,y);ink.add(path);
                inkColors.add(tool==Tool.HIGHLIGHTER?0x66FFD54F:(tool==Tool.BLACKBOARD?Color.WHITE:Color.rgb(220,45,55)));
                inkWidths.add(tool==Tool.HIGHLIGHTER?24f:5f); invalidate(); return true;
            } else if(e.getAction()==MotionEvent.ACTION_MOVE && !ink.isEmpty()) {
                ink.get(ink.size()-1).lineTo(x,y); invalidate(); return true;
            } else if(e.getAction()==MotionEvent.ACTION_UP) return true;
        }
        return true;
    }

    private boolean handleImageTouch(MotionEvent e,float x,float y) {
        if(slideImage==null || slideImage.isRecycled()) return true;
        float w=getWidth(),h=getHeight();
        RectF card=new RectF(w*.035f,h*.045f,w*.965f,h*.955f), r=imageRect(w,h);
        int action=e.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN) {
            float handle=Math.max(24f,w*.03f);
            if(!r.contains(x,y)) return true;
            resizingImage=x>=r.right-handle*1.5f && y>=r.bottom-handle*1.5f;
            movingImage=!resizingImage;
            downX=x; downY=y; originalX=slide.imageX; originalY=slide.imageY;
            originalW=slide.imageWidth; originalH=slide.imageHeight;
            invalidate(); return true;
        }
        if(action==MotionEvent.ACTION_MOVE && (movingImage||resizingImage)) {
            float dx=(x-downX)/card.width(), dy=(y-downY)/card.height();
            if(resizingImage) {
                slide.imageWidth=Math.max(.06f,Math.min(1f-originalX,originalW+dx));
                slide.imageHeight=Math.max(.06f,Math.min(1f-originalY,originalH+dy));
            } else {
                slide.imageX=Math.max(0,Math.min(1f-slide.imageWidth,originalX+dx));
                slide.imageY=Math.max(0,Math.min(1f-slide.imageHeight,originalY+dy));
            }
            invalidate(); return true;
        }
        if(action==MotionEvent.ACTION_UP || action==MotionEvent.ACTION_CANCEL) {
            boolean changed=movingImage||resizingImage;
            movingImage=false; resizingImage=false;
            if(changed && imageChangedListener!=null) imageChangedListener.onImageChanged();
            invalidate(); return true;
        }
        return true;
    }

    private boolean handleShapeTouch(MotionEvent e,float x,float y) {
        float w=getWidth(),h=getHeight();
        RectF card=new RectF(w*.035f,h*.045f,w*.965f,h*.955f);
        int action=e.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN) {
            selectedShapeIndex=-1; resizingShape=false; movingShape=false;
            for(int i=slide.shapes.size()-1;i>=0;i--) {
                SlideShape sh=slide.shapes.get(i);
                float sx=card.left+sh.x*card.width(), sy=card.top+sh.y*card.height();
                float sw=sh.width*card.width(), shh=sh.height*card.height();
                float pad=Math.max(16f,Math.min(w,h)*.025f);
                if(x>=sx-pad && x<=sx+sw+pad && y>=sy-pad && y<=sy+shh+pad) {
                    selectedShapeIndex=i;
                    float handle=Math.max(18f,card.width()*.025f);
                    resizingShape=x>=sx+sw-handle*1.5f && y>=sy+shh-handle*1.5f;
                    movingShape=!resizingShape;
                    SlideShape chosen=slide.shapes.get(i);
                    downX=x; downY=y; originalX=chosen.x; originalY=chosen.y;
                    originalW=chosen.width; originalH=chosen.height;
                    invalidate(); return true;
                }
            }
            invalidate(); return true;
        }
        if(action==MotionEvent.ACTION_MOVE && selectedShapeIndex>=0 &&
                (movingShape||resizingShape)) {
            SlideShape sh=slide.shapes.get(selectedShapeIndex);
            float dx=(x-downX)/card.width(), dy=(y-downY)/card.height();
            if(resizingShape) {
                sh.width=Math.max(.035f,Math.min(1f-originalX,originalW+dx));
                sh.height=Math.max(.035f,Math.min(1f-originalY,originalH+dy));
            } else {
                sh.x=Math.max(0,Math.min(1f-sh.width,originalX+dx));
                sh.y=Math.max(0,Math.min(1f-sh.height,originalY+dy));
            }
            invalidate(); return true;
        }
        if(action==MotionEvent.ACTION_UP || action==MotionEvent.ACTION_CANCEL) {
            boolean changed=movingShape||resizingShape;
            movingShape=false; resizingShape=false;
            if(changed && shapeChangedListener!=null) shapeChangedListener.onShapeChanged();
            invalidate(); return true;
        }
        return true;
    }
}
