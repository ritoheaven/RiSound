package com.risound.extension.widgets.widget;

/** Bounds generated ARGB artwork while maintaining its aspect ratio. */
final class WidgetRenderBudget {
    static final int MAX_SIDE=1600, MAX_PIXELS=512*1024, SOURCE_PIXELS=64*1024;
    static long budgetForDisplay(int w,int h) {
        long screen=(long)Math.max(1,w)*Math.max(1,h);
        return Math.max(1,Math.min(MAX_PIXELS,(long)(screen*0.375)));
    }
    static int[] fit(int w,int h,int maxSide,long maxPixels) {
        w=Math.max(1,w); h=Math.max(1,h); maxSide=Math.max(1,maxSide); maxPixels=Math.max(1,maxPixels);
        double scale=Math.min(1d,Math.min(maxSide/(double)Math.max(w,h),Math.sqrt(maxPixels/((double)w*h))));
        int x=Math.max(1,(int)Math.floor(w*scale)), y=Math.max(1,(int)Math.floor(h*scale));
        if((long)x*y>maxPixels){
            if(x>=y)x=(int)Math.max(1,maxPixels/y);else y=(int)Math.max(1,maxPixels/x);
        }
        return new int[]{x,y};
    }
}
