package com.risound.extension.widgets.widget;

/** One running/queued redraw, with one trailing redraw if the desired state changes. */
final class WidgetRenderRequests {
    private long revision;
    private boolean queued;
    synchronized boolean request(){revision++;if(queued)return false;queued=true;return true;}
    synchronized long revision(){return revision;}
    synchronized boolean current(long r){return revision==r;}
    synchronized boolean finish(long r){if(revision!=r)return true;queued=false;return false;}
    synchronized void rejected(){queued=false;}
}
