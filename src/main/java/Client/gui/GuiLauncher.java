package Client.gui;

/**
 * Обёртка точки входа для совместимости с maven-shade-plugin.
 * Shade-plugin не может использовать класс Application напрямую как Main-Class,
 * поэтому используется этот простой лаунчер.
 *
 * В пункте mainClass shade-plugin указывать: Client.gui.GuiLauncher
 */
public class GuiLauncher {
    public static void main(String[] args) {
        GuiApp.main(args);
    }
}
