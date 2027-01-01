package io.github.alexsh.chattersvshorrors;

import com.badlogic.gdx.*;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.viewport.Viewport;
import io.github.alexsh.chattersvshorrors.navigation.Demo;
import io.github.alexsh.chattersvshorrors.navigation.HorrorCycle;
import io.github.alexsh.chattersvshorrors.twitch.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;

final class TwitchPanel extends InputAdapter implements AutoCloseable {
    private static final Color GOLD = new Color(229,190,115), INK = new Color(21,19,29,248);
    private final Path file;
    private final Demo demo;
    private final Overlay overlay;
    private final Viewport viewport;
    private final TwitchChat chat;
    private final long initialSeconds;
    private ChatSettings saved;
    private static final int GEAR_X = 4, GEAR_SIZE = 16;
    private String timer, limit;
    private int focus;
    private boolean confirming;
    private boolean open, english, damage, dodge, selectAll;
    private String text, error = "";
    private Texture button, panel;
    private TwitchChat.State shown;
    private boolean dirty = true;

    TwitchPanel(Path file,Demo demo,Overlay overlay,Viewport viewport) {
        this.file = file;
        this.demo = demo;
        this.overlay = overlay;
        this.viewport = viewport;
        chat = new TwitchChat(demo::receive,demo::clearChat);
        initialSeconds = demo.frame().cycle().seconds();
        saved = ChatSettings.load(file);
        demo.autoJoinLimit(saved.autoJoinLimit());
        reset();
        demo.language(english);
        if (saved.enabled()) {
            try { chat.connect(text); }
            catch (IllegalArgumentException ex) { invalid(); open = true; }
        }
        Gdx.input.setInputProcessor(this);
    }

    boolean english() { return saved.english(); }
    private String tr(String ru,String en) { return english ? en : ru; }

    private void reset() {
        english = saved.english();
        damage = saved.display().showDamage();
        dodge = saved.display().showDodge();
        text = saved.channel();
        limit = Integer.toString(saved.autoJoinLimit());
        long seconds = saved.seconds()>0 ? saved.seconds() : initialSeconds;
        timer = String.format(java.util.Locale.ROOT,"%02d:%02d",seconds/60,seconds%60);
        focus = 0;
        selectAll = true;
        confirming = false;
        dirty = true;
        error = "";
    }

    private void invalid() {
        error = tr("Укажите логин или ссылку twitch.tv/канал","Enter a login or twitch.tv/channel");
        dirty = true;
    }

    private void offline() {
        chat.close();
        var next = new ChatSettings(saved.channel(),saved.english(),false,saved.seconds(),saved.autoJoinLimit(),saved.display());
        try {
            next.save(file);
            saved = next;
            error = "";
        } catch (IOException e) {
            System.err.println("Cannot save settings: "+e.getMessage());
            error = tr("Офлайн. Не удалось сохранить настройки","Offline. Cannot save settings");
        }
        dirty = true;
    }

    private void apply(boolean connect,boolean stayOpen) {
        if (!limit.matches("[0-9]{1,2}") || Integer.parseInt(limit)>30) {
            error = tr("Лимит автовхода — от 0 до 30","Auto-join limit must be 0 to 30");
            focus = 2;
            selectAll = dirty = true;
            return;
        }
        String name;
        try {
            name = text.isBlank() && !connect ? "" : Irc.channel(text);
        } catch (IllegalArgumentException ex) {
            invalid();
            return;
        }
        try {
            int value = HorrorCycle.parseTimer(timer);
            if (value<demo.minimumSeconds()) throw new IllegalArgumentException();
            var next = new ChatSettings(name,english,connect,value,Integer.parseInt(limit),new Overlay.Settings(damage,dodge));
            next.save(file);
            demo.autoJoinLimit(next.autoJoinLimit());
            if (connect && (!name.equals(saved.channel()) || chat.state()!=TwitchChat.State.LIVE))
                chat.connect(name);
            if (value!=saved.seconds()) demo.timer(value);
            saved = next;
            overlay.settings(next.display());
            demo.language(english);
            open = stayOpen;
            reset();
        } catch (IllegalArgumentException ex) {
            error = tr("Таймер в секундах или ММ:СС. Минимум ","Use seconds or MM:SS. Minimum ")
                +demo.minimumSeconds()+tr(" с"," s");
            focus = 1;
            selectAll = dirty = true;
        } catch (IOException e) {
            System.err.println("Cannot save settings: "+e.getMessage());
            error = tr("Не удалось сохранить настройки","Cannot save settings");
            dirty = true;
        }
    }

    private void toggle() { open = !open; reset(); }

    @Override public boolean touchDown(int sx,int sy,int pointer,int key) {
        if (key!=Input.Buttons.LEFT) return false;
        var p = viewport.unproject(new Vector2(sx,sy));
        if (p.x>=GEAR_X && p.x<=GEAR_X+GEAR_SIZE && p.y>=GEAR_X && p.y<=GEAR_X+GEAR_SIZE) {
            toggle();
            return true;
        }
        if (!open) return false;
        int x = Math.round((p.x-260)*2), y = Math.round((375-p.y)*2);
        dirty = true;
        if (x<0 || x>560 || y<0 || y>600 || (x>505 && y<55)) {
            toggle();
        } else if (confirming) {
            if (y>=328 && y<=374) {
                if (x>=40 && x<=270) confirming = false;
                else if (x>=290 && x<=520) {
                    demo.resetHeroes();
                    toggle();
                }
            }
        } else if (x>=26 && x<=534) {
            if (y>=90 && y<=132) focus = 0;
            else if (y>=144 && y<=186) {
                if (x<=274) apply(true,true);
                if (x>=286) offline();
            } else if (y>=254 && y<302 && x>=384) english = x>=459;
            else if (y>=302 && y<350) focus = 1;
            else if (y>=350 && y<400) focus = 2;
            else if (y>=400 && y<448) damage = !damage;
            else if (y>=448 && y<496) dodge = !dodge;
            else if (y>=530 && y<=576) {
                if (x<=274) confirming = true;
                if (x>=286) apply(saved.enabled() && chat.state()!=TwitchChat.State.OFF,false);
            }
            selectAll = true;
        }
        return true;
    }

    private boolean ctrl() {
        return Gdx.input.isKeyPressed(Input.Keys.CONTROL_LEFT) || Gdx.input.isKeyPressed(Input.Keys.CONTROL_RIGHT);
    }

    private void edit(String value) {
        int end = Math.min(focus==0 ? 128 : 12,value.length());
        if (focus==0) text = value.substring(0,end);
        else if (focus==1) timer = value.substring(0,end);
        else limit = value.substring(0,end);
        selectAll = false;
        error = "";
        dirty = true;
    }

    @Override public boolean keyDown(int key) {
        if (open && confirming && key==Input.Keys.ESCAPE) {
            confirming = false;
            dirty = true;
            return true;
        }
        if (key==Input.Keys.F2 || (open && key==Input.Keys.ESCAPE)) { toggle(); return true; }
        if (!open || confirming) return false;
        if (ctrl() && key==Input.Keys.V) {
            String pasted = Gdx.app.getClipboard().getContents();
            if (pasted!=null) edit(pasted.strip().replaceAll("[\\r\\n]",""));
        } else if (ctrl() && key==Input.Keys.A) selectAll = true;
        else if (key==Input.Keys.TAB) { focus = (focus+1)%3; selectAll = true; }
        else if (key==Input.Keys.ENTER) apply(focus==0 ? !text.isBlank() : saved.enabled(),focus==0);
        else if (key==Input.Keys.BACKSPACE || key==Input.Keys.DEL) {
            String current = focus==0 ? text : focus==1 ? timer : limit;
            edit(selectAll ? "" : current.substring(0,Math.max(0,current.length()-1)));
        }
        dirty = true;
        return true;
    }

    @Override public boolean keyTyped(char c) {
        if (!open || confirming || Character.isISOControl(c) || ctrl()) return false;
        if (focus==1 && !Character.isDigit(c) && c!=':') return true;
        if (focus==2 && !Character.isDigit(c)) return true;
        edit((selectAll ? "" : focus==0 ? text : focus==1 ? timer : limit)+c);
        return true;
    }

    private String status(TwitchChat.State state) {
        return switch (state) {
            case OFF -> tr("Оффлайн","Offline");
            case CONNECTING -> tr("Подключение…","Connecting…");
            case RETRY -> tr("Нет связи · повтор…","Offline · retrying…");
            case REJECTED -> tr("Канал недоступен","Channel unavailable");
            case LIVE -> tr("Подключено к ","Connected to ")+saved.channel();
        };
    }

    private static final Color FIELD = new Color(46,41,53), MUTED = new Color(198,190,180),
        RED = new Color(242,132,117), GREEN = new Color(143,216,163);
    private static final Font BODY = new Font("Dialog",Font.BOLD,16);
    private Graphics2D canvas(BufferedImage image) {
        var g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(INK);
        g.fillRoundRect(0,0,image.getWidth(),image.getHeight(),14,14);
        g.setColor(GOLD);
        g.drawRoundRect(0,0,image.getWidth()-1,image.getHeight()-1,14,14);
        g.setFont(BODY);
        return g;
    }

    private static void center(Graphics2D g,String label,int x,int y,int w,int h) {
        var fm = g.getFontMetrics();
        g.drawString(label,x+(w-fm.stringWidth(label))/2,y+(h-fm.getHeight())/2+fm.getAscent());
    }

    private static void button(Graphics2D g,String label,int x,int y,int w,int h,Color color,boolean filled) {
        g.setColor(filled ? color : FIELD);
        g.fillRoundRect(x,y,w,h,10,10);
        g.setColor(color);
        g.drawRoundRect(x,y,w,h,10,10);
        g.setColor(filled ? INK : color);
        center(g,label,x,y,w,h);
    }

    private Texture gear() {
        var image = new BufferedImage(56,56,BufferedImage.TYPE_INT_ARGB);
        var g = canvas(image);
        g.translate(28,28);
        for (int i=0;i<8;i++) {
            g.fillRoundRect(-3,-17,6,9,2,2);
            g.rotate(Math.PI/4);
        }
        g.fillOval(-13,-13,26,26);
        g.setColor(INK);
        g.fillOval(-6,-6,12,12);
        g.dispose();
        return Overlay.upload(image);
    }

    private void field(Graphics2D g,int id,String value,int x,int y,int w) {
        g.setColor(FIELD);
        g.fillRoundRect(x,y,w,40,9,9);
        if (focus==id) {
            g.setColor(GOLD);
            g.drawRoundRect(x,y,w,40,9,9);
        }
        g.setClip(x+10,y,w-20,40);
        String line = value.isEmpty() && id==0 ? "twitch.tv/…   (Ctrl+V)" : value;
        int width = g.getFontMetrics().stringWidth(line);
        int start = id==0 ? x+Math.min(14,w-15-width) : x+(w-width)/2;
        if (focus==id && selectAll && !value.isEmpty()) {
            g.setColor(new Color(95,76,122));
            g.fillRect(start-2,y+8,width+4,24);
        }
        g.setColor(value.isEmpty() ? MUTED : Color.WHITE);
        g.drawString(line,start,y+26);
        if (focus==id && !selectAll) g.drawLine(start+width+1,y+10,start+width+1,y+30);
        g.setClip(null);
    }

    private void switchRow(Graphics2D g,int y,String label,boolean on) {
        g.setColor(Color.WHITE);
        g.drawString(label,28,y+6);
        g.setColor(on ? GREEN : MUTED);
        g.fillRoundRect(478,y-14,56,28,28,28);
        g.setColor(INK);
        g.fillOval(on ? 509 : 481,y-11,22,22);
    }

    private Texture panel(TwitchChat.State state) {
        var image = new BufferedImage(560,600,BufferedImage.TYPE_INT_ARGB);
        var g = canvas(image);
        g.setFont(BODY.deriveFont(24f));
        center(g,"×",504,8,48,42);
        if (confirming) {
            g.translate(0,50);
            g.setColor(RED);
            center(g,tr("Сбросить персонажей?","Reset all heroes?"),0,132,560,44);
            g.setFont(BODY);
            g.setColor(Color.WHITE);
            center(g,tr("Все живые герои погибнут и потеряют прогресс.","All living heroes will die and lose their progress."),0,192,560,30);
            center(g,tr("Подключение к чату не изменится.","Chat connection will stay unchanged."),0,224,560,30);
            button(g,tr("Отмена","Cancel"),40,278,230,46,GOLD,false);
            button(g,tr("Сбросить всех","Reset everyone"),290,278,230,46,RED,true);
        } else {
            g.drawString(tr("Настройки","Settings"),26,40);
            g.setFont(BODY.deriveFont(14f));
            g.setColor(MUTED);
            g.drawString(tr("Канал Twitch","Twitch channel"),27,78);
            g.setFont(BODY);
            field(g,0,text,26,90,508);
            button(g,tr("Подключиться","Connect"),26,144,248,42,GOLD,false);
            button(g,tr("Офлайн","Offline"),286,144,248,42,GOLD,false);
            String connection = tr("Текущий статус: ","Current status: ")+status(state);
            if (g.getFontMetrics().stringWidth(connection)>506) g.setFont(BODY.deriveFont(14f));
            g.setColor(state==TwitchChat.State.LIVE ? GREEN :
                state==TwitchChat.State.REJECTED ? RED : GOLD);
            center(g,connection,26,195,508,44);
            g.setFont(BODY);
            g.translate(0,50);
            g.setColor(FIELD.brighter());
            g.drawLine(26,198,534,198);
            g.setColor(Color.WHITE);
            g.drawString(tr("Язык","Language"),28,234);
            button(g,"RU",384,210,72,36,GOLD,!english);
            button(g,"EN",462,210,72,36,GOLD,english);
            g.setColor(Color.WHITE);
            g.drawString(tr("Таймер босса","Boss timer"),28,282);
            g.setFont(BODY.deriveFont(Font.PLAIN,14f));
            g.setColor(MUTED);
            g.drawString(tr("секунды или ММ:СС","seconds or MM:SS"),190,282);
            g.setFont(BODY);
            field(g,1,timer,384,256,150);
            g.setColor(Color.WHITE);
            g.drawString(tr("Лимит автовхода","Auto-join limit"),28,332);
            g.setColor(MUTED);
            g.setFont(BODY.deriveFont(Font.PLAIN,14f));
            g.drawString("0 – 30",190,332);
            g.setFont(BODY);
            field(g,2,limit,384,306,150);
            g.translate(0,50);
            switchRow(g,324,tr("Показывать урон","Show damage"),damage);
            switchRow(g,372,tr("Показывать уворот","Show dodge"),dodge);
            g.setFont(BODY.deriveFont(14f));
            g.setColor(RED);
            center(g,error,0,391,560,32);
            g.setFont(BODY);
            button(g,tr("Сброс героев","Reset heroes"),26,430,248,46,RED,false);
            button(g,tr("Применить","Apply"),286,430,248,46,GOLD,true);
        }
        g.dispose();
        return Overlay.upload(image);
    }

    void draw(SpriteBatch batch) {
        if (button==null) button = gear();
        batch.draw(button,GEAR_X,GEAR_X,GEAR_SIZE,GEAR_SIZE);
        if (open) {
            var state = chat.state();
            if (dirty || shown!=state) {
                if (panel!=null) panel.dispose();
                panel = panel(state);
                shown = state;
                dirty = false;
            }
            batch.draw(panel,260,75,280,300);
        }
    }

    @Override public void close() {
        chat.close();
        Gdx.input.setInputProcessor(null);
        if (button!=null) button.dispose();
        if (panel!=null) panel.dispose();
    }
}
