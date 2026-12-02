package wardrobe.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class SlugsTest {
    private static final Pattern SHAPE = Pattern.compile("[a-z0-9]+(-[a-z0-9]+)*");

    @Test
    void russianNameIsTransliterated() {
        assertEquals("belaya-rubashka", Slugs.next("Белая рубашка", Set.of()));
    }

    @Test
    void kazakhLettersAreTransliterated() {
        assertEquals("kyzyl-koylek", Slugs.next("Қызыл көйлек", Set.of()));
        assertEquals("agnouuhi", Slugs.next("ӘҒҢӨҰҮҺІ", Set.of()));
    }

    @Test
    void everyCyrillicLetterFollowsTheTable() {
        assertEquals("abvgdeezhziyklmnop", Slugs.next("абвгдеёжзийклмноп", Set.of()));
        assertEquals("rstufkhtschshshchyeyuya", Slugs.next("рстуфхцчшщъыьэюя", Set.of()));
    }

    @Test
    void latinNameLosesPunctuationAndExtraSpaces() {
        assertEquals("navy-trousers", Slugs.next("Navy  Trousers!!", Set.of()));
        assertEquals("shirt-2024", Slugs.next("--Shirt, 2024--", Set.of()));
    }

    @Test
    void nameWithNothingUsableBecomesItem() {
        assertEquals("item", Slugs.next("  ", Set.of()));
        assertEquals("item", Slugs.next("★★★", Set.of()));
        assertEquals("item", Slugs.next("", Set.of()));
        assertEquals("item", Slugs.next("ъь", Set.of()));
    }

    @Test
    void emojiAndOtherAlphabetsBecomeHyphens() {
        assertEquals("red-dress", Slugs.next("red 👗 dress", Set.of()));
        assertEquals("caf-noir", Slugs.next("café noir", Set.of()));
    }

    @Test
    void longNameIsCutWithoutTrailingHyphen() {
        String name = "abcdefghi ".repeat(6); // 60 characters
        String id = Slugs.next(name, Set.of());
        assertTrue(id.length() <= Slugs.MAX_LENGTH, id);
        assertFalse(id.endsWith("-"), id);
        assertEquals("abcdefghi-abcdefghi-abcdefghi-abcdefghi", id);
    }

    @Test
    void takenIdGetsTheFirstFreeSuffix() {
        assertEquals("white-shirt-3", Slugs.next("White shirt", Set.of("white-shirt", "white-shirt-2")));
        assertEquals("white-shirt-2", Slugs.next("White shirt", Set.of("white-shirt", "white-shirt-3")));
        assertEquals("item-2", Slugs.next("★", Set.of("item")));
    }

    @Test
    void takenFortyCharacterBaseIsShortenedForTheSuffix() {
        String base = "a".repeat(40);
        String id = Slugs.next(base, Set.of(base));
        assertEquals("a".repeat(38) + "-2", id);
        assertTrue(id.length() <= Slugs.MAX_LENGTH);
    }

    @Test
    void shortenedBaseDropsAHyphenLeftAtTheCut() {
        String base = "a".repeat(37) + "-bc"; // 40 characters; cut to 38 ends in a hyphen
        assertEquals(40, base.length());
        String id = Slugs.next(base, Set.of(base));
        assertEquals("a".repeat(37) + "-2", id);
        assertTrue(SHAPE.matcher(id).matches(), id);
    }

    @Test
    void sameInputGivesSameId() {
        Set<String> taken = Set.of("belaya-rubashka");
        assertEquals(Slugs.next("Белая рубашка", taken), Slugs.next("Белая рубашка", taken));
    }

    @Test
    void everyResultHasTheIdShape() {
        List<String> names = List.of("Белая рубашка", "Қызыл көйлек", "Navy  Trousers!!", "  ", "★★★",
                "abcdefghi ".repeat(6), "-a-", "Ёлка №5", "x".repeat(41), "a b".repeat(30), "ТӨМЕН-ЖАҚ");
        for (String name : names) {
            String plain = Slugs.next(name, Set.of());
            String suffixed = Slugs.next(name, Set.of(plain));
            for (String id : List.of(plain, suffixed)) {
                assertTrue(SHAPE.matcher(id).matches(), name + " → " + id);
                assertTrue(id.length() <= Slugs.MAX_LENGTH, name + " → " + id);
            }
        }
    }
}
