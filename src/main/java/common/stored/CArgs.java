package common.stored;

import common.InvalidData;

import java.io.Serializable;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public record CArgs(String group1, String group2) implements Serializable {
    public static CArgs parse(String command) throws InvalidData {
        Pattern p = Pattern.compile(
                // Группа 1: имя команды — слова включая кириллицу
                "([\\wА-Яа-яёЁ]+)" +
                // Группа 2: необязательный аргумент после пробела.
                // Две альтернативы:
                //   \"[^\"]*\"  — строка в кавычках (путь с пробелами)
                //   \\S+        — любая непрерывная последовательность без пробелов
                //                 (число, id, путь без пробелов: /home/user/f.txt, C:\\f.txt)
                "(?:\\s(\"[^\"]*\"|\\S+))?",
                Pattern.DOTALL
        );
        Matcher m = p.matcher(command.stripTrailing());
        if (m.find()) {
            return new CArgs(m.group(1), m.group(2));
        } else {
            throw new InvalidData("Некорректный ввод");
        }
    }
}
