package Client.gui;

import common.stored.CArgs;
import common.stored.Response;
import common.stored.Route;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.text.*;
import javafx.stage.Stage;

import java.util.*;
import java.util.stream.Collectors;

/** Главное окно приложения: таблица, canvas, панель команд. */
public class MainWindow {

    private final Stage         stage;
    private final ClientService svc;

    // Таблица
    private final ObservableList<Route> tableData = FXCollections.observableArrayList();
    private TableView<Route>            tableView;
    private TextField                   filterField;
    private ComboBox<String>            sortColumn;
    private Button                      sortAsc;
    private boolean                     sortDescending = false; // направление сортировки

    // Canvas
    private CanvasPane canvasPane;

    // Статус
    private Label statusLabel;
    private Label userLabel;

    // Локаль
    private ComboBox<String> langBox;

    // Все локализуемые метки (список Runnable, которые обновляются при смене языка)
    private final List<Runnable> locBindings = new ArrayList<>();

    // Текущие маршруты (до фильтрации)
    private List<Route> allRoutes = new ArrayList<>();

    public MainWindow(Stage stage, ClientService svc) {
        this.stage = stage;
        this.svc   = svc;
    }

    public void show() {
        stage.setTitle(LocaleManager.get("main.title"));

        BorderPane root = new BorderPane();
        root.setStyle("-fx-background-color: #111827;");

        root.setTop(buildTopBar());
        root.setCenter(buildCenter());
        root.setRight(buildCommandPanel());
        root.setBottom(buildStatusBar());

        Scene scene = new Scene(root, 1400, 820);
        stage.setScene(scene);
        stage.show();

        // Подписка на обновления коллекции
        svc.addRoutesListener(this::onRoutesUpdate);

        // Обновление UI при смене локали.
        // Сохраняем ссылку на тот же метод, чтобы потом снять подписку при logout.
        LocaleManager.addListener(this::applyLocale);
    }

    /** Выход из аккаунта: снимает подписки и возвращает к окну авторизации. */
    private void doLogout() {
        // Снимаем listener локали чтобы не накапливались при повторных входах
        LocaleManager.removeListener(this::applyLocale);
        svc.removeRoutesListener(this::onRoutesUpdate);
        GuiApp.logout();
    }

    // ── Верхняя панель ────────────────────────────────────────────────────────

    private HBox buildTopBar() {
        Label appTitle = new Label(LocaleManager.get("main.title"));
        appTitle.setFont(Font.font("System", FontWeight.BOLD, 18));
        appTitle.setTextFill(Color.web("#4A9EFF"));
        locBindings.add(() -> appTitle.setText(LocaleManager.get("main.title")));

        userLabel = new Label(LocaleManager.get("main.user") + " " + svc.getLogin());
        userLabel.setTextFill(Color.web("#adb5bd"));
        locBindings.add(() -> userLabel.setText(LocaleManager.get("main.user") + " " + svc.getLogin()));

        // Переключатель языка
        langBox = LocaleManager.buildLangComboBox(null);

        // Кнопка «Выйти из аккаунта»
        Button logoutBtn = new Button(LocaleManager.get("main.btn.logout"));
        logoutBtn.setStyle(
            "-fx-background-color: #2d3347; -fx-text-fill: #ff6b6b; " +
            "-fx-background-radius: 6; -fx-padding: 6 14; " +
            "-fx-border-color: #ff6b6b55; -fx-border-radius: 6;");
        logoutBtn.setOnAction(e -> doLogout());
        locBindings.add(() -> logoutBtn.setText(LocaleManager.get("main.btn.logout")));

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox bar = new HBox(16, appTitle, spacer, userLabel, langBox, logoutBtn);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setPadding(new Insets(12, 16, 12, 16));
        bar.setStyle("-fx-background-color: #1e2330; -fx-border-color: #2d3347; " +
                     "-fx-border-width: 0 0 1 0;");
        return bar;

    }

    // ── Центральная область (таблица + canvas в TabPane) ──────────────────────

    private TabPane buildCenter() {
        TabPane tabs = new TabPane();
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        tabs.setStyle("-fx-background-color: #111827;");

        Tab tableTab = new Tab();
        tableTab.textProperty().set(LocaleManager.get("main.tab.table"));
        tableTab.setContent(buildTablePane());
        locBindings.add(() -> tableTab.setText(LocaleManager.get("main.tab.table")));

        Tab canvasTab = new Tab();
        canvasTab.textProperty().set(LocaleManager.get("main.tab.canvas"));
        canvasTab.setContent(buildCanvasPane());
        locBindings.add(() -> canvasTab.setText(LocaleManager.get("main.tab.canvas")));

        tabs.getTabs().addAll(tableTab, canvasTab);
        return tabs;
    }

    // ── Таблица ───────────────────────────────────────────────────────────────

    private VBox buildTablePane() {
        // ── Фильтр ───────────────────────────────────────────────────────────
        filterField = new TextField();
        filterField.setPromptText(LocaleManager.get("main.filter.prompt"));
        filterField.setStyle("-fx-background-color: #2d3347; -fx-text-fill: #e9ecef; " +
                             "-fx-border-color: #3d4460; -fx-border-radius: 4; " +
                             "-fx-background-radius: 4; -fx-prompt-text-fill: #6c757d;");
        filterField.textProperty().addListener((o, ov, nv) -> applyFilterSort());
        locBindings.add(() -> filterField.setPromptText(LocaleManager.get("main.filter.prompt")));

        // ── Сортировка ────────────────────────────────────────────────────────
        Label sortLbl = new Label(LocaleManager.get("main.sort.by"));
        sortLbl.setTextFill(Color.web("#adb5bd"));
        locBindings.add(() -> sortLbl.setText(LocaleManager.get("main.sort.by")));

        sortColumn = new ComboBox<>();
        sortColumn.setStyle("-fx-background-color: #2d3347; -fx-text-fill: #e9ecef;");
        sortColumn.setOnAction(e -> applyFilterSort());

        sortAsc = cmdBtn("↑ " + LocaleManager.get("main.sort.asc"), "#2d3347");
        sortAsc.setOnAction(e -> {
            sortDescending = !sortDescending;
            updateSortBtnLabel();
            applyFilterSort();
        });
        locBindings.add(this::updateSortBtnLabel);

        HBox filterBar = new HBox(8, filterField, sortLbl, sortColumn, sortAsc);
        filterBar.setAlignment(Pos.CENTER_LEFT);
        filterBar.setPadding(new Insets(8));
        HBox.setHgrow(filterField, Priority.ALWAYS);

        // ── Таблица ───────────────────────────────────────────────────────────
        tableView = new TableView<>(tableData);
        tableView.setStyle("-fx-background-color: #1e2330; -fx-text-fill: #e9ecef;");
        tableView.setPlaceholder(new Label(""));
        tableView.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        VBox.setVgrow(tableView, Priority.ALWAYS);

        buildColumns();

        // Двойной клик — редактирование
        tableView.setRowFactory(tv -> {
            TableRow<Route> row = new TableRow<>();
            row.setOnMouseClicked(e -> {
                if (e.getClickCount() == 2 && !row.isEmpty()) {
                    openEditDialog(row.getItem(), null);
                }
            });
            return row;
        });

        VBox pane = new VBox(filterBar, tableView);
        pane.setStyle("-fx-background-color: #111827;");
        return pane;
    }

    @SuppressWarnings("unchecked")
    private void buildColumns() {
        sortColumn.getItems().clear();

        tableView.getColumns().clear();
        List<TableColumn<Route, ?>> cols = new ArrayList<>();

        cols.add(col("col.id",         50,  r -> String.valueOf(r.getId())));
        cols.add(col("col.name",       120, Route::getName));
        cols.add(col("col.coord.x",    80,  r -> LocaleManager.formatNumber(r.getCoordinates().getX())));
        cols.add(col("col.coord.y",    80,  r -> LocaleManager.formatNumber(r.getCoordinates().getY())));
        cols.add(col("col.created",    140, r -> LocaleManager.formatDateTime(r.getCreationDate())));
        cols.add(col("col.from.name",  100, r -> r.getFrom().getName()));
        cols.add(col("col.from.x",     70,  r -> LocaleManager.formatNumber(r.getFrom().getX())));
        cols.add(col("col.from.y",     70,  r -> LocaleManager.formatNumber(r.getFrom().getY())));
        cols.add(col("col.from.z",     70,  r -> LocaleManager.formatNumber(r.getFrom().getZ())));
        cols.add(col("col.to.name",    100, r -> r.getTo() != null ? r.getTo().getName() : "—"));
        cols.add(col("col.to.x",       70,  r -> r.getTo() != null ? LocaleManager.formatNumber(r.getTo().getX()) : "—"));
        cols.add(col("col.to.y",       70,  r -> r.getTo() != null ? LocaleManager.formatNumber(r.getTo().getY()) : "—"));
        cols.add(col("col.to.z",       70,  r -> r.getTo() != null ? LocaleManager.formatNumber(r.getTo().getZ()) : "—"));
        cols.add(col("col.distance",   90,  r -> LocaleManager.formatNumber(r.getDistance())));
        cols.add(col("col.owner",      110, Route::getOwner));

        tableView.getColumns().addAll(cols);

        // Заполняем комбобокс сортировки теми же ключами
        String[] sortKeys = {"col.id","col.name","col.coord.x","col.coord.y",
                             "col.created","col.distance","col.owner"};
        Arrays.stream(sortKeys).map(LocaleManager::get).forEach(sortColumn.getItems()::add);
        if (!sortColumn.getItems().isEmpty()) sortColumn.getSelectionModel().selectFirst();

        // При смене языка перестраиваем заголовки и обновляем ячейки
        locBindings.add(() -> {
            cols.forEach(c -> {
                String key = (String) c.getUserData();
                if (key != null) c.setText(LocaleManager.get(key));
            });
            // Обновляем combobox сортировки
            String selected = sortColumn.getSelectionModel().getSelectedItem();
            sortColumn.getItems().clear();
            Arrays.stream(sortKeys).map(LocaleManager::get).forEach(sortColumn.getItems()::add);
            sortColumn.setValue(selected != null ? LocaleManager.get(sortKeys[0]) : null);
            tableView.refresh();
        });
    }

    /** Строит одну колонку таблицы с заданным ключом локализации и функцией извлечения значения. */
    private TableColumn<Route, String> col(String i18nKey, double prefW,
                                           java.util.function.Function<Route, String> extractor) {
        TableColumn<Route, String> c = new TableColumn<>(LocaleManager.get(i18nKey));
        c.setUserData(i18nKey);
        c.setPrefWidth(prefW);
        c.setCellValueFactory(p ->
                new javafx.beans.property.SimpleStringProperty(
                        p.getValue() != null ? extractor.apply(p.getValue()) : ""));
        c.setStyle("-fx-alignment: CENTER-LEFT;");
        return c;
    }

    // ── Canvas ────────────────────────────────────────────────────────────────

    private StackPane buildCanvasPane() {
        canvasPane = new CanvasPane();
        canvasPane.setOnEditRequest(route -> openEditDialog(route, null));

        StackPane sp = new StackPane(canvasPane);
        sp.setStyle("-fx-background-color: #111827;");
        canvasPane.prefWidthProperty().bind(sp.widthProperty());
        canvasPane.prefHeightProperty().bind(sp.heightProperty());
        return sp;
    }

    // ── Панель команд ─────────────────────────────────────────────────────────

    private ScrollPane buildCommandPanel() {
        VBox panel = new VBox(6);
        panel.setPadding(new Insets(12));
        panel.setStyle("-fx-background-color: #1e2330;");

        Label title = new Label(LocaleManager.get("cmd.panel.title"));
        title.setFont(Font.font("System", FontWeight.BOLD, 13));
        title.setTextFill(Color.web("#4A9EFF"));
        locBindings.add(() -> title.setText(LocaleManager.get("cmd.panel.title")));

        panel.getChildren().add(title);
        panel.getChildren().add(new Separator());

        // DONT_NEED_OBJECT
        panel.getChildren().add(sectionLabel("cmd.section.info"));
        addCmdBtn(panel, "cmd.info",    () -> runSimple("info"));
        addCmdBtn(panel, "cmd.history", () -> runSimple("history"));
        addCmdBtn(panel, "cmd.show",    () -> svc.triggerRefresh());

        panel.getChildren().add(sectionLabel("cmd.section.filter"));
        addCmdBtn(panel, "cmd.count_less",   this::cmdCountLess);
        addCmdBtn(panel, "cmd.print_desc",   () -> runSimple("print_descending"));
        addCmdBtn(panel, "cmd.print_field",  () -> runSimple("print_field_descending_distance"));

        panel.getChildren().add(sectionLabel("cmd.section.modify"));
        addCmdBtn(panel, "cmd.add",          this::cmdAdd);
        addCmdBtn(panel, "cmd.update",       this::cmdUpdate);
        addCmdBtn(panel, "cmd.remove_by_id", this::cmdRemoveById);
        addCmdBtn(panel, "cmd.clear",        this::cmdClear);

        panel.getChildren().add(sectionLabel("cmd.section.advanced"));
        addCmdBtn(panel, "cmd.add_if_max",     this::cmdAddIfMax);
        addCmdBtn(panel, "cmd.remove_greater", this::cmdRemoveGreater);
        addCmdBtn(panel, "cmd.execute_script", this::cmdExecuteScript);

        // Оборачиваем в ScrollPane чтобы нижняя кнопка не выходила за границу окна
        ScrollPane scroll = new ScrollPane(panel);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        scroll.setPrefWidth(225);
        scroll.setStyle(
            "-fx-background: #1e2330; " +
            "-fx-background-color: #1e2330; " +
            "-fx-border-color: #2d3347; " +
            "-fx-border-width: 0 0 0 1;");
        return scroll;
    }

    private Label sectionLabel(String key) {
        Label l = new Label(LocaleManager.get(key));
        l.setTextFill(Color.web("#6c757d"));
        l.setFont(Font.font("System", 11));
        VBox.setMargin(l, new Insets(6, 0, 0, 0));
        locBindings.add(() -> l.setText(LocaleManager.get(key)));
        return l;
    }

    private void addCmdBtn(VBox panel, String i18nKey, Runnable action) {
        Button b = cmdBtn(LocaleManager.get(i18nKey), "#2d3347");
        b.setMaxWidth(Double.MAX_VALUE);
        b.setOnAction(e -> action.run());
        locBindings.add(() -> b.setText(LocaleManager.get(i18nKey)));
        panel.getChildren().add(b);
    }

    // ── Строка состояния ──────────────────────────────────────────────────────

    private HBox buildStatusBar() {
        statusLabel = new Label(LocaleManager.get("main.status.connected"));
        statusLabel.setTextFill(Color.web("#51CF66"));
        locBindings.add(() -> statusLabel.setText(
                LocaleManager.get("main.status.connected") + " · " +
                LocaleManager.get("main.status.routes") + " " + allRoutes.size()));

        HBox bar = new HBox(statusLabel);
        bar.setPadding(new Insets(4, 12, 4, 12));
        bar.setStyle("-fx-background-color: #1e2330; -fx-border-color: #2d3347; " +
                     "-fx-border-width: 1 0 0 0;");
        return bar;
    }

    // ── Обновление данных (из фонового потока через Platform.runLater) ─────────

    private void onRoutesUpdate(List<Route> routes) {
        allRoutes = routes;
        applyFilterSort();
        canvasPane.updateRoutes(routes);
        statusLabel.setText(LocaleManager.get("main.status.connected") + " · " +
                            LocaleManager.get("main.status.routes") + " " + routes.size());
    }

    // ── Фильтрация и сортировка через Streams API ─────────────────────────────

    private void applyFilterSort() {
        String filter  = filterField.getText().toLowerCase(Locale.ROOT).trim();
        int    sortIdx = sortColumn.getSelectionModel().getSelectedIndex();

        // 1. Фильтрация через Stream
        List<Route> filtered = allRoutes.stream()
                .filter(r -> matchesFilter(r, filter))
                .collect(Collectors.toList());

        // 2. Сортировка через Stream (с учётом направления)
        Comparator<Route> cmp = getSortComparator(sortIdx);
        if (sortDescending) cmp = cmp.reversed();

        List<Route> sorted = filtered.stream()
                .sorted(cmp)
                .collect(Collectors.toList());

        tableData.setAll(sorted);
    }

    /** Обновляет текст кнопки в зависимости от текущего направления сортировки. */
    private void updateSortBtnLabel() {
        if (sortDescending) {
            sortAsc.setText("↓ " + LocaleManager.get("main.sort.desc"));
        } else {
            sortAsc.setText("↑ " + LocaleManager.get("main.sort.asc"));
        }
    }

    private boolean matchesFilter(Route r, String filter) {
        if (filter.isEmpty()) return true;
        return r.getName().toLowerCase().contains(filter)
                || r.getOwner().toLowerCase().contains(filter)
                || r.getFrom().getName().toLowerCase().contains(filter)
                || (r.getTo() != null && r.getTo().getName().toLowerCase().contains(filter))
                || String.valueOf(r.getId()).contains(filter)
                || String.valueOf(r.getDistance()).contains(filter);
    }

    private Comparator<Route> getSortComparator(int idx) {
        return switch (idx) {
            case 0  -> Comparator.comparingInt(Route::getId);
            case 1  -> Comparator.comparing(Route::getName, String.CASE_INSENSITIVE_ORDER);
            case 2  -> Comparator.comparingDouble(r -> r.getCoordinates().getX());
            case 3  -> Comparator.comparingDouble(r -> (double) r.getCoordinates().getY());
            case 4  -> Comparator.comparing(Route::getCreationDate);
            case 5  -> Comparator.comparingDouble(r -> (double) r.getDistance());
            case 6  -> Comparator.comparing(Route::getOwner, String.CASE_INSENSITIVE_ORDER);
            default -> Comparator.comparingInt(Route::getId);
        };
    }

    // ── Команды ───────────────────────────────────────────────────────────────

    private void runSimple(String cmd) {
        new Thread(() -> {
            try {
                Response r = svc.sendCommand(cmd);
                Platform.runLater(() -> {
                    if (r.success()) showInfo(r.message());
                    else             showError(r.message());
                });
            } catch (Exception e) {
                Platform.runLater(() -> showError(e.getMessage()));
            }
        }, "cmd-thread").start();
    }

    private void cmdAdd() {
        RouteEditDialog dlg = new RouteEditDialog(stage);
        dlg.showAdd();
        if (dlg.getResult() != null) {
            Route r = dlg.getResult();
            r.setOwner_unsafe(svc.getLogin());
            executeWithRoute("add", r);
        }
    }

    private void cmdUpdate() {
        Route selected = tableView.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showError(LocaleManager.get("cmd.error.select"));
            return;
        }
        openEditDialog(selected, null);
    }

    /** Открывает диалог редактирования; если idOverride != null — использует его. */
    public void openEditDialog(Route route, Integer idOverride) {
        int id = idOverride != null ? idOverride : route.getId();
        RouteEditDialog dlg = new RouteEditDialog(stage);
        dlg.showEdit(route);
        if (dlg.getResult() != null) {
            Route r = dlg.getResult();
            r.setOwner_unsafe(svc.getLogin());
            executeWithRoute("update " + id, r);
        }
    }

    private void cmdRemoveById() {
        TextInputDialog dlg = inputDialog(LocaleManager.get("input.id"), "");
        dlg.showAndWait().ifPresent(idStr -> {
            try { Integer.parseInt(idStr.trim()); } catch (NumberFormatException ex) {
                showError(LocaleManager.get("edit.error.number")); return;
            }
            runSimpleWithArg("remove_by_id", idStr.trim());
        });
    }

    private void cmdClear() {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                LocaleManager.get("dialog.confirm.clear"),
                ButtonType.YES, ButtonType.NO);
        confirm.setHeaderText(null);
        confirm.setTitle(LocaleManager.get("dialog.confirm.title"));
        confirm.showAndWait().ifPresent(bt -> {
            if (bt == ButtonType.YES) runSimple("clear");
        });
    }

    private void cmdCountLess() {
        TextInputDialog dlg = inputDialog(LocaleManager.get("input.distance"), "");
        dlg.showAndWait().ifPresent(v -> runSimpleWithArg("count_less_than_distance", v.trim()));
    }

    private void cmdAddIfMax() {
        RouteEditDialog dlg = new RouteEditDialog(stage);
        dlg.showAdd();
        if (dlg.getResult() != null) {
            Route r = dlg.getResult();
            r.setOwner_unsafe(svc.getLogin());
            executeWithRoute("add_if_max", r);
        }
    }

    private void cmdRemoveGreater() {
        RouteEditDialog dlg = new RouteEditDialog(stage);
        dlg.showAdd();
        if (dlg.getResult() != null) {
            Route r = dlg.getResult();
            r.setOwner_unsafe(svc.getLogin());
            executeWithRoute("remove_greater", r);
        }
    }

    private void cmdExecuteScript() {
        TextInputDialog dlg = inputDialog(LocaleManager.get("input.script.path"), "");
        dlg.showAndWait().ifPresent(path -> {
            if (path.trim().isEmpty()) return;
            // Путь с пробелами передаём в кавычках — CArgs.parse теперь поддерживает
            String arg = path.trim().contains(" ")
                    ? "\"" + path.trim() + "\""
                    : path.trim();
            runSimpleWithArg("execute_script", arg);
        });
    }

    private void runSimpleWithArg(String cmd, String arg) {
        runSimple(cmd + " " + arg);
    }

    private void executeWithRoute(String cmd, Route route) {
        new Thread(() -> {
            try {
                Response r = svc.sendCommandWithRoute(cmd, route);
                Platform.runLater(() -> {
                    if (r.success()) showInfo(r.message());
                    else showError(r.message());
                });
            } catch (Exception e) {
                Platform.runLater(() -> showError(e.getMessage()));
            }
        }, "cmd-thread").start();
    }

    // ── Обновление локали ─────────────────────────────────────────────────────

    private void applyLocale() {
        stage.setTitle(LocaleManager.get("main.title"));
        locBindings.forEach(Runnable::run);
        tableView.refresh();
    }

    // ── Диалоги ───────────────────────────────────────────────────────────────

    /** Показывает информационный диалог с выделяемым текстом. */
    private void showInfo(String msg) {
        showTextDialog(LocaleManager.get("dialog.info.title"), msg, false);
    }

    /** Показывает диалог ошибки с выделяемым текстом. */
    private void showError(String msg) {
        showTextDialog(LocaleManager.get("dialog.error.title"), msg, true);
    }

    /**
     * Универсальный диалог с прокручиваемым и полностью выделяемым текстом.
     * Использует TextArea вместо Label, чтобы пользователь мог скопировать
     * сообщение (например, стек ошибки или результат команды).
     */
    private void showTextDialog(String title, String msg, boolean isError) {
        TextArea area = new TextArea(msg);
        area.setEditable(false);
        area.setWrapText(true);
        area.setStyle(
            "-fx-control-inner-background: #1e2330; " +
            "-fx-text-fill: " + (isError ? "#ff6b6b" : "#e9ecef") + "; " +
            "-fx-border-color: #3d4460; -fx-background-radius: 6; " +
            "-fx-border-radius: 6; -fx-font-size: 13;");
        area.setPrefRowCount(Math.min(20, (int) msg.chars().filter(c -> c == '\n').count() + 3));
        area.setPrefWidth(480);

        DialogPane dp = new DialogPane();
        dp.setContent(area);
        dp.setStyle("-fx-background-color: #1e2330;");
        dp.getButtonTypes().add(ButtonType.OK);

        Dialog<ButtonType> dlg = new Dialog<>();
        dlg.initOwner(stage);   // без owner диалог может уйти за главное окно
        dlg.setTitle(title);
        dlg.setDialogPane(dp);
        dlg.showAndWait();
    }

    private TextInputDialog inputDialog(String header, String defaultValue) {
        TextInputDialog dlg = new TextInputDialog(defaultValue);
        dlg.setHeaderText(header);
        dlg.setTitle(LocaleManager.get("dialog.info.title"));
        dlg.setGraphic(null);
        return dlg;
    }

    // ── Вспомогательные ──────────────────────────────────────────────────────

    private Button cmdBtn(String text, String bg) {
        Button b = new Button(text);
        b.setStyle("-fx-background-color: " + bg + "; -fx-text-fill: #e9ecef; " +
                   "-fx-background-radius: 5; -fx-padding: 5 10; -fx-font-size: 12;");
        return b;
    }
}

// Вспомогательный метод для Route (нужен чтобы устанавливать owner без проверки)
// Добавьте в Route.java:
//   public void setOwner_unsafe(String owner) { this.owner = owner; }
