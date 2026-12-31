package org.gomasters.mobile;

import android.app.Activity;
import android.app.Dialog;
import android.content.res.ColorStateList;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.function.BooleanSupplier;

/**
 * A panel in the frame of the game. System windows look different on every phone.
 * The window itself always takes the whole screen, like the windows with a board: small windows
 * beside a camera or without the bars of the phone may be drawn and touched in different places.
 */
final class GameDialog extends Dialog {
    private final MobileScreens ui;
    private final FrameLayout screen;
    private final LinearLayout box,body,buttons;
    private final List<Runnable> lines=new ArrayList<>();
    private TextView message;
    private int width,place=Gravity.CENTER;

    GameDialog(Activity host,MobileScreens ui,String title) {
        super(host,android.R.style.Theme_Material_NoActionBar);
        this.ui=ui;
        boolean menu=title==null;
        box=ui.column();
        box.setBackground(ui.surface(false));
        int side=ui.dp(menu?10:16);
        box.setPadding(side,ui.dp(menu?4:14),side,ui.dp(menu?9:16));
        if(!menu) {
            TextView heading=ui.text(title,20,MobileScreens.GOLD,true);
            if(android.os.Build.VERSION.SDK_INT>=28)heading.setAccessibilityHeading(true);
            ui.add(box,heading,-2,0);
        }
        body=ui.column();
        ScrollView scroll=new ScrollView(host);
        scroll.addView(body);
        // Long contents scroll, the title and the buttons stay in view.
        LinearLayout.LayoutParams middle=new LinearLayout.LayoutParams(-1,-2,1);
        middle.topMargin=ui.dp(menu?0:8);
        box.addView(scroll,middle);
        buttons=new LinearLayout(host);
        width=360;
        // A tap beside the panel closes it.
        box.setClickable(true);
        screen=new FrameLayout(host) {
            @Override public WindowInsets onApplyWindowInsets(WindowInsets insets) {
                int left=insets.getSystemWindowInsetLeft(),top=insets.getSystemWindowInsetTop(),
                    right=insets.getSystemWindowInsetRight(),bottom=insets.getSystemWindowInsetBottom();
                DisplayCutout cutout=android.os.Build.VERSION.SDK_INT<28?null:insets.getDisplayCutout();
                if(cutout!=null) {
                    left=Math.max(left,cutout.getSafeInsetLeft());top=Math.max(top,cutout.getSafeInsetTop());
                    right=Math.max(right,cutout.getSafeInsetRight());bottom=Math.max(bottom,cutout.getSafeInsetBottom());
                }
                setPadding(left,top,right,bottom);
                return insets;
            }
            @Override protected void onMeasure(int widthSpec,int heightSpec) {
                int room=MeasureSpec.getSize(widthSpec)-getPaddingLeft()-getPaddingRight();
                box.getLayoutParams().width=Math.min(ui.dp(width),room-(place==Gravity.CENTER?ui.dp(24):ui.dp(12)));
                super.onMeasure(widthSpec,heightSpec);
            }
        };
        screen.setOnClickListener(v->{if(outside)cancel();});
        Window window=getWindow();
        window.setBackgroundDrawable(new ColorDrawable(0));
        window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        window.setDimAmount(.5f);
        window.setStatusBarColor(0);window.setNavigationBarColor(0);
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        // The system bars stay as they are in the window below.
        MobileScreens.fullScreen(window,ui.covered()||host.getWindow().getDecorView().getSystemUiVisibility()!=0);
    }

    GameDialog message(String text) {
        if(message==null) {
            message=ui.text("",16,MobileScreens.TEXT,false);
            ui.add(body,message,-2,0);
        }
        message.setText(text);
        return this;
    }

    GameDialog content(View view) {ui.add(body,view,-2,0);return this;}

    /** The action runs after the window is closed. */
    GameDialog button(String label,boolean primary,Runnable action) {
        return check(label,primary,()->{dismiss();if(action!=null)action.run();});
    }

    /** The action decides whether the window closes. */
    GameDialog check(String label,boolean primary,Runnable action) {
        if(buttons.getParent()==null)ui.add(box,buttons,-2,12);
        LinearLayout.LayoutParams place=new LinearLayout.LayoutParams(0,-2,1);
        if(buttons.getChildCount()>0)place.leftMargin=ui.dp(8);
        buttons.addView(ui.button(label,primary,action),place);
        return this;
    }

    private boolean outside=true;

    @Override public void setCancelable(boolean flag) {super.setCancelable(flag);outside=flag;}

    @Override public void setCanceledOnTouchOutside(boolean cancel) {super.setCanceledOnTouchOutside(cancel);outside=cancel;}

    /** The state of the game may change while its menu is open. */
    void refresh() {for(Runnable line:lines)line.run();}

    /** Lines of a menu, in two columns when the window is low. */
    GameDialog items(boolean wide,Item... items) {return items("Меню партии",wide,items);}

    GameDialog items(String heading,boolean wide,Item... items) {
        width=wide?560:300;
        LinearLayout top=new LinearLayout(getContext());
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView name=ui.text(heading,17,MobileScreens.GOLD,true);
        name.setPadding(ui.dp(4),0,0,0);
        top.addView(name,new LinearLayout.LayoutParams(0,-2,1));
        // It takes the place of the button that opens the menu: a second tap there only closes it.
        TextView close=ui.text("×",24,MobileScreens.TEXT,true);
        close.setGravity(Gravity.CENTER);
        close.setContentDescription("Закрыть меню");
        close.setOnClickListener(v->dismiss());
        top.addView(close,new LinearLayout.LayoutParams(ui.dp(48),ui.dp(44)));
        box.addView(top,0,new LinearLayout.LayoutParams(-1,-2));
        int columns=wide?2:1,rows=(items.length+columns-1)/columns;
        LinearLayout grid=new LinearLayout(getContext());
        grid.setBaselineAligned(false);
        for(int c=0;c<columns;c++) {
            LinearLayout column=ui.column();
            for(int i=c*rows;i<Math.min(items.length,(c+1)*rows);i++) {
                Item item=items[i];
                TextView line=ui.text(item.label,17,MobileScreens.TEXT,true);
                line.setGravity(Gravity.CENTER_VERTICAL);
                line.setPadding(ui.dp(12),0,ui.dp(8),0);
                // Every line has an edge of its own, so that it is clear what a finger covers.
                line.setBackground(new RippleDrawable(ColorStateList.valueOf(0x88e9ac58),new ColorDrawable(0xff24404d),null));
                line.setOnClickListener(v->{
                    if(!item.enabled.getAsBoolean()) {refresh();return;}
                    dismiss();item.action.run();
                });
                lines.add(()->{
                    boolean enabled=item.enabled.getAsBoolean();
                    line.setEnabled(enabled);line.setAlpha(enabled?1:.4f);
                });
                LinearLayout.LayoutParams place=new LinearLayout.LayoutParams(-1,ui.dp(43));
                place.topMargin=ui.dp(4);
                column.addView(line,place);
            }
            LinearLayout.LayoutParams place=new LinearLayout.LayoutParams(0,-2,1);
            if(c>0)place.leftMargin=ui.dp(6);
            grid.addView(column,place);
        }
        refresh();
        return content(grid);
    }

    static final class Item {
        final String label;
        final BooleanSupplier enabled;
        final Runnable action;
        Item(String label,Runnable action) {this(label,()->true,action);}
        Item(String label,BooleanSupplier enabled,Runnable action) {this.label=label;this.enabled=enabled;this.action=action;}
    }

    GameDialog corner() {place=Gravity.TOP|Gravity.END;return this;}

    @Override public void show() {
        if(box.getParent()==null) {
            screen.addView(box,new FrameLayout.LayoutParams(-2,-2,place));
            setContentView(screen);
        }
        super.show();
        getWindow().setLayout(-1,-1);
    }
}
