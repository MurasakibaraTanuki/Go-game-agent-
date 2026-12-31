package org.gomasters.mobile;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.BitmapDrawable;
import java.util.function.Consumer;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.concurrent.CompletableFuture;
import java.util.List;
import java.util.Locale;

final class MobileScreens {
    enum Artwork {
        GARDEN("school-garden.png"), ROOM("school-room.png"), YUKI("school-portrait.png"),
        CLASS("school-classmates.png"), FESTIVAL("school-date.png");
        final String file;
        Artwork(String file) {this.file=file;}
    }

    static final int BACKGROUND=0xff131b26, TEXT=0xfffff1cf, GOLD=0xffffc56b;
    static final int MUTED=0xffd4e2d9, BORDER=0xff608780;
    private final Activity activity;
    private final Typeface pixelFont;
    private final EnumMap<Artwork,CompletableFuture<Bitmap>> artwork=new EnumMap<>(Artwork.class);

    MobileScreens(Activity activity) {
        this.activity=activity;
        pixelFont=new Typeface.Builder(activity.getAssets(),"Handjet.ttf").build();
    }

    private Bitmap loadArtwork(Artwork kind) {
        try(InputStream in=activity.getAssets().open(kind.file)) {
            BitmapFactory.Options opts=new BitmapFactory.Options();
            opts.inSampleSize=kind==Artwork.YUKI?4:2;
            Bitmap image=BitmapFactory.decodeStream(in,null,opts);
            if(image==null)return null;
            if(kind==Artwork.CLASS)return Bitmap.createScaledBitmap(image,336,336,true);
            int w=kind==Artwork.YUKI?120:324;
            return Bitmap.createScaledBitmap(image,w,kind==Artwork.YUKI?w:w*3/2,true);
        } catch(IOException ex) {
            android.util.Log.w("GoMasters","Could not load "+kind.file,ex);
            return null;
        }
    }

    void load(Artwork kind,Consumer<Bitmap> display) {
        artwork.computeIfAbsent(kind,key->CompletableFuture.supplyAsync(()->loadArtwork(key)))
            .thenAccept(image->activity.runOnUiThread(()->{
                if(!activity.isDestroyed()&&image!=null)display.accept(image);
            }));
    }

    private String seasonKey="";
    private CompletableFuture<Bitmap> seasonal;

    /** The picture in the colours of the season. Autumn is the painted original. */
    void season(Artwork kind,Season season,Bitmap image,Consumer<Bitmap> display) {
        if(season==Season.AUTUMN||kind==Artwork.FESTIVAL) {display.accept(image);return;}
        String key=kind+" "+season;
        if(!key.equals(seasonKey)) {
            seasonKey=key;
            seasonal=CompletableFuture.supplyAsync(()->{
                int w=image.getWidth(),h=image.getHeight();
                Bitmap result=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
                int[] row=new int[w];
                for(int y=0;y<h;y++) {
                    image.getPixels(row,0,w,0,y,w,1);
                    season.repaint(row,w,(y+.5f)/h,kind==Artwork.ROOM);
                    result.setPixels(row,0,w,0,y,w,1);
                }
                result.setHasAlpha(false);
                return result;
            });
        }
        seasonal.thenAccept(result->activity.runOnUiThread(()->{if(!activity.isDestroyed())display.accept(result);}));
    }

    /** Built once for each picture. Only one scene is on the screen at a time. */
    private final java.util.Map<Artwork,PixelFlow> flows=new java.util.EnumMap<>(Artwork.class);

    PixelFlow flow(Artwork kind,Bitmap image) {
        return flows.computeIfAbsent(kind,key->{
            int w=PixelFlow.WIDTH,h=PixelFlow.HEIGHT;
            int[] art=new int[w*h];
            for(int y=0;y<h;y++)for(int x=0;x<w;x++)
                art[y*w+x]=image.getPixel((2*x+1)*image.getWidth()/(2*w),(2*y+1)*image.getHeight()/(2*h));
            int[] everywhere={0,0,w,h};
            switch(key) {
                case GARDEN:return new PixelFlow(art,new float[]{.09f,.40f,.14f,.52f,.42f,.505f,.55f,.80f,.62f,.665f},57,219,everywhere);
                case FESTIVAL:return new PixelFlow(art,new float[]{.2f,.5f,.25f,.56f},0,0,everywhere);
                // Behind the window of the classroom.
                default:return new PixelFlow(art,new float[]{.62f,.31f,.52f,.33f},0,0,new int[]{48,52,200,135});
            }
        });
    }

    int dp(int size) {return Math.round(size*activity.getResources().getDisplayMetrics().density);}

    LinearLayout column() {
        LinearLayout result=new LinearLayout(activity);
        result.setOrientation(LinearLayout.VERTICAL);
        return result;
    }

    TextView text(String value,int size,int color,boolean heading) {
        TextView view=new TextView(activity);
        view.setText(value); view.setTextSize(size); view.setTextColor(color);
        if(heading)view.setTypeface(pixelFont);
        // Light words often lie right on a picture.
        if(Color.luminance(color)>.2f)view.setShadowLayer(dp(2),0,dp(1),0xff101520);
        return view;
    }

    void pixelFont(TextView view) {view.setTypeface(pixelFont);}

    /** Windows of this activity that cover the whole screen, bars included. */
    private int covers;

    /** Hides the bars of the phone around a board. A swipe from the edge shows them for a moment. */
    static void fullScreen(android.view.Window window,boolean full) {
        window.getDecorView().setSystemUiVisibility(full?View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY|
            View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION:0);
        if(android.os.Build.VERSION.SDK_INT<28)return;
        android.view.WindowManager.LayoutParams layout=window.getAttributes();
        int mode=full?android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES:
            android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT;
        if(layout.layoutInDisplayCutoutMode!=mode) {layout.layoutInDisplayCutoutMode=mode;window.setAttributes(layout);}
    }

    /** A phone on its side. Every strip of the height counts there. */
    boolean wide() {
        return activity.getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE;
    }

    /** The picture goes on below the camera, the contents keep clear of it. */
    static void besideCamera(View view,boolean left,boolean right) {
        if(android.os.Build.VERSION.SDK_INT<28)return;
        int l=view.getPaddingLeft(),t=view.getPaddingTop(),r=view.getPaddingRight(),b=view.getPaddingBottom();
        view.setOnApplyWindowInsetsListener((v,insets)->{
            android.view.DisplayCutout cutout=insets.getDisplayCutout();
            v.setPadding(l+(left&&cutout!=null?cutout.getSafeInsetLeft():0),t,r+(right&&cutout!=null?cutout.getSafeInsetRight():0),b);
            return insets;
        });
    }

    boolean covered() {return covers>0;}

    /** Shows a board with its controls in a window of its own that takes the whole screen. */
    void show(android.app.Dialog dialog,BoardFrame frame) {
        dialog.setContentView(frame);
        android.view.Window window=dialog.getWindow();
        fullScreen(window,true);
        frame.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View view) {covers++;}
            @Override public void onViewDetachedFromWindow(View view) {covers--;}
        });
        frame.getViewTreeObserver().addOnWindowFocusChangeListener(focused->{if(focused)fullScreen(window,true);});
        dialog.show();
        window.setLayout(-1,-1);
    }

    /** Without a title it is a menu. */
    GameDialog dialog(String title) {return new GameDialog(activity,this,title);}

    Drawable surface(boolean prominent) {
        return new SchoolFrame(dp(2),prominent);
    }

    /** A quiet rounded surface for reading: the words matter more than the frame. */
    android.graphics.drawable.GradientDrawable soft(int top,int bottom,int rim,float radius) {
        android.graphics.drawable.GradientDrawable shape=new android.graphics.drawable.GradientDrawable(
            android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,new int[]{top,bottom});
        shape.setCornerRadius(dp(1)*radius);
        shape.setStroke(Math.max(1,dp(1)),rim);
        return shape;
    }

    Button button(String label, boolean prominent,Runnable action) {
        Button view=new Button(activity);
        view.setText(label); view.setAllCaps(false); view.setTextSize(16);
        view.setTextColor(prominent?0xff241608:TEXT);
        view.setTypeface(pixelFont);
        view.setMinHeight(dp(48)); view.setMinimumHeight(dp(48));
        view.setPadding(dp(12),dp(8),dp(12),dp(8));
        styleButton(view,prominent); view.setOnClickListener(v->action.run());
        return view;
    }

    private void styleButton(Button button,boolean selected) {
        button.setTextColor(selected?0xff241608:TEXT);
        button.setBackground(new android.graphics.drawable.RippleDrawable(
            ColorStateList.valueOf(selected?0x33241608:0x44e9ac58),surface(selected),null));
    }

    void action(LinearLayout root,String title,boolean primary,Runnable run) {
        add(root,button(title,primary,run),-2,7);
    }

    void add(LinearLayout root, View child,int height,int gap) {
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,height<0?height:dp(height));
        p.topMargin=dp(gap);root.addView(child,p);
    }

    /** Where the open page returns to: its own button and the one of the phone do the same. */
    private Runnable back;

    boolean goBack() {
        Runnable action=back;
        back=null;
        if(action==null)return false;
        action.run();
        return true;
    }

    /** For screens with a layout of their own. */
    void backTo(Runnable back) {this.back=back;}

    LinearLayout page(String title,Runnable back) {
        this.back=back;
        ScrollView scroll=new ScrollView(activity);
        scroll.setFillViewport(true);
        LinearLayout body=column();
        body.setPadding(dp(16),dp(14),dp(16),dp(22));
        scroll.addView(body);
        besideCamera(scroll,true,true);
        activity.setContentView(classroom(scroll));
        LinearLayout header=new LinearLayout(activity);
        header.setGravity(Gravity.CENTER_VERTICAL);
        if(back!=null)header.addView(button("‹  Назад",false,back));
        TextView brand=text("Koyo Go",25,TEXT,true);
        brand.setShadowLayer(dp(3),0,dp(2),0xff101520);
        brand.setGravity(back==null?Gravity.CENTER:Gravity.END);
        header.addView(brand,new LinearLayout.LayoutParams(0,-2,1));
        add(body,header,-2,0);
        if(!title.isEmpty()) {
            TextView heading=text(title,31,TEXT,true);
            heading.setShadowLayer(dp(4),0,dp(2),0xff101520);
            add(body,heading,-2,70);
        }
        return body;
    }

    FrameLayout classroom(View content) {
        FrameLayout root=new FrameLayout(activity);
        root.addView(new SchoolScene(activity,this,false));
        root.addView(content);
        return root;
    }

    /**
     * The words appear letter by letter, as if she were speaking. The whole text has its place from the
     * beginning, and so have the answers, so nothing jumps. A tap on the panel shows the rest at once.
     */
    void speak(TextView line,View panel,String text,View answers) {
        answers.setVisibility(View.INVISIBLE);
        // Without animations in the system the whole text is there at once.
        Typing typing=type(line,text,android.animation.ValueAnimator.areAnimatorsEnabled()?0:text.length(),null,()->{
            panel.setOnClickListener(null);panel.setClickable(false);
            answers.setVisibility(View.VISIBLE);
        });
        if(!typing.done())panel.setOnClickListener(v->typing.finish());
    }

    /** A text that is being written. */
    interface Typing {
        boolean done();
        /** Shows the rest at once. */
        void finish();
        /** Leaves the text as it is and tells nobody. */
        void stop();
    }

    /**
     * Writes a text letter by letter. All of it has its place from the beginning.
     * @param from how many letters are there already
     * @param progress hears the number of written letters, may be null
     */
    Typing type(TextView line,String text,int from,java.util.function.IntConsumer progress,Runnable done) {
        // A shadow would give away the words that are not said yet.
        line.setShadowLayer(0,0,0,0);
        android.text.SpannableString shown=new android.text.SpannableString(text);
        android.text.style.ForegroundColorSpan hidden=new android.text.style.ForegroundColorSpan(0);
        Runnable[] step=new Runnable[1];
        int[] said={from};
        boolean[] over={false};
        // A new answer stops the previous one.
        if(line.getTag() instanceof Runnable)line.removeCallbacks((Runnable)line.getTag());
        step[0]=()->{
            if(over[0])return;
            shown.removeSpan(hidden);
            if(said[0]<text.length())shown.setSpan(hidden,said[0],text.length(),0);
            line.setText(shown);
            line.setContentDescription(text);
            if(said[0]>=text.length()) {
                over[0]=true;
                line.setTag(null);
                done.run();
                return;
            }
            if(progress!=null)progress.accept(said[0]);
            int wait=said[0]==0?200:YukiTalk.pause(text.charAt(said[0]-1));
            said[0]++;
            line.postDelayed(step[0],wait);
        };
        line.setTag(step[0]);
        step[0].run();
        return new Typing() {
            @Override public boolean done() {return over[0];}
            @Override public void finish() {line.removeCallbacks(step[0]);said[0]=text.length();step[0].run();}
            @Override public void stop() {over[0]=true;line.removeCallbacks(step[0]);line.setTag(null);}
        };
    }

    ImageView artwork() {return portrait(SchoolStory.Person.YUKI);}

    ImageView portrait(SchoolStory.Person person) {
        ImageView portrait=new ImageView(activity);
        int slot=person.portrait;
        portrait.setScaleType(ImageView.ScaleType.FIT_CENTER);
        portrait.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        if(slot==SchoolStory.Person.OWN) {
            faces.computeIfAbsent(person,key->CompletableFuture.supplyAsync(()->{
                try(InputStream in=activity.getAssets().open(key.file("rival-",".png"))) {return BitmapFactory.decodeStream(in);}
                catch(IOException ex) {android.util.Log.w("GoMasters","No portrait of "+key,ex);return null;}
            })).thenAccept(image->activity.runOnUiThread(()->{
                if(activity.isDestroyed()||image==null)return;
                BitmapDrawable sprite=new BitmapDrawable(activity.getResources(),image);
                sprite.setFilterBitmap(false);
                portrait.setImageDrawable(sprite);
            }));
            return portrait;
        }
        load(slot<0?Artwork.YUKI:Artwork.CLASS,image->{
            int side=image.getWidth()/2;
            Bitmap face=slot<0?image:Bitmap.createBitmap(image,slot%2*side,slot/2*side,side,side);
            BitmapDrawable sprite=new BitmapDrawable(activity.getResources(),face);
            sprite.setFilterBitmap(false);
            portrait.setImageDrawable(sprite);
        });
        return portrait;
    }

    private final EnumMap<SchoolStory.Person,CompletableFuture<Bitmap>> faces=new EnumMap<>(SchoolStory.Person.class);
    private static final int[] TILES={0xff2f6f78,0xffa8623a,0xff4f7a4a,0xff54427e,0xff9a4a52,0xff3d5e8c,0xff9a7430,0xff3c7a72};
    private final java.util.Map<Integer,CompletableFuture<Bitmap>> avatars=new java.util.HashMap<>();

    /** The player's picture from assets/avatar-1.png … avatar-8.png, or a tile with the initial until the file is added. */
    View avatar(int index,String name) {
        FrameLayout box=new FrameLayout(activity);
        TextView tile=initial(index,name);
        box.addView(tile,new FrameLayout.LayoutParams(-1,-1));
        avatars.computeIfAbsent(index,key->CompletableFuture.supplyAsync(()->{
            try(InputStream in=activity.getAssets().open("avatar-"+(key+1)+".png")) {
                Bitmap image=BitmapFactory.decodeStream(in);
                if(image==null)return null;
                int side=Math.min(image.getWidth(),image.getHeight());
                Bitmap square=Bitmap.createBitmap(image,(image.getWidth()-side)/2,(image.getHeight()-side)/2,side,side);
                return side>168?Bitmap.createScaledBitmap(square,168,168,true):square;
            } catch(IOException missing) {return null;}
        })).thenAccept(image->{
            if(image!=null)activity.runOnUiThread(()->{
                BitmapDrawable sprite=new BitmapDrawable(activity.getResources(),image);
                sprite.setFilterBitmap(false);
                tile.setText("");tile.setBackground(sprite);
            });
        });
        box.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        return box;
    }

    /** For people without a picture. */
    TextView initial(int index,String name) {
        TextView tile=text(name.isEmpty()?"?":name.substring(0,name.offsetByCodePoints(0,1)).toUpperCase(Locale.getDefault()),24,TEXT,true);
        tile.setGravity(Gravity.CENTER);
        tile.setBackgroundColor(TILES[index%TILES.length]);
        return tile;
    }

    static List<String> ranks() {
        List<String> levels=new ArrayList<>();
        for(int k=20;k>=1;k--) levels.add(k+"k");
        for(int d=1;d<=9;d++) levels.add(d+"d");
        return levels;
    }

    /** The club application. "later" is null when the form was opened to edit it. */
    void application(ClubMember member,Runnable back,Runnable later,Consumer<Boolean> saved) {
        LinearLayout root=page("Анкета школы",back);
        detail(root,"Заполните анкету, чтобы поступить в школу го «Кая». Соперники увидят вас за доской.");
        LinearLayout looks=card(root);
        add(looks,text("Аватарка",16,TEXT,true),-2,0);
        int[] choice={member.avatar()};
        String[] typed={member.joined()?member.name():""};
        FrameLayout[] cells=new FrameLayout[ClubMember.AVATARS];
        Runnable mark=()->{
            for(int i=0;i<cells.length;i++) {
                cells[i].setBackgroundColor(i==choice[0]?GOLD:0xff38505a);
                cells[i].setSelected(i==choice[0]);
            }
        };
        LinearLayout row=null;
        for(int i=0;i<cells.length;i++) {
            if(i%4==0) {row=new LinearLayout(activity);row.setGravity(Gravity.CENTER);add(looks,row,-2,7);}
            int index=i;
            FrameLayout cell=cells[i]=new FrameLayout(activity);
            cell.setPadding(dp(3),dp(3),dp(3),dp(3));
            cell.setClickable(true);cell.setFocusable(true);
            cell.setContentDescription("Аватарка "+(i+1));
            cell.setOnClickListener(v->{choice[0]=index;mark.run();});
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(dp(66),dp(66));
            p.setMargins(dp(3),0,dp(3),0);
            row.addView(cell,p);
        }
        Runnable faces=()->{
            for(int i=0;i<cells.length;i++) {
                cells[i].removeAllViews();
                cells[i].addView(avatar(i,typed[0].trim()),new FrameLayout.LayoutParams(-1,-1));
            }
        };
        faces.run();mark.run();
        LinearLayout about=card(root);
        add(about,text("Имя",16,TEXT,true),-2,0);
        EditText name=new EditText(activity);
        name.setSingleLine(true);name.setTextColor(TEXT);name.setHintTextColor(0xff8ea39c);
        name.setHint("Как вас зовут?");name.setContentDescription("Имя");
        name.setBackgroundTintList(ColorStateList.valueOf(BORDER));
        name.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PERSON_NAME|
            android.text.InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        name.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE|android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        name.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(ClubMember.NAME_LENGTH)});
        name.setText(typed[0]);
        name.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence value,int start,int count,int after) {}
            @Override public void onTextChanged(CharSequence value,int start,int before,int count) {}
            @Override public void afterTextChanged(android.text.Editable value) {
                String old=typed[0].trim(),now=value.toString().trim();
                typed[0]=value.toString();
                name.setError(null);
                if(!old.regionMatches(0,now,0,1)||old.isEmpty()!=now.isEmpty())faces.run();
            }
        });
        add(about,name,-2,2);
        List<String> levels=ranks();
        int known=levels.indexOf(member.rank());
        NumberPicker rank=selection(about,"Ранг",levels,known<0?levels.indexOf("15k"):known);
        action(root,member.joined()?"Сохранить анкету":"Поступить в школу",true,()->{
            String level=levels.get(rank.getValue());
            boolean moved=!level.equals(member.rank());
            try {member.join(name.getText().toString(),choice[0],level);}
            catch(IllegalArgumentException ex) {name.setError(ex.getMessage());name.requestFocus();return;}
            activity.getSystemService(android.view.inputmethod.InputMethodManager.class).hideSoftInputFromWindow(name.getWindowToken(),0);
            saved.accept(moved);
        });
        if(later!=null)action(root,"Позже",false,later);
    }

    void section(LinearLayout root,String label) {
        add(root,text(label,23,TEXT,true),-2,19);
        View rule=new View(activity);rule.setBackgroundColor(BORDER);
        add(root,rule,1,6);
    }

    private LinearLayout card(LinearLayout root) {
        LinearLayout card=column();
        card.setPadding(dp(13),dp(10),dp(13),dp(11));
        card.setBackground(surface(false));
        add(root,card,-2,8);
        return card;
    }

    void detail(LinearLayout root,String label) {
        add(root,text(label,15,MUTED,false),-2,5);
    }

    void touchOptions(LinearLayout root,boolean[] enabled,
                      java.util.function.BiConsumer<Integer,Boolean> changed) {
        LinearLayout card=card(root);
        String[] labels={"Режим фокуса","Подтверждать ход","Приближать доску",
            "Отдалять после хода","Координаты на доске","3D-доска"};
        Switch[] switches=new Switch[labels.length];
        TextView hint=text("",14,MUTED,false);
        Runnable refresh=()->{
            boolean zoom=switches[2].isChecked();
            switches[3].setEnabled(zoom);
            switches[3].setAlpha(zoom?1f:.4f);
            if(switches[1].isChecked())hint.setText(zoom?
                "Первое касание приближает доску, повторное ставит камень.":
                "Коснитесь выбранного пункта ещё раз, чтобы поставить камень.");
            else hint.setText(zoom?"Касание ставит камень. Для приближения удерживайте палец, затем отпустите на нужном пункте.":
                "Камень ставится одним касанием.");
        };
        for(int index:new int[]{5,0,1,2,3,4}) {
            Switch toggle=new Switch(activity);
            switches[index]=toggle;
            toggle.setText(labels[index]);toggle.setTextColor(TEXT);toggle.setTextSize(16);
            toggle.setMinimumHeight(dp(49));toggle.setChecked(enabled[index]);
            toggle.setThumbTintList(new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[0]},
                new int[]{GOLD,MUTED}));
            toggle.setOnCheckedChangeListener((button,on)->{changed.accept(index,on);refresh.run();});
            add(card,toggle,-2,0);
            if(index==2)add(card,hint,-2,0);
        }
        refresh.run();
    }

    interface Start {
        void play(String rank,int color,GameRules rules,double komi,int minutes,int periodSeconds,int periods,boolean[] display);
    }

    void setup(SchoolStory.Person rival,String rank,int selectedColor,GameRules selectedRules,double komi,int minutes,int periodSeconds,int periods,boolean[] display,
               Runnable back,Start start) {
        LinearLayout root=page("Новая партия",back);
        LinearLayout color=card(root);
        add(color,text("Цвет камней",16,TEXT,false),-2,0);
        LinearLayout row=new LinearLayout(activity);
        add(color,row,-2,6);
        int[] choice={selectedColor};
        String[] colors={"Чёрные","Белые","Случайно"};
        Button[] options=new Button[colors.length];
        for(int i=0;i<colors.length;i++) {
            int index=i;
            options[i]=button(colors[i],i==choice[0],()->{
                choice[0]=index;
                for(int j=0;j<options.length;j++) styleButton(options[j],j==index);
            });
            options[i].setMaxLines(1);
            options[i].setPadding(dp(4),options[i].getPaddingTop(),dp(4),options[i].getPaddingBottom());
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);
            if(i>0)p.leftMargin=dp(5);
            row.addView(options[i],p);
        }

        List<String> levels=ranks();
        LinearLayout strength=card(root);
        NumberPicker rankWheel=rival==null?selection(strength,"Сила Сёко",levels,levels.indexOf(rank)):null;
        if(rival!=null) {
            LinearLayout match=new LinearLayout(activity);
            match.setGravity(Gravity.CENTER_VERTICAL);
            match.addView(portrait(rival),new LinearLayout.LayoutParams(dp(64),dp(64)));
            TextView title=text(rival.name+"  ·  "+rival.rank,21,GOLD,true);
            title.setPadding(dp(14),0,0,0);
            match.addView(title);
            strength.addView(match);
        }

        LinearLayout rules=card(root);
        detail(rules,(rival==null?"Сёко":rival.name)+" · 19 × 19");
        add(rules,text("Правила подсчёта",16,TEXT,false),-2,6);
        LinearLayout ruleRow=new LinearLayout(activity);
        add(rules,ruleRow,-2,6);
        TextView ruleHint=text(selectedRules.hint,14,MUTED,false);
        add(rules,ruleHint,-2,6);
        LinearLayout komiRow=new LinearLayout(activity);
        komiRow.setGravity(Gravity.CENTER_VERTICAL);
        komiRow.addView(text("Коми",16,TEXT,false),new LinearLayout.LayoutParams(0,-2,1));
        String[] values=new String[59];
        for(int i=0;i<values.length;i++)
            values[i]=String.format(Locale.getDefault(),"%.1f",(i-19)/2.0);
        NumberPicker komiWheel=wheel("Коми",0,58,(int)Math.round(komi*2)+19,values);
        komiRow.addView(komiWheel,new LinearLayout.LayoutParams(dp(116),dp(124)));
        add(rules,komiRow,-2,4);
        GameRules[] counting={selectedRules};
        Button[] ways=new Button[GameRules.values().length];
        for(GameRules way:GameRules.values()) {
            int index=way.ordinal();
            ways[index]=button(way.title,way==selectedRules,()->{
                if(counting[0]==way)return;
                // A compensation of the player's own stays, the usual one follows the rules.
                if(komiWheel.getValue()==(int)Math.round(counting[0].komi*2)+19)komiWheel.setValue((int)Math.round(way.komi*2)+19);
                counting[0]=way;
                ruleHint.setText(way.hint);
                for(int j=0;j<ways.length;j++)styleButton(ways[j],j==index);
            });
            ways[index].setMaxLines(1);
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);
            if(index>0)p.leftMargin=dp(5);
            ruleRow.addView(ways[index],p);
        }
        LinearLayout time=card(root);
        add(time,text("Время на игрока",16,TEXT,true),-2,0);
        java.util.function.Supplier<int[]> clock=clockWheels(time,minutes,periodSeconds,periods);
        touchOptions(root,display,(index,on)->display[index]=on);
        action(root,"Начать партию",true,()->start.play(rival==null?levels.get(rankWheel.getValue()):rival.rank,choice[0],counting[0],
            (komiWheel.getValue()-19)/2.0,clock.get()[0],clock.get()[1],clock.get()[2],display));
    }

    /** Main time in minutes, seconds of a period, number of periods. No minutes mean no clock. */
    static String clockText(int minutes,int seconds,int periods) {
        return minutes==0?"Без ограничения времени":periods==0?minutes+" мин · без бёёми":minutes+" мин + "+seconds+" с × "+periods;
    }

    private java.util.function.Supplier<int[]> clockWheels(LinearLayout time,int minutes,int periodSeconds,int periods) {
        LinearLayout clocks=new LinearLayout(activity);
        String[] minuteLabels=new String[121];
        minuteLabels[0]="∞";
        for(int i=1;i<minuteLabels.length;i++)minuteLabels[i]=Integer.toString(i);
        NumberPicker mainWheel=wheel("Основное время в минутах",0,120,minutes,minuteLabels);
        NumberPicker secondsWheel=wheel("Длительность периода бёёми в секундах",1,120,periodSeconds,null);
        NumberPicker countWheel=wheel("Количество периодов бёёми",0,20,periods,null);
        addClockWheel(clocks,"Минуты",mainWheel);
        addClockWheel(clocks,"Бёёми (с)",secondsWheel);
        addClockWheel(clocks,"Периоды",countWheel);
        add(time,clocks,-2,8);
        TextView timingSummary=text("",14,MUTED,false);
        add(time,timingSummary,-2,2);
        Runnable summarize=()->{
            boolean timed=mainWheel.getValue()>0;
            boolean overtime=timed&&countWheel.getValue()>0;
            countWheel.setEnabled(timed);countWheel.setAlpha(timed?1f:.4f);
            secondsWheel.setEnabled(overtime);secondsWheel.setAlpha(overtime?1f:.4f);
            timingSummary.setText(clockText(mainWheel.getValue(),secondsWheel.getValue(),countWheel.getValue()));
        };
        for(NumberPicker picker:new NumberPicker[]{mainWheel,secondsWheel,countWheel})
            picker.setOnValueChangedListener((v,oldValue,newValue)->summarize.run());
        summarize.run();
        return ()->new int[]{mainWheel.getValue(),secondsWheel.getValue(),countWheel.getValue()};
    }

    /** A button with the agreed time. It opens the wheels, the chosen time is written into the array. */
    Button clockChoice(LinearLayout root,int[] time,Runnable changed) {
        Button[] view=new Button[1];
        Runnable name=()->view[0].setText("Время: "+clockText(time[0],time[1],time[2]).replace("Без ограничения времени","без часов"));
        view[0]=button("",false,()->{
            LinearLayout box=column();
            box.setPadding(dp(12),0,dp(12),0);
            java.util.function.Supplier<int[]> chosen=clockWheels(box,time[0],time[1],time[2]);
            dialog("Время на игрока").content(box).button("Отмена",false,null).button("Готово",true,()->{
                System.arraycopy(chosen.get(),0,time,0,time.length);
                name.run();changed.run();
            }).show();
        });
        name.run();
        add(root,view[0],-2,7);
        return view[0];
    }

    private NumberPicker wheel(String label,int min,int max,int value,String[] displayed) {
        NumberPicker picker=new NumberPicker(activity);
        picker.setMinValue(min);picker.setMaxValue(max);
        if(displayed!=null)picker.setDisplayedValues(displayed);
        picker.setWrapSelectorWheel(false);
        picker.setDescendantFocusability(android.view.ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        picker.setContentDescription(label);
        picker.setValue(Math.max(min,Math.min(max,value)));
        if(android.os.Build.VERSION.SDK_INT>=29)picker.setTextColor(TEXT);
        return picker;
    }

    private void addClockWheel(LinearLayout row,String label,NumberPicker wheel) {
        LinearLayout column=column();
        TextView caption=text(label,14,TEXT,false);
        caption.setGravity(Gravity.CENTER);
        column.addView(caption,new LinearLayout.LayoutParams(-1,-2));
        column.addView(wheel,new LinearLayout.LayoutParams(-1,dp(124)));
        row.addView(column,new LinearLayout.LayoutParams(0,-2,1));
    }

    /** A row with arrows on both sides of the chosen value. Every step takes effect at once. */
    void stepper(LinearLayout root,String label,List<String> values,int selection,java.util.function.IntConsumer changed) {
        LinearLayout row=new LinearLayout(activity);
        row.setGravity(Gravity.CENTER_VERTICAL);
        add(root,text(label,15,MUTED,false),-2,6);
        TextView value=text(values.get(selection),17,TEXT,true);
        value.setGravity(Gravity.CENTER);
        value.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        int[] at={selection};
        for(int step=-1;step<=1;step+=2) {
            int move=step;
            Button arrow=button(step<0?"‹":"›",false,()->{
                at[0]=Math.floorMod(at[0]+move,values.size());
                value.setText(values.get(at[0]));
                changed.accept(at[0]);
            });
            arrow.setTextSize(20);arrow.setPadding(0,0,0,0);
            arrow.setContentDescription(label+(step<0?": назад":": дальше"));
            row.addView(arrow,new LinearLayout.LayoutParams(dp(54),dp(48)));
            if(step<0)row.addView(value,new LinearLayout.LayoutParams(0,-2,1));
        }
        add(root,row,-2,2);
    }

    NumberPicker selection(LinearLayout root,String label,List<String> values,int selection) {
        LinearLayout row=new LinearLayout(activity);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(text(label,16,TEXT,false),new LinearLayout.LayoutParams(0,-2,1));
        NumberPicker picker=wheel(label,0,values.size()-1,selection,values.toArray(new String[0]));
        if(android.os.Build.VERSION.SDK_INT>=29)picker.setTextSize(dp(15));
        row.addView(picker,new LinearLayout.LayoutParams(0,dp(118),1.65f));
        add(root,row,-2,3);
        return picker;
    }

    void choose(String title,String[] labels,int current,java.util.function.IntConsumer onSelect) {
        NumberPicker picker=wheel(title,0,labels.length-1,current,labels);
        if(android.os.Build.VERSION.SDK_INT>=29)picker.setTextSize(dp(16));
        LinearLayout box=column();
        box.setPadding(dp(12),0,dp(12),0);
        add(box,picker,156,5);
        dialog(title).content(box).button("Отмена",false,null)
            .button("Готово",true,()->onSelect.accept(picker.getValue())).show();
    }
}
