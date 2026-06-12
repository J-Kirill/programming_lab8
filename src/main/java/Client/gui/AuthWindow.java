package Client.gui;

import Client.SSHTunnel;
import Client.TCPClient;
import common.PasswordHasher;
import common.stored.Request;
import common.stored.Response;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.text.*;
import javafx.stage.Stage;

/** Окно авторизации и регистрации с опциональным SSH-туннелем. */
public class AuthWindow {

    private final Stage stage;

    // Прямое подключение
    private TextField    portField;

    // SSH-туннель
    private CheckBox     sshCheck;
    private VBox         sshBox;
    private TextField    sshHostField;
    private TextField    sshPortField;
    private TextField    sshUserField;
    private PasswordField sshPwdField;
    private TextField    localPortField;

    // Аутентификация
    private TextField    loginField;
    private PasswordField pwdField;

    // UI
    private TextField    errorLabel;   // TextField вместо Label — можно выделить и скопировать
    private Button       loginBtn;
    private Button       registerBtn;
    private Label        portLbl, loginLbl, pwdLbl, titleLabel;
    private Label        sshHostLbl, sshPortLbl, sshUserLbl, sshPwdLbl, localPortLbl;
    private ComboBox<String> langBox;

    // Активный SSH-туннель (нужно закрыть при выходе)
    private SSHTunnel activeTunnel = null;

    public AuthWindow(Stage stage) {
        this.stage = stage;
    }

    public void show() {
        // Сохраняем позицию ДО смены сцены.
        // stage.setResizable(false) + setScene() сбрасывают положение окна
        // на дефолтное (левый край экрана), поэтому явно восстанавливаем координаты.
        double savedX = stage.getX();
        double savedY = stage.getY();
        boolean hasPosition = !Double.isNaN(savedX) && !Double.isNaN(savedY);

        stage.setTitle(LocaleManager.get("auth.title"));
        stage.setScene(buildScene());
        stage.setResizable(false);

        if (hasPosition) {
            // Повторный показ (logout) — возвращаем туда откуда вышли
            stage.setX(savedX);
            stage.setY(savedY);
        } else {
            // Первый запуск — центрируем на экране
            stage.centerOnScreen();
        }
        stage.show();
    }

    private Scene buildScene() {
        // ── Заголовок ────────────────────────────────────────────────────────
        titleLabel = new Label(LocaleManager.get("auth.title"));
        titleLabel.setFont(Font.font("System", FontWeight.BOLD, 20));
        titleLabel.setTextFill(Color.web("#4A9EFF"));

        // Переключатель языка (с правильным отображением выбранного элемента)
        langBox = LocaleManager.buildLangComboBox(this::refreshLocale);

        // ── Прямое подключение ───────────────────────────────────────────────
        portLbl   = label(LocaleManager.get("auth.port"));
        portField = field("11280");

        // ── SSH-туннель ───────────────────────────────────────────────────────
        sshCheck = new CheckBox(LocaleManager.get("auth.ssh.enable"));
        sshCheck.setStyle("-fx-text-fill: #adb5bd;");

        sshHostLbl   = label(LocaleManager.get("auth.ssh.host"));
        sshPortLbl   = label(LocaleManager.get("auth.ssh.port"));
        sshUserLbl   = label(LocaleManager.get("auth.ssh.user"));
        sshPwdLbl    = label(LocaleManager.get("auth.ssh.password"));
        localPortLbl = label(LocaleManager.get("auth.ssh.local_port"));

        sshHostField  = field("se.ifmo.ru");
        sshPortField  = field("2222");
        sshUserField  = field("");
        sshPwdField   = new PasswordField();
        styleTextField(sshPwdField);
        localPortField = field("0");
        Tooltip portTip = new Tooltip(LocaleManager.get("auth.ssh.local_port_hint"));
        Tooltip.install(localPortField, portTip);

        // Подсказка: при включённом SSH поле "Порт" скрывается
        sshBox = new VBox(6,
                sshHostLbl,  sshHostField,
                sshPortLbl,  sshPortField,
                sshUserLbl,  sshUserField,
                sshPwdLbl,   sshPwdField,
                localPortLbl, localPortField
        );
        sshBox.setVisible(false);
        sshBox.setManaged(false);

        sshCheck.selectedProperty().addListener((o, ov, nv) -> {
            sshBox.setVisible(nv);
            sshBox.setManaged(nv);
            portLbl.setVisible(!nv);
            portLbl.setManaged(!nv);
            portField.setVisible(!nv);
            portField.setManaged(!nv);
        });

        // ── Аутентификация ────────────────────────────────────────────────────
        loginLbl   = label(LocaleManager.get("auth.login"));
        loginField = field("");

        pwdLbl  = label(LocaleManager.get("auth.password"));
        pwdField = new PasswordField();
        styleTextField(pwdField);

        // ── Ошибка ────────────────────────────────────────────────────────────
        errorLabel = new TextField();
        errorLabel.setEditable(false);
        errorLabel.setFocusTraversable(false);
        errorLabel.setStyle("-fx-background-color: transparent; -fx-border-color: transparent; " +
                            "-fx-text-fill: #ff6b6b; -fx-padding: 0;");
        errorLabel.setMaxWidth(Double.MAX_VALUE);

        // ── Кнопки ────────────────────────────────────────────────────────────
        loginBtn    = primaryBtn(LocaleManager.get("auth.btn.login"));
        registerBtn = secondaryBtn(LocaleManager.get("auth.btn.register"));

        loginBtn.setOnAction(e    -> doAuth(false));
        registerBtn.setOnAction(e -> doAuth(true));
        pwdField.setOnAction(e    -> doAuth(false));

        HBox btnRow = new HBox(10, loginBtn, registerBtn);

        // ── Компоновка ────────────────────────────────────────────────────────
        VBox form = new VBox(8,
                titleLabel, langBox,
                new Separator(),
                sshCheck, sshBox,
                portLbl, portField,
                new Separator(),
                loginLbl,  loginField,
                pwdLbl,    pwdField,
                errorLabel, btnRow
        );
        form.setPadding(new Insets(24));
        form.setAlignment(Pos.CENTER_LEFT);
        form.setStyle("-fx-background-color: #1e2330; -fx-background-radius: 12;");

        ScrollPane scroll = new ScrollPane(form);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setStyle("-fx-background: #111827; -fx-background-color: #111827; " +
                        "-fx-padding: 20;");

        // Динамически меняем высоту окна при переключении SSH
        sshCheck.selectedProperty().addListener((o, ov, nv) -> {
            stage.setHeight(nv ? 680 : 500);
        });

        return new Scene(scroll, 460, 500);
    }

    // ── Авторизация / регистрация ─────────────────────────────────────────────

    private void doAuth(boolean isRegister) {
        errorLabel.setText("");
        String login    = loginField.getText().trim();
        String password = pwdField.getText();

        if (login.isEmpty() || password.isEmpty()) {
            errorLabel.setText(LocaleManager.get("auth.error.empty"));
            return;
        }

        setButtonsDisabled(true);
        String hashedPwd = PasswordHasher.hash(password);

        new Thread(() -> {
            try {
                TCPClient client = createClient();

                Request req = new Request(null, null, login, hashedPwd, isRegister);
                Response resp = client.sendRequest(req);

                Platform.runLater(() -> {
                    if (resp.success()) {
                        ClientService svc = new ClientService(client, login, hashedPwd);
                        // Передаём туннель в сервис, чтобы закрыть при выходе
                        if (activeTunnel != null) svc.setTunnel(activeTunnel);
                        GuiApp.showMain(svc);
                    } else {
                        errorLabel.setText(resp.message());
                        setButtonsDisabled(false);
                        disconnectTunnel();
                    }
                });

            } catch (Exception ex) {
                Platform.runLater(() -> {
                    // Подробная ошибка с советом
                    String msg = LocaleManager.get("auth.error.connect") + ":\n" + ex.getMessage();
                    if (ex.getMessage() != null && ex.getMessage().contains("refused")) {
                        msg += "\n\n" + LocaleManager.get("auth.error.refused_hint");
                    }
                    errorLabel.setText(msg);
                    setButtonsDisabled(false);
                    disconnectTunnel();
                });
            }
        }, "auth-thread").start();
    }

    /**
     * Создаёт TCPClient: либо напрямую, либо через SSH-туннель.
     * Если localPort == 0 — автоматически выбирает свободный порт,
     * что решает проблему «PortForwardingL: cannot be bound» при
     * запуске нескольких клиентов на одной машине.
     */
    private TCPClient createClient() throws Exception {
        if (sshCheck.isSelected()) {
            String sshHost   = sshHostField.getText().trim();
            int    sshPort   = Integer.parseInt(sshPortField.getText().trim());
            String sshUser   = sshUserField.getText().trim();
            String sshPwd    = sshPwdField.getText();
            int    localPort = Integer.parseInt(localPortField.getText().trim());

            if (localPort == 0) {
                localPort = findFreePort();
            }

            activeTunnel = new SSHTunnel();
            int tunnelPort = activeTunnel.connect(sshHost, sshPort, sshUser, sshPwd, localPort);
            return new TCPClient(tunnelPort);
        } else {
            int port = Integer.parseInt(portField.getText().trim());
            return new TCPClient(port);
        }
    }

    /** Находит свободный TCP-порт на локальной машине. */
    private static int findFreePort() throws java.io.IOException {
        try (java.net.ServerSocket s = new java.net.ServerSocket(0)) {
            s.setReuseAddress(true);
            return s.getLocalPort();
        }
    }

    private void disconnectTunnel() {
        if (activeTunnel != null) {
            activeTunnel.disconnect();
            activeTunnel = null;
        }
    }

    // ── Обновление локали ─────────────────────────────────────────────────────

    private void refreshLocale() {
        stage.setTitle(LocaleManager.get("auth.title"));
        titleLabel.setText(LocaleManager.get("auth.title"));
        portLbl.setText(LocaleManager.get("auth.port"));
        loginLbl.setText(LocaleManager.get("auth.login"));
        pwdLbl.setText(LocaleManager.get("auth.password"));
        loginBtn.setText(LocaleManager.get("auth.btn.login"));
        registerBtn.setText(LocaleManager.get("auth.btn.register"));
        sshCheck.setText(LocaleManager.get("auth.ssh.enable"));
        // SSH-поля (были локальными переменными — теперь поля класса)
        sshHostLbl.setText(LocaleManager.get("auth.ssh.host"));
        sshPortLbl.setText(LocaleManager.get("auth.ssh.port"));
        sshUserLbl.setText(LocaleManager.get("auth.ssh.user"));
        sshPwdLbl.setText(LocaleManager.get("auth.ssh.password"));
        localPortLbl.setText(LocaleManager.get("auth.ssh.local_port"));
    }

    // ── Вспомогательные ──────────────────────────────────────────────────────

    private void setButtonsDisabled(boolean v) {
        loginBtn.setDisable(v);
        registerBtn.setDisable(v);
    }

    private Label label(String text) {
        Label l = new Label(text);
        l.setTextFill(Color.web("#adb5bd"));
        return l;
    }

    private TextField field(String def) {
        TextField tf = new TextField(def);
        styleTextField(tf);
        return tf;
    }

    private void styleTextField(TextInputControl tf) {
        tf.setStyle("-fx-background-color: #2d3347; -fx-text-fill: #e9ecef; " +
                    "-fx-border-color: #3d4460; -fx-border-radius: 4; " +
                    "-fx-background-radius: 4; -fx-prompt-text-fill: #6c757d;");
    }

    private Button primaryBtn(String text) {
        Button b = new Button(text);
        b.setStyle("-fx-background-color: #4A9EFF; -fx-text-fill: white; " +
                   "-fx-background-radius: 6; -fx-padding: 8 20; -fx-font-weight: bold;");
        HBox.setHgrow(b, Priority.ALWAYS);
        b.setMaxWidth(Double.MAX_VALUE);
        return b;
    }

    private Button secondaryBtn(String text) {
        Button b = new Button(text);
        b.setStyle("-fx-background-color: #2d3347; -fx-text-fill: #adb5bd; " +
                   "-fx-background-radius: 6; -fx-padding: 8 20; " +
                   "-fx-border-color: #3d4460; -fx-border-radius: 6;");
        HBox.setHgrow(b, Priority.ALWAYS);
        b.setMaxWidth(Double.MAX_VALUE);
        return b;
    }
}
