package io.github.alexsh.chattersvshorrors;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import io.github.alexsh.chattersvshorrors.events.EventData;
import io.github.alexsh.chattersvshorrors.events.Attempt;
import io.github.alexsh.chattersvshorrors.navigation.Demo;

import java.awt.*;
import java.awt.font.LineBreakMeasurer;
import java.awt.font.TextAttribute;
import java.awt.font.TextLayout;
import java.awt.image.BufferedImage;
import java.text.AttributedString;
import java.util.*;
import java.util.List;

final class Overlay {
    private static final int PANEL_WIDTH = 452, PANEL_HEIGHT = 348;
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
    private List<String> previous;
    private Demo.Frame layoutFrame;
    private final Map<Integer,java.awt.geom.Point2D.Float> campLabels = new HashMap<>();
    private final Map<Integer,Texture> campNumbers = new HashMap<>();

    Overlay(EventData data,List<Texture> textures) {
        for (var effect : data.effects().values()) {
            var texture = new Texture(new FileHandle(effect.sheet().toFile()));
            textures.add(texture);
            sheets.put(effect.id(),TextureRegion.split(texture,texture.getWidth()/effect.frames(),texture.getHeight())[0]);
        }
    }

    private static Texture upload(BufferedImage image) {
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

    private static Texture campNumber(int id) {
        var image = new BufferedImage(20,14,BufferedImage.TYPE_INT_ARGB);
        var g = graphics(image,LABEL);
        String text = Integer.toString(id);
        g.setColor(INK);
        g.fillRoundRect(0,0,20,14,5,5);
        g.setColor(Color.WHITE);
        g.drawString(text,(20-g.getFontMetrics().stringWidth(text))/2,11);
        g.dispose();
        return upload(image);
    }

    static BufferedImage label(Demo.Label label) {
        int width = (int)Math.ceil(LABEL.getStringBounds(label.text(),
            new java.awt.font.FontRenderContext(null,true,false)).getWidth())+8;
        var image = new BufferedImage(width,23,BufferedImage.TYPE_INT_ARGB);
        var g = graphics(image,LABEL);
        g.setColor(INK);
        for (int dx=-1;dx<=1;dx++) for (int dy=-1;dy<=1;dy++)
            g.drawString(label.text(),4+dx,12+dy);
        g.setColor(Color.WHITE);
        g.drawString(label.text(),4,12);
        g.setColor(INK);
        g.fillRect(width/2-16,16,32,7);
        g.setColor(new Color(95,222,128));
        g.fillRect(width/2-15,17,(int)Math.round(30d*label.hp()/label.maxHp()),5);
        g.dispose();
        return image;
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

    // Keep names readable around a crowded camp. Health bars stay over the actors too.
    private void layoutCamp(Demo.Frame frame) {
        if (layoutFrame==frame) return;
        layoutFrame = frame;
        campLabels.clear();
        var resting = frame.actors().stream()
            .filter(a -> frame.labels().get(a.id()).state()==Attempt.State.RESTING)
            .sorted(Comparator.comparingDouble(a -> a.feet().x())).toList();
        if (resting.size()<7) return;
        int split = resting.size()/2;
        float left = (float)resting.getFirst().feet().x()-14;
        float right = (float)resting.getLast().feet().x()+14;
        float center = (float)resting.stream().mapToDouble(a -> a.feet().y()).average().orElseThrow()+12;
        for (boolean west : new boolean[]{true,false}) {
            var column = new ArrayList<>(west ? resting.subList(0,split) : resting.subList(split,resting.size()));
            column.sort(Comparator.comparingDouble(a -> a.feet().y()));
            float height = 13*column.size();
            float y = Math.clamp(Math.round(center-height/2),0,WorldMap.HEIGHT-height);
            for (var actor : column) {
                float w = labels.get(frame.labels().get(actor.id())).getWidth()/2f;
                float x = Math.clamp(west ? left-w : right,0,WorldMap.WIDTH-w);
                campLabels.put(actor.id(),new java.awt.geom.Point2D.Float(x,y));
                y += 13;
            }
        }
    }

    void draw(SpriteBatch batch,Demo.Frame frame,boolean english,long now) {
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
        for (var label : frame.labels().values()) labels.computeIfAbsent(label,l -> upload(label(l)));
        layoutCamp(frame);
        var occupied = new ArrayList<java.awt.geom.Rectangle2D.Float>();
        for (var actor : frame.actors()) {
            var state = frame.labels().get(actor.id()).state();
            if (state==Attempt.State.FISHING || state==Attempt.State.CELEBRATING)
                occupied.add(new java.awt.geom.Rectangle2D.Float((float)actor.feet().x()-10,
                    (float)actor.feet().y()-1,20,26));
        }
        for (var actor : frame.actors()) {
            var pos = actor.position(fraction);
            var texture = labels.get(frame.labels().get(actor.id()));
            float w = texture.getWidth()/2f;
            var side = campLabels.get(actor.id());
            if (side!=null) {
                batch.draw(texture,side.x,side.y,w,11.5f);
                var number = campNumbers.computeIfAbsent(actor.id(),Overlay::campNumber);
                batch.draw(number,(float)pos.x()-5,(float)pos.y()+27,10,7);
                batch.draw(texture,(float)pos.x()-5,(float)pos.y()+24,10,3,
                    texture.getWidth()/2-16,16,32,7,false,false);
                continue;
            }
            float x = Math.clamp((float)pos.x()-w/2,0,WorldMap.WIDTH-w);
            float y = Math.min((float)pos.y()+26,WorldMap.HEIGHT-12);
            var box = new java.awt.geom.Rectangle2D.Float(x,y,w,11.5f);
            // Stagger stationary neighbours without making labels jump as paths cross.
            var state = frame.labels().get(actor.id()).state();
            if (state==Attempt.State.FISHING || state==Attempt.State.CELEBRATING) {
                // Allow a second stack below the pier, keeping both rows of fishers visible.
                search: for (int row=0;row<6;row++) {
                    for (int shift=0;shift<=4;shift++) {
                        int step = (shift+1)/2;
                        box.x = Math.clamp(x+(shift%2==0 ? step : -step)*w/4,0,WorldMap.WIDTH-w);
                        box.y = y+12*row;
                        if (box.y<=WorldMap.HEIGHT-12 && occupied.stream().noneMatch(box::intersects)) break search;
                        box.y = (float)pos.y()-14-12*row;
                        if (box.y>=0 && occupied.stream().noneMatch(box::intersects)) break search;
                        box.setRect(x,y,w,11.5f);
                    }
                }
                occupied.add(box);
            } else if (!actor.walking()) {
                for (int row=0;row<3 && y+12*row<=WorldMap.HEIGHT-12;row++) {
                    box.y = y+12*row;
                    if (occupied.stream().noneMatch(box::intersects)) break;
                }
                occupied.add(box);
            }
            batch.draw(texture,box.x,box.y,w,11.5f);
        }
        if (previous!=frame.messages()) {
            if (panel!=null) panel.dispose();
            panel = upload(journal(frame.messages(),english));
            previous = frame.messages();
        }
        float width = PANEL_WIDTH/2f, height = PANEL_HEIGHT/2f;
        batch.draw(panel,WorldMap.WIDTH-6.5f-width,WorldMap.HEIGHT-6-height,width,height);
    }

    void dispose() {
        campNumbers.values().forEach(Texture::dispose);
        campNumbers.clear();
        labels.values().forEach(Texture::dispose);
        labels.clear();
        if (panel!=null) panel.dispose();
        panel = null;
    }
}
