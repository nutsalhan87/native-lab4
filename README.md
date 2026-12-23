# Лабораторная работа № 4. Нативные библиотеки

Библиотека позволяет вызывать функции на C через обычный Java-интерфейс. За связывание и вызов функций отвечает Foreign Function & Memory API.

## Запуск

Нужны JDK 25 и Clang. На Linux и macOS Gradle сам соберёт [тестовую библиотеку](src/test/native/example.c) и передаст путь к ней в свойстве `example.library`.

```bash
./gradlew run   # запустить пример
./gradlew test  # запустить тесты
```

## Как пользоваться

Опишите нужные функции в интерфейсе. По умолчанию имя метода совпадает с именем функции в C. Если в Java удобнее другое имя, укажите исходное в `@NativeName`.

```java
import ru.ipkn.Native;
import ru.ipkn.NativeException;
import ru.ipkn.NativeName;

interface Example {
    double calculate(int a, double b, float c);

    @NativeName("ascii_length")
    long length(String text) throws NativeException.NonAsciiStringException;
}

void main() throws NativeException {
    var lib = Native.load(System.getProperty("example.library"), Example.class);
    System.out.println(lib.calculate(2, 3.5, 4.0f)); // 16.0
    System.out.println(lib.length("Hello"));        // 5
}
```

`Native.load(path, Example.class)` загружает библиотеку по пути или имени и возвращает реализацию интерфейса. Без первого аргумента `Native.load(Example.class)` ищет функции среди системных символов, доступных через `Linker.defaultLookup()`.

Все методы связываются при загрузке. Если библиотека или функция не найдена либо тип не поддерживается, `load` выбрасывает одно из исключений `NativeException`.

## Типы и ограничения

| Java | C |
|---|---|
| `int`, `long` | `int32_t`, `int64_t` |
| `float`, `double` | `float`, `double` |
| `byte`, `short`, `char`, `boolean` | `int8_t`, `int16_t`, `uint16_t`, `_Bool` |
| `void` | `void`, только результат |
| `String` | `const char *`, только аргумент |

Поддерживаются и классы-обёртки примитивных типов. Строки должны содержать только ASCII-символы без `\0`. Библиотека сама добавляет завершающий нулевой байт и освобождает память после вызова.

Сигнатуру Java-метода нужно сверить с объявлением функции в C вручную. Ошибка может привести к аварийному завершению JVM.
