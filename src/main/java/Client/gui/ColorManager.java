package Client.gui;

import javafx.scene.paint.Color;

import java.util.HashMap;
import java.util.Map;

/** Назначает каждому владельцу уникальный цвет (стабильно в рамках сессии). */
public class ColorManager {

    private static final Color[] PALETTE = {
        Color.web("#4A9EFF"), // синий
        Color.web("#FF6B6B"), // красный
        Color.web("#51CF66"), // зелёный
        Color.web("#FFD43B"), // жёлтый
        Color.web("#CC5DE8"), // фиолетовый
        Color.web("#FF922B"), // оранжевый
        Color.web("#20C997"), // бирюзовый
        Color.web("#F06595"), // розовый
    };

    private static final Map<String, Color> cache     = new HashMap<>();
    private static       int                nextIndex = 0;

    public static synchronized Color forOwner(String owner) {
        return cache.computeIfAbsent(owner, k -> PALETTE[nextIndex++ % PALETTE.length]);
    }

    /** Возвращает цвет в hex-формате для CSS. */
    public static String toHex(Color c) {
        return String.format("#%02X%02X%02X",
                (int) (c.getRed()   * 255),
                (int) (c.getGreen() * 255),
                (int) (c.getBlue()  * 255));
    }
}
