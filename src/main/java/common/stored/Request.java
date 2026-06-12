package common.stored;

import java.io.Serializable;

/**
 * Запрос клиента. Поле register=true означает запрос регистрации нового пользователя.
 * Совместим с исходным record-синтаксисом: cArgs(), route(), login(), password().
 */
public class Request implements Serializable {
    private static final long serialVersionUID = 1L;

    private final CArgs   cArgs;
    private final Route   route;
    private final String  login;
    private final String  password;
    private final boolean register; // true — регистрация нового пользователя

    /** Конструктор без флага register (обратная совместимость с CLI-кодом). */
    public Request(CArgs cArgs, Route route, String login, String password) {
        this(cArgs, route, login, password, false);
    }

    /** Полный конструктор. */
    public Request(CArgs cArgs, Route route, String login, String password, boolean register) {
        this.cArgs    = cArgs;
        this.route    = route;
        this.login    = login;
        this.password = password;
        this.register = register;
    }

    public CArgs   cArgs()      { return cArgs;    }
    public Route   route()      { return route;    }
    public String  login()      { return login;    }
    public String  password()   { return password; }
    public boolean isRegister() { return register; }
}
