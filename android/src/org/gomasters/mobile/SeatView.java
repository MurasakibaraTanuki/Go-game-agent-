package org.gomasters.mobile;

import android.content.Context;
import android.graphics.*;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.*;

/** A player at the board: avatar, name with rank, and the clock. */
final class SeatView extends LinearLayout {
    private final MobileScreens ui;
    private final FrameLayout frame;
    private final TextView name;
    private final Clock clock;

    SeatView(Context context,MobileScreens ui) {
        super(context);
        this.ui=ui;
        setPadding(ui.dp(6),ui.dp(4),ui.dp(6),ui.dp(4));
        frame=new FrameLayout(context);
        int rim=ui.dp(2);
        frame.setPadding(rim,rim,rim,rim);
        name=ui.text("",13,MobileScreens.TEXT,false);
        name.setTypeface(Typeface.DEFAULT_BOLD);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        clock=new Clock(context,ui);
        addView(frame,new LayoutParams(ui.dp(54),ui.dp(54)));
        LinearLayout labels=ui.column();
        labels.addView(name,new LayoutParams(-1,-2));
        labels.addView(clock,new LayoutParams(-1,ui.dp(24)));
        addView(labels);
    }

    /** The avatar stands above the labels in the strip of a wide window. */
    void stack(boolean wide,int labelWidth) {
        setOrientation(wide?VERTICAL:HORIZONTAL);
        setGravity(wide?Gravity.START:Gravity.CENTER_VERTICAL);
        LayoutParams labels=new LayoutParams(wide?-1:ui.dp(labelWidth),-2);
        labels.leftMargin=wide?0:ui.dp(7);
        getChildAt(1).setLayoutParams(labels);
    }

    void showFace(boolean visible) {frame.setVisibility(visible?VISIBLE:GONE);}

    void show(View face,String title) {
        frame.removeAllViews();
        frame.addView(face,new FrameLayout.LayoutParams(-1,-1));
        name.setText(title);
    }

    void time(String text,boolean black,boolean active) {
        if(!clock.show(text,black,active))return;
        frame.setBackgroundColor(active?MobileScreens.GOLD:0xff38505a);
        name.setTextColor(active?MobileScreens.GOLD:MobileScreens.TEXT);
    }

    private static final class Clock extends View {
        private final Paint pen=new Paint();
        private final int unit;
        private String text="";
        private boolean black,active,ready;

        Clock(Context context,MobileScreens ui) {super(context);unit=Math.max(1,ui.dp(9)/10);}

        /** Returns true when the side to move or the colours have changed. */
        boolean show(String text,boolean black,boolean active) {
            boolean state=!ready||black!=this.black||active!=this.active;
            if(!state&&text.equals(this.text))return false;
            this.text=text;this.black=black;this.active=active;ready=true;
            invalidate();
            return state;
        }

        @Override protected void onDraw(Canvas canvas) {
            canvas.translate(0,getHeight()/2);
            canvas.scale(unit,unit);
            pen.setColor(Color.WHITE);
            canvas.drawBitmap(PixelBoard.stone(19,19,black,BoardAppearance.Stones.GLOSS,0),0,-10,pen);
            pen.setColor(active?MobileScreens.GOLD:MobileScreens.TEXT);
            PixelBoard.time(canvas,text,24,-7,2,pen);
        }

        @Override public void onInitializeAccessibilityNodeInfo(android.view.accessibility.AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            info.setContentDescription((black?"Чёрные, ":"Белые, ")+text);
        }
    }
}
