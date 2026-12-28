package org.gomasters.mobile;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ScrollView;

/**
 * Board with its controls. Upright windows stack header, board and controls. Wide windows give the board
 * the full height and move the rest to a side panel. Rotation only lays the same views out again.
 */
final class BoardFrame extends ViewGroup {
    interface Listener {void changed(boolean wide);}

    private final View header,board,controls;
    private final float share;
    private Listener listener;
    private Boolean wide;
    private int least=264,most=340;
    private float part=.36f;

    BoardFrame(Context context,View header,View board,View controls) {this(context,header,board,controls,0);}

    /** A positive share fixes the fraction of an upright window taken by the controls. */
    BoardFrame(Context context,View header,View board,View controls,float share) {
        super(context);
        this.header=header;this.board=board;this.controls=controls;this.share=share;
        setBackgroundColor(MobileScreens.BACKGROUND);
        addView(header);addView(board);addView(controls);
    }

    /** Controls keep clear of the camera. In a wide window the floor continues below it on the left. */
    @Override public android.view.WindowInsets onApplyWindowInsets(android.view.WindowInsets insets) {
        if(android.os.Build.VERSION.SDK_INT<28)return super.onApplyWindowInsets(insets);
        android.view.DisplayCutout cutout=insets.getDisplayCutout();
        if(cutout==null)setPadding(0,0,0,0);
        else setPadding(0,cutout.getSafeInsetTop(),cutout.getSafeInsetRight(),cutout.getSafeInsetBottom());
        return insets;
    }

    /** A strip just wide enough for the clock, for screens where the board matters most. */
    BoardFrame slim() {least=112;most=160;part=.15f;return this;}

    /** Controls that may outgrow a short landscape window. */
    static ScrollView scrolling(View content) {
        ScrollView scroll=new ScrollView(content.getContext());
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(content);
        return scroll;
    }

    void onShape(Listener update) {listener=update;}

    private static boolean shown(View view) {
        if(view.getVisibility()==GONE)return false;
        if(!(view instanceof ViewGroup))return true;
        ViewGroup group=(ViewGroup)view;
        for(int i=0;i<group.getChildCount();i++)if(shown(group.getChildAt(i)))return true;
        return false;
    }

    private static int exactly(int size) {return MeasureSpec.makeMeasureSpec(Math.max(0,size),MeasureSpec.EXACTLY);}
    private static int atMost(int size) {return MeasureSpec.makeMeasureSpec(Math.max(0,size),MeasureSpec.AT_MOST);}

    @Override protected void onMeasure(int widthSpec,int heightSpec) {
        int width=MeasureSpec.getSize(widthSpec),height=MeasureSpec.getSize(heightSpec);
        setMeasuredDimension(width,height);
        int w=width-getPaddingLeft()-getPaddingRight(),h=height-getPaddingTop()-getPaddingBottom();
        boolean side=w>h*1.2f;
        if(wide==null||wide!=side) {
            wide=side;
            if(listener!=null)listener.changed(side);
        }
        if(side) {
            float density=getResources().getDisplayMetrics().density;
            int panel=shown(header)||shown(controls)?
                Math.round(Math.max(least*density,Math.min(most*density,w*part))):0;
            panel=Math.min(panel,w/2);
            header.measure(exactly(panel),atMost(h));
            controls.measure(exactly(panel),exactly(h-header.getMeasuredHeight()));
            board.measure(exactly(w-panel),exactly(h));
        } else {
            header.measure(exactly(w),atMost(h));
            int left=h-header.getMeasuredHeight();
            controls.measure(exactly(w),share>0?exactly(Math.min(left,Math.round(h*share))):atMost(left));
            board.measure(exactly(w),exactly(left-controls.getMeasuredHeight()));
        }
    }

    @Override protected void onLayout(boolean changed,int l,int t,int r,int b) {
        int x=getPaddingLeft(),y=getPaddingTop();
        if(wide!=null&&wide) {
            place(board,x,y);
            x+=board.getMeasuredWidth();
            place(header,x,y);
            place(controls,x,y+header.getMeasuredHeight());
        } else {
            place(header,x,y);
            y+=header.getMeasuredHeight();
            place(board,x,y);
            place(controls,x,y+board.getMeasuredHeight());
        }
    }

    // Hidden views keep a zero slot so that they cannot cover the board.
    private static void place(View child,int x,int y) {
        child.layout(x,y,x+child.getMeasuredWidth(),y+child.getMeasuredHeight());
    }
}
