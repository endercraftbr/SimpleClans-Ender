package net.sacredlabyrinth.phaed.simpleclans;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class HelperTagTest {

    @Test
    void stripTagPreservesCasingAndRemovesColors() {
        assertEquals("HDT", Helper.stripTag("&eHDT"));
        assertEquals("HdT", Helper.stripTag("HdT"));
        assertEquals("hdt", Helper.stripTag("hdt"));
    }

    @Test
    void tagKeyIsCaseInsensitive() {
        assertEquals("hdt", Helper.tagKey("HDT"));
        assertEquals("hdt", Helper.tagKey("HdT"));
        assertEquals("hdt", Helper.tagKey("&eHDT"));
    }

    @Test
    void cleanTagDelegatesToStripTag() {
        assertEquals("HDT", Helper.cleanTag("&eHDT"));
    }

    @Test
    void setColorTagSyncsPlainTag() {
        Clan clan = new Clan();
        clan.setColorTag("&eHDT");
        assertEquals("HDT", clan.getTag());
        assertEquals("HDT", Helper.stripTag(clan.getColorTag()));
    }

    @Test
    void allyCheckIsCaseInsensitive() {
        Clan clan = new Clan();
        clan.setPackedAllies("hdt");

        assertTrue(clan.isAlly("HDT"));
        assertTrue(clan.isAlly("HdT"));
    }
}
