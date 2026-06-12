package Client.gui;

import java.text.NumberFormat;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.*;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ListCell;

/**
 * Централизованный менеджер локализации.
 * Слушатели перерисовки UI добавляются через addListener() и вызываются при смене языка.
 */
public class LocaleManager {

    public static final Locale RU    = new Locale("ru");
    public static final Locale BE    = new Locale("be");
    public static final Locale IT    = Locale.ITALIAN;
    public static final Locale ES_HN = new Locale("es", "HN");

    /** Список поддерживаемых локалей в порядке отображения в выпадающем списке. */
    public static final List<Locale> SUPPORTED = List.of(RU, BE, IT, ES_HN);

    /** Человекочитаемые названия локалей для UI. */
    public static final Map<Locale, String> LOCALE_NAMES = Map.of(
            RU,    "Русский",
            BE,    "Беларускі",
            IT,    "Italiano",
            ES_HN, "Español (Honduras)"
    );

    private static Locale         current = RU;
    private static ResourceBundle bundle  = load(RU);

    private static final List<Runnable> listeners = new ArrayList<>();

    // ── Получение строки ────────────────────────────────────────────────────

    public static String get(String key) {
        try {
            return bundle.getString(key);
        } catch (MissingResourceException e) {
            return "[" + key + "]";
        }
    }

    // ── Форматирование чисел ────────────────────────────────────────────────

    public static String formatNumber(double value) {
        return NumberFormat.getInstance(current).format(value);
    }

    // ── Форматирование даты/времени ─────────────────────────────────────────

    public static String formatDateTime(ZonedDateTime zdt) {
        if (zdt == null) return "-";
        DateTimeFormatter fmt = DateTimeFormatter
                .ofLocalizedDateTime(FormatStyle.SHORT)
                .withLocale(current);
        return zdt.format(fmt);
    }

    // ── Смена локали ────────────────────────────────────────────────────────

    public static void setLocale(Locale locale) {
        current = locale;
        bundle  = load(locale);
        listeners.forEach(Runnable::run);
    }

    public static Locale getCurrent() { return current; }

    /** Зарегистрировать слушателя, который вызовется при смене языка. */
    public static void addListener(Runnable r) {
        listeners.add(r);
    }

    public static void removeListener(Runnable r) {
        listeners.remove(r);
    }

    // ── Фабрика ComboBox выбора языка ────────────────────────────────────────

    /**
     * Создаёт правильно стилизованный ComboBox выбора локали.
     * Решает проблему невидимого текста в тёмной теме через setButtonCell().
     * Текущая локаль отмечена галочкой ✓ в выпадающем списке.
     *
     * @param onChanged дополнительный колбэк после смены локали (может быть null)
     */
    public static ComboBox<String> buildLangComboBox(Runnable onChanged) {
        ComboBox<String> box = new ComboBox<>();
        SUPPORTED.forEach(loc -> box.getItems().add(LOCALE_NAMES.get(loc)));
        box.setValue(LOCALE_NAMES.get(getCurrent()));

        // Button cell — то что показывается когда список закрыт.
        // Без явного setButtonCell() тёмная тема может скрыть текст (белый на белом).
        box.setButtonCell(langCell(false));

        // Ячейки выпадающего списка с галочкой у активной локали
        box.setCellFactory(lv -> langCell(true));

        box.setStyle(
            "-fx-background-color: #2d3347; " +
            "-fx-border-color: #3d4460; " +
            "-fx-border-radius: 4;");

        box.setOnAction(e -> {
            int idx = box.getSelectionModel().getSelectedIndex();
            if (idx < 0 || idx >= SUPPORTED.size()) return;
            setLocale(SUPPORTED.get(idx));
            // Обновляем button cell чтобы он показывал новое значение
            box.setButtonCell(langCell(false));
            box.setValue(LOCALE_NAMES.get(getCurrent()));
            if (onChanged != null) onChanged.run();
        });

        return box;
    }

    /** Создаёт ListCell для ComboBox выбора языка. */
    private static ListCell<String> langCell(boolean inDropdown) {
        return new ListCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) { setText(null); setStyle(""); return; }
                boolean isCurrent = item.equals(LOCALE_NAMES.get(getCurrent()));
                setText(inDropdown ? (isCurrent ? "✓  " + item : "    " + item) : item);
                // Нижняя граница на каждой ячейке создаёт одинаковые разделители
                // между всеми элементами (без неё некоторые пары выглядят без разделителя)
                setStyle(
                    "-fx-text-fill: " + (isCurrent && inDropdown ? "#4A9EFF" : "#e9ecef") + "; " +
                    "-fx-background-color: #2d3347; " +
                    "-fx-border-color: transparent transparent #3d4460 transparent; " +
                    "-fx-border-width: 0 0 1 0; " +
                    "-fx-padding: 5 8 4 8;");
            }
        };
    }



    private static ResourceBundle load(Locale locale) {
        return ResourceBundle.getBundle("i18n.messages", locale);
    }
}
