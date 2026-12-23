package ru.ipkn;

public class Main {
    private static interface Example {
        double calculate(int a, double b, float c);
        long identity64(long value);
        float half(float value);
        @NativeName("ascii_length")
        long asciiLength(String text);
        @NativeName("store_value")
        void storeValue(int value);
        @NativeName("read_value")
        int readValue();
    }

    private static interface Exp {
        double exp(double arg);
    }

    public static void main(String[] args) throws Throwable {
        var path = System.getProperty("example.library");
        System.out.println("Тестовая библиотека: " + path);

        Example example = Native.load(path, Example.class);
        System.out.println("calculate(2, 3.5, 4.0f) = " + example.calculate(2, 3.5, 4.f));
        System.out.println("Length of \"hello world\" is " + example.asciiLength("hello world"));

        Exp exp = Native.load(Exp.class);
        System.out.println("exp(1) = " + exp.exp(1.));
    }
}
