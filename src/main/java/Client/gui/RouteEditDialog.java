package Client.gui;

import common.InvalidData;
import common.stored.Coordinates;
import common.stored.Location;
import common.stored.Route;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Диалог добавления / редактирования маршрута.
 * Возвращает собранный Route через getResult(), null если отмена.
 */
public class RouteEditDialog {

    private Stage  stage;
    private Route  result = null;

    // ── Поля формы ──────────────────────────────────────────────────────────
    private TextField nameField;

    // Coordinates
    private TextField coordXField, coordYField;

    // From location
    private TextField fromNameField, fromXField, fromYField, fromZField;

    // To location (optional)
    private CheckBox  toEnabledBox;
    private TextField toNameField, toXField, toYField, toZField;

    // Distance
    private TextField distanceField;

    private TextField errorLabel;   // TextField — можно выделить текст ошибки

    // Локали-зависимые метки (обновляем при смене языка)
    private final List<Runnable> localeBindings = new ArrayList<>();

    public RouteEditDialog(Stage owner) {
        stage = new Stage();
        stage.initModality(Modality.WINDOW_MODAL);
        stage.initOwner(owner);
        stage.setResizable(false);
    }

    /** Открыть диалог для добавления нового маршрута. */
    public void showAdd() {
        buildUI(null);
        stage.showAndWait();
    }

    /** Открыть диалог для редактирования существующего маршрута. */
    public void showEdit(Route existing) {
        buildUI(existing);
        stage.showAndWait();
    }

    public Route getResult() { return result; }

    // ── Построение UI ────────────────────────────────────────────────────────

    private void buildUI(Route existing) {
        boolean isEdit = existing != null;
        stage.setTitle(isEdit ? LocaleManager.get("edit.title.update")
                              : LocaleManager.get("edit.title.add"));

        VBox root = new VBox(10);
        root.setPadding(new Insets(20));
        root.setStyle("-fx-background-color: #1e2330;");

        // ── Название ────────────────────────────────────────────────────────
        Label nameLabel = styled(LocaleManager.get("edit.name"));
        nameField = textField(existing != null ? existing.getName() : "");
        localeBindings.add(() -> nameLabel.setText(LocaleManager.get("edit.name")));

        // ── Координаты ───────────────────────────────────────────────────────
        Label coordTitle = section(LocaleManager.get("edit.coord.title"));
        Label coordXLbl  = styled(LocaleManager.get("edit.coord.x") + "  (≤128)");
        Label coordYLbl  = styled(LocaleManager.get("edit.coord.y"));
        localeBindings.add(() -> coordTitle.setText(LocaleManager.get("edit.coord.title")));
        localeBindings.add(() -> coordXLbl.setText(LocaleManager.get("edit.coord.x") + "  (≤128)"));
        localeBindings.add(() -> coordYLbl.setText(LocaleManager.get("edit.coord.y")));

        coordXField = textField(existing != null ? String.valueOf(existing.getCoordinates().getX()) : "");
        coordYField = textField(existing != null ? String.valueOf(existing.getCoordinates().getY()) : "");

        // ── From ─────────────────────────────────────────────────────────────
        Label fromTitle = section(LocaleManager.get("edit.from.title"));
        Label fromNLbl  = styled(LocaleManager.get("edit.from.name"));
        Label fromXLbl  = styled(LocaleManager.get("edit.from.x"));
        Label fromYLbl  = styled(LocaleManager.get("edit.from.y"));
        Label fromZLbl  = styled(LocaleManager.get("edit.from.z"));
        localeBindings.add(() -> fromTitle.setText(LocaleManager.get("edit.from.title")));
        localeBindings.add(() -> fromNLbl.setText(LocaleManager.get("edit.from.name")));
        localeBindings.add(() -> fromXLbl.setText(LocaleManager.get("edit.from.x")));
        localeBindings.add(() -> fromYLbl.setText(LocaleManager.get("edit.from.y")));
        localeBindings.add(() -> fromZLbl.setText(LocaleManager.get("edit.from.z")));

        fromNameField = textField(existing != null ? existing.getFrom().getName() : "");
        fromXField    = textField(existing != null ? String.valueOf(existing.getFrom().getX()) : "");
        fromYField    = textField(existing != null ? String.valueOf(existing.getFrom().getY()) : "");
        fromZField    = textField(existing != null ? String.valueOf(existing.getFrom().getZ()) : "");

        // ── To (optional) ────────────────────────────────────────────────────
        Label toTitle = section(LocaleManager.get("edit.to.title"));
        localeBindings.add(() -> toTitle.setText(LocaleManager.get("edit.to.title")));

        toEnabledBox = new CheckBox(LocaleManager.get("edit.to.enable"));
        toEnabledBox.setStyle("-fx-text-fill: #adb5bd;");
        localeBindings.add(() -> toEnabledBox.setText(LocaleManager.get("edit.to.enable")));

        Label toNLbl = styled(LocaleManager.get("edit.from.name"));
        Label toXLbl = styled(LocaleManager.get("edit.from.x"));
        Label toYLbl = styled(LocaleManager.get("edit.from.y"));
        Label toZLbl = styled(LocaleManager.get("edit.from.z"));

        toNameField = textField(existing != null && existing.getTo() != null ? existing.getTo().getName() : "");
        toXField    = textField(existing != null && existing.getTo() != null ? String.valueOf(existing.getTo().getX()) : "");
        toYField    = textField(existing != null && existing.getTo() != null ? String.valueOf(existing.getTo().getY()) : "");
        toZField    = textField(existing != null && existing.getTo() != null ? String.valueOf(existing.getTo().getZ()) : "");

        VBox toFields = new VBox(4,
                row(toNLbl, toNameField), row(toXLbl, toXField),
                row(toYLbl, toYField),   row(toZLbl, toZField));
        toFields.setVisible(false);
        toFields.setManaged(false);

        boolean toExists = existing != null && existing.getTo() != null;
        toEnabledBox.setSelected(toExists);
        toFields.setVisible(toExists);
        toFields.setManaged(toExists);
        toEnabledBox.selectedProperty().addListener((o, ov, nv) -> {
            toFields.setVisible(nv);
            toFields.setManaged(nv);
            stage.sizeToScene();
        });

        // ── Distance ─────────────────────────────────────────────────────────
        Label distLabel = section(LocaleManager.get("edit.distance") + "  (>1)");
        localeBindings.add(() -> distLabel.setText(LocaleManager.get("edit.distance") + "  (>1)"));
        distanceField = textField(existing != null ? String.valueOf(existing.getDistance()) : "");

        // Сообщение об ошибке — TextField, чтобы можно было выделить и скопировать
        errorLabel = new TextField();
        errorLabel.setEditable(false);
        errorLabel.setFocusTraversable(false);
        errorLabel.setStyle("-fx-background-color: transparent; -fx-border-color: transparent; " +
                            "-fx-text-fill: #ff6b6b; -fx-padding: 0;");
        errorLabel.setMaxWidth(Double.MAX_VALUE);

        // ── Кнопки ───────────────────────────────────────────────────────────
        Button okBtn     = styledButton(LocaleManager.get("btn.ok"),     "#4A9EFF");
        Button cancelBtn = styledButton(LocaleManager.get("btn.cancel"), "#6c757d");
        localeBindings.add(() -> okBtn.setText(LocaleManager.get("btn.ok")));
        localeBindings.add(() -> cancelBtn.setText(LocaleManager.get("btn.cancel")));

        okBtn.setOnAction(e -> onOk());
        cancelBtn.setOnAction(e -> stage.close());

        HBox btnRow = new HBox(10, okBtn, cancelBtn);
        btnRow.setAlignment(Pos.CENTER_RIGHT);

        root.getChildren().addAll(
                nameLabel, nameField,
                coordTitle,
                row(coordXLbl, coordXField), row(coordYLbl, coordYField),
                fromTitle,
                row(fromNLbl, fromNameField), row(fromXLbl, fromXField),
                row(fromYLbl, fromYField),    row(fromZLbl, fromZField),
                toTitle, toEnabledBox, toFields,
                distLabel, distanceField,
                errorLabel, btnRow
        );

        ScrollPane scroll = new ScrollPane(root);
        scroll.setFitToWidth(true);
        scroll.setStyle("-fx-background: #1e2330; -fx-background-color: #1e2330;");

        Scene scene = new Scene(scroll, 420, 620);
        // Подключаем CSS только если файл существует (пустая строка вызывает WARNING в логах)
        var cssUrl = getClass().getResource("/styles/dark.css");
        if (cssUrl != null) scene.getStylesheets().add(cssUrl.toExternalForm());
        stage.setScene(scene);

        // Обновляем при смене языка
        LocaleManager.addListener(this::refreshLocale);

        stage.setOnHidden(e -> LocaleManager.removeListener(this::refreshLocale));
    }

    private void refreshLocale() {
        stage.setTitle(LocaleManager.get("edit.title.add"));
        localeBindings.forEach(Runnable::run);
    }

    // ── Обработка ОК ────────────────────────────────────────────────────────

    private void onOk() {
        errorLabel.setText("");
        try {
            Route route = new Route();
            route.setName(nameField.getText().trim());

            Coordinates coords = new Coordinates();
            coords.setX(Double.parseDouble(coordXField.getText().trim()));
            coords.setY(Float.parseFloat(coordYField.getText().trim()));
            route.setCoordinates(coords);

            route.setCreationDate(ZonedDateTime.now());

            Location from = new Location();
            from.setName(fromNameField.getText().trim());
            from.setX(Double.parseDouble(fromXField.getText().trim()));
            from.setY(Float.parseFloat(fromYField.getText().trim()));
            from.setZ(Double.parseDouble(fromZField.getText().trim()));
            route.setFrom(from);

            if (toEnabledBox.isSelected()) {
                Location to = new Location();
                to.setName(toNameField.getText().trim());
                to.setX(Double.parseDouble(toXField.getText().trim()));
                to.setY(Float.parseFloat(toYField.getText().trim()));
                to.setZ(Double.parseDouble(toZField.getText().trim()));
                route.setTo(to);
            }

            route.setDistance(Float.parseFloat(distanceField.getText().trim()));

            result = route;
            stage.close();

        } catch (NumberFormatException ex) {
            errorLabel.setText(LocaleManager.get("edit.error.number"));
        } catch (InvalidData ex) {
            errorLabel.setText(ex.getMessage());
        }
    }

    // ── Вспомогательные ─────────────────────────────────────────────────────

    private Label styled(String text) {
        Label l = new Label(text);
        l.setTextFill(Color.web("#adb5bd"));
        l.setFont(Font.font("System", 13));
        return l;
    }

    private Label section(String text) {
        Label l = new Label(text);
        l.setTextFill(Color.web("#4A9EFF"));
        l.setFont(Font.font("System", FontWeight.BOLD, 13));
        VBox.setMargin(l, new Insets(8, 0, 0, 0));
        return l;
    }

    private TextField textField(String value) {
        TextField tf = new TextField(value);
        tf.setStyle("-fx-background-color: #2d3347; -fx-text-fill: #e9ecef; " +
                    "-fx-border-color: #3d4460; -fx-border-radius: 4; -fx-background-radius: 4;");
        return tf;
    }

    private Button styledButton(String text, String color) {
        Button b = new Button(text);
        b.setStyle("-fx-background-color: " + color + "; -fx-text-fill: white; " +
                   "-fx-background-radius: 6; -fx-padding: 6 18;");
        return b;
    }

    private HBox row(Label label, TextField field) {
        label.setMinWidth(100);
        HBox box = new HBox(8, label, field);
        box.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(field, Priority.ALWAYS);
        return box;
    }
}
