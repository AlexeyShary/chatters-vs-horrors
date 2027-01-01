package io.github.alexsh.chattersvshorrors.twitch;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class IrcTest {
    private static String line(int id,String text) {
        return "@display-name=Кот;id="+id+";mod=0 :login!login@host PRIVMSG #alex :"+text;
    }

    @Test void linksAndChannelIsolation() {
        for (String value : List.of("alex"," #Alex ","https://www.twitch.tv/Alex/","twitch.tv/alex"))
            assertEquals("alex",Irc.channel(value));
        for (String value : List.of("","../alex","alex\r\nJOIN #bad","https://twitch.tv.evil/alex","alex/videos"))
            assertThrows(IllegalArgumentException.class,() -> Irc.channel(value));
        var irc = new Irc();
        assertTrue(irc.parse("other",line(1,"hi")).isEmpty());
        assertTrue(irc.parse("alex",line(1,"hi").replace("id=1","id=")).isEmpty());
        assertTrue(irc.parse("alex",line(1,"hi").replace("Кот","")).isEmpty());
        assertTrue(irc.parse("alex",line(1,"hi").replace("PRIVMSG","NOTICE")).isEmpty());
        assertEquals(new Irc.Input("Кот",Irc.Action.FISH),irc.parse("alex",line(1,"  !CvH_Fish  ")).orElseThrow());
        assertEquals(Irc.Action.CHAT,irc.parse("alex",line(2,"!cvh_join now")).orElseThrow().action());
        for (var a : List.of(Irc.Action.JOIN,Irc.Action.HUNT,Irc.Action.DRINK))
            assertEquals(a,irc.parse("alex",line(5+a.ordinal(),"!cvh_"+a)).orElseThrow().action());
    }

    @Test void boundedDeduplicationAcrossDeliveries() {
        var irc = new Irc();
        for (int i=0;i<4096;i++) assertTrue(irc.parse("alex",line(i,"hi")).isPresent());
        assertTrue(irc.parse("alex",line(0,"!cvh_join")).isEmpty());
        assertTrue(irc.parse("alex",line(4096,"hi")).isPresent());
        assertTrue(irc.parse("alex",line(0,"hi")).isPresent());
    }
}
