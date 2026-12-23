package ru.ipkn;

public sealed abstract class NativeException extends Exception {
    private NativeException() {
        super();
    }
    
    private NativeException(String message) {
        super(message);
    }
    
    public static final class ClassIsNotInterfaceException extends NativeException {
        public ClassIsNotInterfaceException(Class<?> interfaze) {
            super(interfaze.getTypeName() + " is not interface");
        }
    }

    public static final class LibNotFoundException extends NativeException {
        public LibNotFoundException(String libPath) {
            super(libPath + " does not identify a valid library");
        }
    }

    public static final class MethodNotFoundException extends NativeException {
        public MethodNotFoundException(String name) {
            super(name + " function is not found");
        }
    }

    public static final class UnsupportedMethodArgumentTypeException extends NativeException {
        public UnsupportedMethodArgumentTypeException(Class<?> argClass) {
            super(argClass.getTypeName() + " argument type is not supported");
        }
    }

    public static final class UnsupportedMethodReturnTypeException extends NativeException {
        public UnsupportedMethodReturnTypeException(Class<?> returnClass) {
            super(returnClass.getTypeName() + " return type is not supported");
        }
    }

    public static final class NonAsciiStringException extends NativeException {
        public NonAsciiStringException(String s) {
            super("String \"" + s + "\" contains non-ASCII symbols");
        }
    }
}
