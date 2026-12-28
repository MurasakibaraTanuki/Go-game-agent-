package org.gomasters.mobile;

import android.app.Activity;
import android.app.Dialog;
import android.content.res.ColorStateList;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;

/** A window in the frame of the game. System windows look different on every phone. */
final class GameDialog extends Dialog {
    private final MobileScreens ui;
    private final LinearLayout box,body,buttons;
    private TextView message;
    private int width;

    GameDialog(Activity host,MobileScreens ui,String title) {
        super(host,android.R.style.Theme_Material_Dialog_NoActionBar);
        this.ui=ui;
        boolean menu=title==null;
        box=ui.column();
        box.setBackground(ui.surface(false));
        int side=ui.dp(menu?8:16);
        box.setPadding(side,ui.dp(menu?8:14),side,ui.dp(menu?12:16));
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
        Window window=getWindow();
        window.setBackgroundDrawable(new ColorDrawable(0));
        window.setDimAmount(.5f);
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

    /** Lines of a menu, in two columns when the window is low. */
    GameDialog items(boolean wide,Item... items) {
        width=wide?560:300;
        int columns=wide?2:1,rows=(items.length+columns-1)/columns;
        LinearLayout grid=new LinearLayout(getContext());
        for(int c=0;c<columns;c++) {
            LinearLayout column=ui.column();
            for(int i=c*rows;i<Math.min(items.length,(c+1)*rows);i++) {
                Item item=items[i];
                TextView line=ui.text(item.label,17,MobileScreens.TEXT,true);
                line.setGravity(Gravity.CENTER_VERTICAL);
                line.setPadding(ui.dp(12),0,ui.dp(8),0);
                line.setMinHeight(ui.dp(46));
                line.setBackground(new RippleDrawable(ColorStateList.valueOf(0x44e9ac58),null,new ColorDrawable(-1)));
                line.setEnabled(item.enabled);
                line.setAlpha(item.enabled?1:.4f);
                if(item.enabled)line.setOnClickListener(v->{dismiss();item.action.run();});
                column.addView(line,new LinearLayout.LayoutParams(-1,-2));
            }
            grid.addView(column,new LinearLayout.LayoutParams(0,-2,1));
        }
        return content(grid);
    }

    static final class Item {
        final String label;
        final boolean enabled;
        final Runnable action;
        Item(String label,boolean enabled,Runnable action) {this.label=label;this.enabled=enabled;this.action=action;}
    }

    GameDialog corner() {getWindow().setGravity(Gravity.TOP|Gravity.END);return this;}

    @Override public void show() {
        if(box.getParent()==null)setContentView(box);
        int screen=getContext().getResources().getDisplayMetrics().widthPixels;
        getWindow().setLayout(Math.min(ui.dp(width),screen-ui.dp(24)),ViewGroup.LayoutParams.WRAP_CONTENT);
        super.show();
    }
}
