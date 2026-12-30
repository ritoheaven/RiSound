package com.risound.extension.widgets.widget;

import org.junit.Test;
import static org.junit.Assert.*;

public class WidgetRenderBudgetTest {
    @Test public void fitPreservesCommonAndWide(){
        int[] normal=WidgetRenderBudget.fit(600,400,1600,512*1024);
        assertEquals(600,normal[0]);assertEquals(400,normal[1]);
        int[] a=WidgetRenderBudget.fit(4000,2000,1600,512*1024);
        assertTrue(a[0]<=1600&&a[1]<=1600&&(long)a[0]*a[1]<=512*1024);
        assertTrue(Math.abs(a[0]-2*a[1])<=2);
    }
    @Test public void extremeInputsBounded(){
        for(int[] input:new int[][]{{Integer.MAX_VALUE,Integer.MAX_VALUE},{Integer.MAX_VALUE,1},{1,Integer.MAX_VALUE},{0,0},{-1,200}}){
            int[] a=WidgetRenderBudget.fit(input[0],input[1],1600,512*1024);
            assertTrue(a[0]>=1&&a[1]>=1&&a[0]<=1600&&a[1]<=1600&&(long)a[0]*a[1]<=512*1024);
        }
        int[] a=WidgetRenderBudget.fit(Integer.MAX_VALUE,1,1600,1);
        assertEquals(1,a[0]);assertEquals(1,a[1]);
        assertEquals(345600L,WidgetRenderBudget.budgetForDisplay(720,1280));
        assertEquals(512*1024L,WidgetRenderBudget.budgetForDisplay(Integer.MAX_VALUE,Integer.MAX_VALUE));
    }
    @Test public void queueLatestOnly(){
        WidgetRenderRequests q=new WidgetRenderRequests();
        assertTrue(q.request());long old=q.revision();
        for(int i=0;i<100;i++)assertFalse(q.request());
        assertFalse(q.current(old));assertTrue(q.finish(old));
        long now=q.revision();assertTrue(q.current(now));assertFalse(q.finish(now));
        assertTrue(q.request());assertFalse(q.current(now));
    }
}
