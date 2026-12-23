package ru.ipkn;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class NativeTest {
    private static final String LIBRARY = System.getProperty("example.library");

    interface Example {
        double calculate(int a, double b, float c);
        long identity64(long value);
        float half(float value);

        @NativeName("store_value")
        void store(int value);

        @NativeName("read_value")
        int read();

        @NativeName("ascii_length")
        long length(String text) throws NativeException.NonAsciiStringException;
    }

    @Test
    void passesNumericArgumentsAndResults() throws NativeException {
        var example = Native.load(LIBRARY, Example.class);
        assertEquals(16.0, example.calculate(2, 3.5, 4.0f));
        assertEquals(5_000_000_000L, example.identity64(5_000_000_000L));
        assertEquals(-1.25f, example.half(-2.5f));
    }

    @Test
    void alternatesCallsBetweenLibraries() throws NativeException {
        interface LibC { int abs(int value); }

        var example = Native.load(LIBRARY, Example.class);
        var libc = Native.load(LibC.class);
        example.store(-42);
        assertEquals(42, libc.abs(example.read()));
        example.store(7);
        assertEquals(7, libc.abs(example.read()));
    }

    @Test
    void acceptsOnlyAsciiWithoutNullCharacters() throws NativeException {
        var example = Native.load(LIBRARY, Example.class);
        assertEquals(5L, example.length("Hello"));
        assertEquals(0L, example.length(""));
        assertThrows(NativeException.NonAsciiStringException.class, () -> example.length("a\0b"));
        assertThrows(NativeException.NonAsciiStringException.class, () -> example.length("я"));
    }

    @Test
    void reportsMissingLibraryAndFunction() {
        interface Missing { int missing_function(); }

        assertThrows(NativeException.LibNotFoundException.class, () -> Native.load(LIBRARY + ".missing", Example.class));
        assertThrows(NativeException.MethodNotFoundException.class, () -> Native.load(LIBRARY, Missing.class));
    }

    @Test
    void rejectsUnsupportedSignatures() {
        interface BadArgument { float half(Object value); }
        interface BadResult { String read_value(); }

        assertThrows(NativeException.UnsupportedMethodArgumentTypeException.class,
                () -> Native.load(LIBRARY, BadArgument.class));
        assertThrows(NativeException.UnsupportedMethodReturnTypeException.class,
                () -> Native.load(LIBRARY, BadResult.class));
    }
}
