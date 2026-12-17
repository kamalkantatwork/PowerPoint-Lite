package com.powerpointlite;
public class SlideShape {
    public String type;
    public int color, textColor=0xFF172033, textSize=26;
    public float x,y,width,height;
    public String text="";
    public boolean bold=false, italic=false;
    public SlideShape(String type,int color,float x,float y,float width,float height) {
        this.type=type; this.color=color; this.x=x; this.y=y; this.width=width; this.height=height;
    }
    public SlideShape copy() {
        SlideShape s=new SlideShape(type,color,x,y,width,height);
        s.text=text; s.textColor=textColor; s.textSize=textSize; s.bold=bold; s.italic=italic;
        return s;
    }
}
