package io.github.alexsh.chattersvshorrors;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import io.github.alexsh.chattersvshorrors.navigation.BossBattle;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import io.github.alexsh.chattersvshorrors.events.EventData;
import io.github.alexsh.chattersvshorrors.navigation.Demo;
import io.github.alexsh.chattersvshorrors.navigation.HorrorCycle;

import java.awt.*;
import java.awt.font.LineBreakMeasurer;
import java.awt.font.TextAttribute;
import java.awt.font.TextLayout;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import com.badlogic.gdx.utils.JsonReader;
import java.text.AttributedString;
import java.util.*;
import java.util.List;

final class Overlay {
    record Settings(boolean showDamage,boolean showDodge) {
        static Settings load(Path file) {
            if (Files.notExists(file)) return new Settings(true,true);
            try {
                var json = new JsonReader().parse(Files.readString(file));
                if (!json.isObject()) throw new IllegalArgumentException("Expected object");
                for (String key : List.of("showDamage","showDodge"))
                    if (json.has(key) && !json.get(key).isBoolean()) throw new IllegalArgumentException(key+" must be boolean");
                return new Settings(json.getBoolean("showDamage",true),json.getBoolean("showDodge",true));
            } catch (Exception ex) {
                throw new IllegalArgumentException(file+": "+ex.getMessage(),ex);
            }
        }

        String text(long damage,boolean en) {
            if (damage==0) return showDodge ? (en ? "Dodge" : "Уворот") : null;
            return showDamage ? Long.toString(damage) : null;
        }
    }

    private Settings settings;

    void settings(Settings value) {
        settings = value;
        previous = null;
        displayedSeconds = -1;
        displayed = null;
    }
    private final Map<String,Texture> floating = new HashMap<>();
    private static final int LABEL_HEIGHT = 40, BAR_Y = 30;
    private static final float HEIGHT = LABEL_HEIGHT/2f;
    private static final float BOSS_LEFT = 6.5f, BOSS_TOP = WorldMap.HEIGHT-6;
    private static final int PANEL_WIDTH = 440, PANEL_HEIGHT = 350;
    private static final Font LABEL = new Font("Dialog",Font.BOLD,11);
    private static final Font BODY = new Font("Dialog",Font.PLAIN,13);
    private static final Color INK = new Color(18,16,24,235);
    private static final Color GOLD = new Color(206,171,104);
    private final Map<String,TextureRegion[]> sheets = new HashMap<>();
    private record Playback(Demo.Flash flash,long started) {}
    private final List<Playback> active = new ArrayList<>();
    private long observed = -1;
    private final Map<Demo.Label,Texture> labels = new HashMap<>();
    private Texture panel;
    private Texture timer;
    private Texture health;
    private BossBattle.View displayed;
    private final ShapeRenderer shapes = new ShapeRenderer();
    private long displayedSeconds = -1;
    private boolean red;
    private List<String> previous;

    Overlay(EventData data,List<Texture> textures,Settings settings) {
        this.settings = settings;
        for (var effect : data.effects().values()) {
            var texture = new Texture(new FileHandle(effect.sheet().toFile()));
            textures.add(texture);
            sheets.put(effect.id(),TextureRegion.split(texture,texture.getWidth()/effect.frames(),texture.getHeight())[0]);
        }
    }

    static Texture upload(BufferedImage image) {
        var pixels = new Pixmap(image.getWidth(),image.getHeight(),Pixmap.Format.RGBA8888);
        try {
            var bytes = pixels.getPixels();
            for (int y=0;y<image.getHeight();y++) for (int x=0;x<image.getWidth();x++) {
                int argb = image.getRGB(x,y);
                bytes.put((byte)(argb>>16)).put((byte)(argb>>8)).put((byte)argb).put((byte)(argb>>>24));
            }
            bytes.flip();
            var texture = new Texture(pixels);
            texture.setFilter(Texture.TextureFilter.Linear,Texture.TextureFilter.Linear);
            return texture;
        } finally {
            pixels.dispose();
        }
    }

    private static Graphics2D graphics(BufferedImage image,Font font) {
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setFont(font);
        return g;
    }

    private static int width(String text) {
        return (int)Math.ceil(LABEL.getStringBounds(text,new java.awt.font.FontRenderContext(null,true,false)).getWidth());
    }

    private static void outlined(Graphics2D g,String text,int x,int y,Color color) {
        g.setColor(INK);
        for (int dx=-1;dx<=1;dx++) for (int dy=-1;dy<=1;dy++)
            g.drawString(text,x+dx,y+dy);
        g.setColor(color);
        g.drawString(text,x,y);
    }

    private static void skull(Graphics2D g,int x,int y) {
        g.setColor(INK);
        g.fillRoundRect(x,y,11,9,5,5);
        g.fillRect(x+2,y+7,7,4);
        g.setColor(new Color(235,196,255));
        g.fillRoundRect(x+1,y+1,9,7,4,4);
        g.fillRect(x+3,y+7,5,3);
        g.setColor(INK);
        g.fillRect(x+2,y+4,3,2);
        g.fillRect(x+6,y+4,3,2);
        g.fillRect(x+5,y+6,1,1);
        g.fillRect(x+4,y+9,1,1);
        g.fillRect(x+6,y+9,1,1);
    }

    private static int statusWidth(Demo.Label label) {
        return (label.corrupted() ? 14 : 0)+36+width("Lvl "+label.level());
    }

    static int barX(Demo.Label label,int width) {
        return (width-statusWidth(label))/2+(label.corrupted() ? 14 : 0);
    }

    static BufferedImage label(Demo.Label label) {
        int width = Math.max(statusWidth(label),Math.max(width(label.nick()),width(label.description())))+6;
        var image = new BufferedImage(width,LABEL_HEIGHT,BufferedImage.TYPE_INT_ARGB);
        var g = graphics(image,LABEL);
        outlined(g,label.nick(),(width-width(label.nick()))/2,11,Color.WHITE);
        outlined(g,label.description(),(width-width(label.description()))/2,24,new Color(255,235,195));
        int x = barX(label,width);
        if (label.corrupted()) skull(g,x-14,BAR_Y-2);
        g.setColor(INK);
        g.fillRect(x,BAR_Y,32,7);
        g.setColor(new Color(95,222,128));
        g.fillRect(x+1,BAR_Y+1,(int)Math.round(30d*label.hp()/label.maxHp()),5);
        outlined(g,"Lvl "+label.level(),x+36,37,Color.WHITE);
        g.dispose();
        return image;
    }

    private static Texture popup(String text) {
        var image = new BufferedImage(width(text)+8,17,BufferedImage.TYPE_INT_ARGB);
        var g = graphics(image,LABEL);
        outlined(g,text,4,12,Character.isDigit(text.charAt(0)) ? new Color(255,119,87) : Color.CYAN);
        g.dispose();
        return upload(image);
    }

    static BufferedImage journal(List<String> lines,boolean english) {
        var image = new BufferedImage(PANEL_WIDTH,PANEL_HEIGHT,BufferedImage.TYPE_INT_ARGB);
        var g = graphics(image,BODY);
        g.setColor(new Color(18,16,24,191));
        g.fillRoundRect(0,0,PANEL_WIDTH-1,PANEL_HEIGHT-1,12,12);
        g.setColor(GOLD);
        g.drawRoundRect(0,0,PANEL_WIDTH-1,PANEL_HEIGHT-1,12,12);
        g.drawString(english ? "Event log" : "Журнал событий",12,20);
        g.drawLine(12,28,PANEL_WIDTH-13,28);
        g.setClip(10,34,PANEL_WIDTH-20,PANEL_HEIGHT-42);
        g.setColor(new Color(255,249,230));
        int y = PANEL_HEIGHT-14;
        for (int i=lines.size()-1;i>=0 && y>=34;i--) {
            var layouts = new ArrayList<TextLayout>();
            for (String part : lines.get(i).split("\\R",-1)) {
                var text = new AttributedString(part.isEmpty() ? " " : part);
                text.addAttribute(TextAttribute.FONT,BODY);
                var measure = new LineBreakMeasurer(text.getIterator(),g.getFontRenderContext());
                while (measure.getPosition()<text.getIterator().getEndIndex())
                    layouts.add(measure.nextLayout(PANEL_WIDTH-26));
            }
            if (i<lines.size()-1 && y-(layouts.size()-1)*16<46) break;
            for (var layout : layouts.reversed()) {
                layout.draw(g,13,y);
                y -= 16;
            }
            y -= 4;
        }
        g.dispose();
        return image;
    }

    static String countdown(long seconds,boolean english) {
        return (english ? "Boss arrives in: " : "До появления босса: ")
            + String.format(Locale.ROOT,"%02d:%02d",seconds/60,seconds%60);
    }

    private void drawTimer(SpriteBatch batch,HorrorCycle.Snapshot cycle,boolean english) {
        if (cycle.remainingTicks()==0) return;
        boolean alert = cycle.phase()==HorrorCycle.Phase.ALERT;
        if (timer==null || displayedSeconds!=cycle.seconds() || red!=alert) {
            if (timer!=null) timer.dispose();
            displayedSeconds = cycle.seconds();
            red = alert;
            String text = countdown(displayedSeconds,english);
            Font font = LABEL.deriveFont(19f);
            int width = (int)Math.ceil(font.getStringBounds(text,
                new java.awt.font.FontRenderContext(null,true,false)).getWidth())+32;
            var image = new BufferedImage(width,38,BufferedImage.TYPE_INT_ARGB);
            var g = graphics(image,font);
            var color = red ? new Color(255,87,75) : GOLD;
            g.setColor(new Color(18,16,24,213));
            g.fillRoundRect(0,0,width-1,37,12,12);
            g.setColor(color);
            g.drawRoundRect(0,0,width-1,37,12,12);
            outlined(g,text,(width-g.getFontMetrics().stringWidth(text))/2,26,red ? color : new Color(255,235,195));
            g.dispose();
            timer = upload(image);
        }
        float w = timer.getWidth()/2f;
        batch.draw(timer,BOSS_LEFT,BOSS_TOP-19,w,19);
    }

    private void drawHealth(SpriteBatch batch,BossBattle.View boss,TextureRegion portrait) {
        if (displayed==null || displayed.hp()!=boss.hp() || displayed.maxHp()!=boss.maxHp()
            || !displayed.name().equals(boss.name())) {
            if (health!=null) health.dispose();
            var image = new BufferedImage(440,100,BufferedImage.TYPE_INT_ARGB);
            var g = graphics(image,LABEL.deriveFont(18f));
            g.setColor(INK);
            g.fillRoundRect(0,0,439,99,12,12);
            g.setColor(GOLD);
            g.drawRoundRect(0,0,439,99,12,12);
            g.setColor(new Color(55,31,50));
            g.fillRoundRect(6,6,82,88,10,10);
            g.translate(90,22);
            outlined(g,boss.name(),12,22,new Color(255,235,195));
            String hp = boss.hp()+" / "+boss.maxHp();
            outlined(g,hp,337-g.getFontMetrics().stringWidth(hp),22,Color.WHITE);
            g.setColor(new Color(73,24,28));
            g.fillRect(12,30,326,12);
            int width = (int)Math.ceil(326d*boss.hp()/boss.maxHp());
            g.setColor(new Color(193,40,52));
            g.fillRect(12,30,width,12);
            g.setColor(new Color(255,103,87));
            g.fillRect(12,30,width,3);
            g.dispose();
            health = upload(image);
            displayed = boss;
        }
        float left = BOSS_LEFT, bottom = BOSS_TOP-50;
        batch.draw(health,left,bottom,220,50);
        float scale = Math.min(40f/portrait.getRegionWidth(),44f/portrait.getRegionHeight());
        float w = portrait.getRegionWidth()*scale, h = portrait.getRegionHeight()*scale;
        batch.draw(portrait,left+23.5f-w/2,bottom+25-h/2,w,h);
    }

    void telegraph(SpriteBatch batch,Demo.Frame frame) {
        var warning = frame.cycle().boss().warning();
        float fraction = Math.clamp((System.nanoTime()-frame.published())/100_000_000f,0f,1f);
        float progress = (frame.tick()-warning.start()+fraction)/warning.attack().warning();
        float radius = (float)warning.attack().radius();
        batch.end();
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA,GL20.GL_ONE_MINUS_SRC_ALPHA);
        shapes.setProjectionMatrix(batch.getProjectionMatrix());
        shapes.begin(ShapeRenderer.ShapeType.Filled);
        for (var center : warning.centers()) {
            float x = (float)center.x(), y = (float)center.y();
            shapes.setColor(191/255f,38/255f,43/255f,(46+64*progress)/255f);
            shapes.circle(x,y,radius,96);
            shapes.setColor(1,.44f,.34f,.92f);
            ring(x,y,radius,1);
            shapes.setColor(1,.83f,.58f,.96f);
            ring(x,y,radius-2,progress);
        }
        shapes.end();
        Gdx.gl.glDisable(GL20.GL_BLEND);
        batch.begin();
    }

    private void ring(float x,float y,float radius,float fraction) {
        if (radius<=0) return;
        float px = x, py = y+radius;
        for (int i=1;i<=Math.ceil(96*fraction);i++) {
            double angle = 2*Math.PI*Math.min(fraction,i/96d);
            float nx = x+radius*(float)Math.sin(angle), ny = y+radius*(float)Math.cos(angle);
            shapes.rectLine(px,py,nx,ny,1);
            px = nx;
            py = ny;
        }
    }

    void draw(SpriteBatch batch,Demo.Frame frame,boolean english,long now,TextureRegion portrait) {
        double fraction = Math.clamp((System.nanoTime()-frame.published())/100_000_000d,0,1);
        for (var flash : frame.flashes()) {
            if (flash.tick()>observed) active.add(new Playback(flash,now));
        }
        observed = frame.tick();
        for (var it = active.iterator(); it.hasNext();) {
            var playback = it.next();
            var flash = playback.flash();
            var effect = flash.effect();
            int index = effect.frame((now-playback.started())/1_000_000_000d);
            if (index<0) {
                it.remove();
                continue;
            }
            var region = sheets.get(effect.id())[index];
            batch.draw(region,(float)flash.left(region.getRegionWidth()),(float)flash.bottom());
        }
        labels.entrySet().removeIf(entry -> {
            if (frame.labels().containsValue(entry.getKey())) return false;
            entry.getValue().dispose();
            return true;
        });
        if (frame.cycle().phase()!=HorrorCycle.Phase.BATTLE) {
            for (var label : frame.labels().values()) labels.computeIfAbsent(label,l -> upload(label(l)));
            for (var actor : frame.actors()) {
                var pos = actor.position(fraction);
                var texture = labels.get(frame.labels().get(actor.id()));
                float w = texture.getWidth()/2f;
                batch.draw(texture,(float)pos.x()-w/2,(float)pos.y()+26,w,HEIGHT);
            }
        }
        for (var hit : frame.combat().hits()) {
            String text = settings.text(hit.damage(),english);
            if (text==null) continue;
            var texture = floating.computeIfAbsent(text,Overlay::popup);
            float age = (float)(frame.tick()-hit.tick()+fraction)/10;
            float w = texture.getWidth()*.7f;
            batch.setColor(1,1,1,Math.min(1,4*(1-age)));
            batch.draw(texture,(float)hit.feet().x()-w/2,(float)hit.feet().y()+9+age*12,w,12);
            batch.setColor(1,1,1,1);
        }
        if (frame.cycle().boss()!=null) drawHealth(batch,frame.cycle().boss(),portrait);
        else drawTimer(batch,frame.cycle(),english);
        if (previous!=frame.messages()) {
            if (panel!=null) panel.dispose();
            panel = upload(journal(frame.messages(),english));
            previous = frame.messages();
        }
        float width = PANEL_WIDTH/2f, height = PANEL_HEIGHT/2f;
        batch.draw(panel,WorldMap.WIDTH-6.5f-width,WorldMap.HEIGHT-6-height,width,height);
    }

    void dispose() {
        floating.values().forEach(Texture::dispose);
        floating.clear();
        shapes.dispose();
        if (health!=null) health.dispose();
        if (timer!=null) timer.dispose();
        labels.values().forEach(Texture::dispose);
        labels.clear();
        if (panel!=null) panel.dispose();
        panel = null;
    }
}
