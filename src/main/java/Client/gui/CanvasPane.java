package Client.gui;

import common.stored.Route;
import javafx.animation.*;
import javafx.geometry.Insets;
import javafx.scene.Cursor;
import javafx.scene.Group;
import javafx.scene.control.*;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.*;
import javafx.scene.text.*;
import javafx.util.Duration;

import java.util.*;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * Визуализация маршрутов с pan (перетаскивание) и zoom (колесо мыши).
 *
 * Архитектура:
 *   CanvasPane (Pane)
 *     ├── world (Group) — все маршруты; трансформируется при pan/zoom
 *     ├── infoPop (VBox) — popup с инфо; фиксирован на экране
 *     └── controls (VBox) — кнопки ⌂ + − ; фиксированы вверху-справа
 *
 * Анимации:
 *   Добавление  — Scale 0→1 + Fade 0→1 (объект «вырастает» из точки)
 *   Удаление    — Scale 1→0 + Fade 1→0
 *   Перемещение — TranslateTransition к новой позиции
 */
public class CanvasPane extends Pane {

    // Масштаб координат маршрута → мировые пиксели
    private static final double CS   = 12.0;
    // Центр мирового пространства
    private static final double WCX  = 800.0;
    private static final double WCY  = 600.0;

    // ── Pan / Zoom state ─────────────────────────────────────────────────────
    private double offsetX = 0, offsetY = 0;   // текущий сдвиг world
    private double scale   = 1.0;              // текущий масштаб world
    private double dragStartX, dragStartY;     // точка начала перетаскивания

    // ── Сцена-граф ──────────────────────────────────────────────────────────
    private final Group world   = new Group();
    private final VBox  infoPop = buildInfoPopup();

    // ── Данные ───────────────────────────────────────────────────────────────
    private final Map<Integer, Group> nodes   = new LinkedHashMap<>();
    private final Map<Integer, Route> current = new LinkedHashMap<>();

    private Group  selectedNode  = null;
    private Consumer<Route> onEditRequest = r -> {};

    // ────────────────────────────────────────────────────────────────────────

    public CanvasPane() {
        setStyle("-fx-background-color: #111827;");
        setMinSize(200, 200);

        getChildren().addAll(world, infoPop, buildControls());

        initPan();
        initZoom();

        // Центрируем world при первом реальном размере панели
        widthProperty().addListener((o, ov, nv) -> {
            if (ov.doubleValue() < 1 && nv.doubleValue() > 1) centerWorld();
        });
        heightProperty().addListener((o, ov, nv) -> {
            if (ov.doubleValue() < 1 && nv.doubleValue() > 1) centerWorld();
        });
    }

    public void setOnEditRequest(Consumer<Route> h) { onEditRequest = h; }

    // ── Обновление коллекции (вызывается из Platform.runLater) ──────────────

    public void updateRoutes(List<Route> newRoutes) {
        Map<Integer, Route> newMap = newRoutes.stream()
                .collect(Collectors.toMap(Route::getId, r -> r));

        // Удаляем исчезнувшие
        new ArrayList<>(current.keySet()).stream()
                .filter(id -> !newMap.containsKey(id))
                .forEach(this::animateRemove);

        // Добавляем / обновляем
        for (Route r : newRoutes) {
            int    id = r.getId();
            double cx = worldX(r.getCoordinates().getX());
            double cy = worldY(r.getCoordinates().getY());

            if (nodes.containsKey(id)) {
                Route old = current.get(id);
                // Пересобираем узел при любом изменении данных (имя, дистанция, owner,
                // координаты и т.п.) — не только при смене позиции
                if (!visuallyEqual(old, r)) {
                    rebuildNode(r, cx, cy);
                }
                current.put(id, r);
            } else {
                animateAdd(r, cx, cy);
                current.put(id, r);
            }
        }
    }

    /**
     * Сравниваем все визуально значимые поля маршрута.
     * Возвращает true только если ничего не изменилось.
     */
    private boolean visuallyEqual(Route a, Route b) {
        return a.getName().equals(b.getName())
            && a.getDistance()  == b.getDistance()
            && a.getOwner().equals(b.getOwner())
            && !posChanged(a, b);
    }

    /**
     * Перестраивает визуальный узел маршрута «на месте»:
     * - Новый узел появляется с кратким мерцанием (сигнал об изменении).
     * - Если сменились координаты — анимирует перемещение к новой позиции.
     */
    private void rebuildNode(Route route, double newCx, double newCy) {
        int   id   = route.getId();
        Group oldG = nodes.get(id);
        if (oldG == null) return;

        // Стартовая позиция = текущая позиция старого узла
        double startX = oldG.getLayoutX() + oldG.getTranslateX();
        double startY = oldG.getLayoutY() + oldG.getTranslateY();

        // Строим новый узел на старом месте (без рывка)
        Group newG = buildNode(route, startX, startY);
        newG.setOpacity(0.3);

        // Заменяем в сцене-граф сохраняя Z-порядок
        int idx = world.getChildren().indexOf(oldG);
        if (idx >= 0) world.getChildren().set(idx, newG);
        else          world.getChildren().add(0, newG);
        nodes.put(id, newG);

        // Мерцание-подтверждение изменения
        FadeTransition flash = new FadeTransition(Duration.millis(250), newG);
        flash.setToValue(1.0);

        // Если позиция тоже сменилась — плавно едем к новой
        boolean moved = Math.abs(startX - newCx) > 0.5 || Math.abs(startY - newCy) > 0.5;
        if (moved) {
            TranslateTransition tt = new TranslateTransition(Duration.millis(450), newG);
            tt.setToX(newCx - startX);
            tt.setToY(newCy - startY);
            tt.setInterpolator(Interpolator.EASE_BOTH);
            tt.setOnFinished(e -> {
                newG.setLayoutX(newCx);
                newG.setLayoutY(newCy);
                newG.setTranslateX(0);
                newG.setTranslateY(0);
            });
            new ParallelTransition(flash, tt).play();
        } else {
            flash.play();
        }
    }

    // ── Анимации ─────────────────────────────────────────────────────────────

    private void animateAdd(Route route, double cx, double cy) {
        Group g = buildNode(route, cx, cy);
        nodes.put(route.getId(), g);
        world.getChildren().add(0, g);  // под остальными узлами

        g.setScaleX(0); g.setScaleY(0); g.setOpacity(0);
        new ParallelTransition(g, scale01(g, 1, 380), fade01(g, 1, 380)).play();
    }

    private void animateRemove(int id) {
        Group g = nodes.remove(id);
        current.remove(id);
        if (g == null) return;

        ParallelTransition pt = new ParallelTransition(g, scale01(g, 0, 280), fade01(g, 0, 280));
        pt.setOnFinished(e -> world.getChildren().remove(g));
        pt.play();
    }

    private void animateMove(Group g, double toX, double toY) {
        TranslateTransition tt = new TranslateTransition(Duration.millis(450), g);
        tt.setToX(toX - g.getLayoutX());
        tt.setToY(toY - g.getLayoutY());
        tt.setInterpolator(Interpolator.EASE_BOTH);
        tt.setOnFinished(e -> {
            g.setLayoutX(g.getLayoutX() + g.getTranslateX());
            g.setLayoutY(g.getLayoutY() + g.getTranslateY());
            g.setTranslateX(0);
            g.setTranslateY(0);
        });
        tt.play();
    }

    // ── Построение узла маршрута ─────────────────────────────────────────────

    private Group buildNode(Route route, double cx, double cy) {
        Color  color  = ColorManager.forOwner(route.getOwner());
        double radius = Math.max(10, Math.min(10 + Math.sqrt(route.getDistance()), 30));

        // Стрелка from → to (если есть)
        Group arrow = buildArrow(route, color);

        // Основной кружок
        Circle circle = new Circle(0, 0, radius, color);
        circle.setStroke(color.brighter());
        circle.setStrokeWidth(2);
        circle.setOpacity(0.88);
        circle.setCursor(Cursor.HAND);

        // Метка
        Text label = new Text(route.getName());
        label.setFill(Color.web("#e9ecef"));
        label.setFont(Font.font("System", FontWeight.BOLD, 11));
        label.setLayoutX(-label.prefWidth(-1) / 2);
        label.setLayoutY(radius + 14);
        label.setCursor(Cursor.HAND);

        Group g = new Group(arrow, circle, label);
        g.setLayoutX(cx);
        g.setLayoutY(cy);

        // Hover подсветка
        circle.setOnMouseEntered(e -> circle.setOpacity(1.0));
        circle.setOnMouseExited(e  -> circle.setOpacity(0.88));

        // Клик — показать popup (consume чтобы не начать drag)
        circle.setOnMouseClicked(e -> { e.consume(); showInfo(route, g, e.getSceneX(), e.getSceneY()); });
        label.setOnMouseClicked(e  -> { e.consume(); showInfo(route, g, e.getSceneX(), e.getSceneY()); });

        // Краткий tooltip
        Tooltip tip = new Tooltip(
                "#" + route.getId() + "  " + route.getName() +
                "\n" + LocaleManager.get("col.distance") + ": " +
                        LocaleManager.formatNumber(route.getDistance()) +
                "\n" + LocaleManager.get("col.owner") + ": " + route.getOwner());
        Tooltip.install(circle, tip);

        return g;
    }

    private Group buildArrow(Route route, Color color) {
        if (route.getTo() == null) return new Group();

        double tx = (route.getTo().getX() - route.getFrom().getX()) * CS * 0.35;
        double ty = -(route.getTo().getY() - route.getFrom().getY()) * CS * 0.35;

        // Ограничиваем длину стрелки
        double len = Math.sqrt(tx * tx + ty * ty);
        if (len > 80) { tx = tx / len * 80; ty = ty / len * 80; }

        Line line = new Line(0, 0, tx, ty);
        line.setStroke(color.deriveColor(0, 1, 1.4, 0.5));
        line.setStrokeWidth(1.5);
        line.getStrokeDashArray().addAll(4d, 4d);

        Polygon head = arrowHead(tx, ty, 8);
        head.setFill(color.deriveColor(0, 1, 1.4, 0.5));

        return new Group(line, head);
    }

    // ── Popup информации ─────────────────────────────────────────────────────

    private VBox buildInfoPopup() {
        VBox box = new VBox(5);
        box.setPadding(new Insets(12));
        box.setStyle("-fx-background-color: #2d3347; -fx-background-radius: 8; " +
                     "-fx-border-color: #4A9EFF; -fx-border-radius: 8; -fx-border-width: 1;");
        box.setVisible(false);
        box.setManaged(false);
        box.setMaxWidth(265);
        return box;
    }

    private void showInfo(Route route, Group source, double sceneX, double sceneY) {
        if (selectedNode == source && infoPop.isVisible()) { hideInfo(); return; }
        selectedNode = source;
        infoPop.getChildren().clear();

        Label title = new Label("Route #" + route.getId());
        title.setTextFill(Color.web("#4A9EFF"));
        title.setFont(Font.font("System", FontWeight.BOLD, 13));

        infoPop.getChildren().addAll(
                title,
                row(LocaleManager.get("col.name"),    route.getName()),
                row(LocaleManager.get("col.distance"), LocaleManager.formatNumber(route.getDistance())),
                row(LocaleManager.get("col.owner"),   route.getOwner()),
                row(LocaleManager.get("col.created"), LocaleManager.formatDateTime(route.getCreationDate())),
                row(LocaleManager.get("edit.from.title"), fmtLoc(route.getFrom())),
                row(LocaleManager.get("edit.to.title"),
                        route.getTo() != null ? fmtLoc(route.getTo()) : "—")
        );

        Button editBtn = new Button(LocaleManager.get("cmd.update"));
        editBtn.setStyle("-fx-background-color: #4A9EFF; -fx-text-fill: white; " +
                         "-fx-background-radius: 5; -fx-padding: 4 10;");
        editBtn.setOnAction(ev -> { hideInfo(); onEditRequest.accept(route); });
        infoPop.getChildren().add(editBtn);

        infoPop.setVisible(true);
        infoPop.setManaged(true);

        // Переводим scene-координаты в координаты панели
        double lx = sceneToLocal(sceneX, sceneY).getX() + 14;
        double ly = sceneToLocal(sceneX, sceneY).getY() + 14;
        infoPop.setLayoutX(Math.min(lx, getWidth()  - 280));
        infoPop.setLayoutY(Math.min(ly, getHeight() - 230));
        infoPop.toFront();
    }

    private void hideInfo() {
        infoPop.setVisible(false);
        infoPop.setManaged(false);
        selectedNode = null;
    }

    /** Строка popup с выделяемым текстом. */
    private TextField row(String key, String val) {
        TextField tf = new TextField(key + ": " + val);
        tf.setEditable(false);
        tf.setFocusTraversable(false);
        tf.setStyle("-fx-background-color: transparent; -fx-border-color: transparent; " +
                    "-fx-text-fill: #adb5bd; -fx-font-size: 12; -fx-padding: 0;");
        tf.setPrefWidth(240);
        return tf;
    }

    // ── Кнопки управления (фиксированы на экране) ───────────────────────────

    private VBox buildControls() {
        Button btnReset   = ctrlBtn("⌂", LocaleManager.get("canvas.btn.reset"));
        Button btnZoomIn  = ctrlBtn("+", LocaleManager.get("canvas.btn.zoom_in"));
        Button btnZoomOut = ctrlBtn("−", LocaleManager.get("canvas.btn.zoom_out"));

        btnReset.setOnAction(e  -> centerWorld());
        btnZoomIn.setOnAction(e -> applyZoom(1.25, getWidth() / 2, getHeight() / 2));
        btnZoomOut.setOnAction(e-> applyZoom(0.80, getWidth() / 2, getHeight() / 2));

        VBox box = new VBox(4, btnReset, btnZoomIn, btnZoomOut);
        box.setStyle("-fx-padding: 8;");
        box.setPickOnBounds(false);

        // Крепим к правому краю при изменении размера
        widthProperty().addListener((o, ov, nv) -> box.setLayoutX(nv.doubleValue() - 48));
        box.setLayoutY(8);
        return box;
    }

    private Button ctrlBtn(String text, String tip) {
        Button b = new Button(text);
        b.setTooltip(new Tooltip(tip));
        b.setStyle("-fx-background-color: rgba(45,51,71,0.85); -fx-text-fill: #e9ecef; " +
                   "-fx-background-radius: 6; -fx-padding: 5 10; -fx-font-size: 15; " +
                   "-fx-font-weight: bold; -fx-border-color: #3d4460; -fx-border-radius: 6;");
        b.setMinWidth(36);
        return b;
    }

    // ── Инициализация pan ────────────────────────────────────────────────────

    private void initPan() {
        setCursor(Cursor.OPEN_HAND);

        setOnMousePressed(e -> {
            // Не начинаем drag если клик попал на маршрут (там consume)
            setCursor(Cursor.CLOSED_HAND);
            dragStartX = e.getX() - offsetX;
            dragStartY = e.getY() - offsetY;
            if (e.getTarget() == this) hideInfo();
        });

        setOnMouseDragged(e -> {
            offsetX = e.getX() - dragStartX;
            offsetY = e.getY() - dragStartY;
            world.setTranslateX(offsetX);
            world.setTranslateY(offsetY);
        });

        setOnMouseReleased(e -> setCursor(Cursor.OPEN_HAND));
    }

    // ── Инициализация zoom ───────────────────────────────────────────────────

    private void initZoom() {
        setOnScroll((ScrollEvent e) -> {
            applyZoom(e.getDeltaY() > 0 ? 1.12 : 0.89, e.getX(), e.getY());
            e.consume();
        });
    }

    private void applyZoom(double factor, double pivotX, double pivotY) {
        double newScale = Math.max(0.1, Math.min(6.0, scale * factor));
        double realF    = newScale / scale;
        scale   = newScale;
        offsetX = pivotX - realF * (pivotX - offsetX);
        offsetY = pivotY - realF * (pivotY - offsetY);

        world.setScaleX(scale);
        world.setScaleY(scale);
        world.setTranslateX(offsetX);
        world.setTranslateY(offsetY);
    }

    private void centerWorld() {
        scale   = 1.0;
        offsetX = getWidth()  / 2 - WCX;
        offsetY = getHeight() / 2 - WCY;
        world.setScaleX(1.0);
        world.setScaleY(1.0);
        world.setTranslateX(offsetX);
        world.setTranslateY(offsetY);
    }

    // ── Координатная система ─────────────────────────────────────────────────

    /** route.coordinates.x → мировые пиксели */
    private double worldX(double cx) { return WCX + cx * CS; }

    /** route.coordinates.y → мировые пиксели (ось Y инвертирована) */
    private double worldY(double cy) { return WCY - cy * CS; }

    private boolean posChanged(Route a, Route b) {
        return Math.abs(a.getCoordinates().getX() - b.getCoordinates().getX()) > 0.001
            || Math.abs(a.getCoordinates().getY() - b.getCoordinates().getY()) > 0.001;
    }

    // ── Утилиты ──────────────────────────────────────────────────────────────

    private String fmtLoc(common.stored.Location loc) {
        return String.format("(%s, %s, %s) %s",
                LocaleManager.formatNumber(loc.getX()),
                LocaleManager.formatNumber(loc.getY()),
                LocaleManager.formatNumber(loc.getZ()),
                loc.getName());
    }

    private Polygon arrowHead(double tx, double ty, double size) {
        double a = Math.atan2(ty, tx);
        return new Polygon(
                tx, ty,
                tx + size * Math.cos(a + Math.toRadians(150)),
                ty + size * Math.sin(a + Math.toRadians(150)),
                tx + size * Math.cos(a - Math.toRadians(150)),
                ty + size * Math.sin(a - Math.toRadians(150)));
    }

    private ScaleTransition scale01(Group g, double to, int ms) {
        ScaleTransition st = new ScaleTransition(Duration.millis(ms), g);
        st.setToX(to); st.setToY(to);
        st.setInterpolator(Interpolator.EASE_OUT);
        return st;
    }

    private FadeTransition fade01(Group g, double to, int ms) {
        FadeTransition ft = new FadeTransition(Duration.millis(ms), g);
        ft.setToValue(to);
        return ft;
    }
}
