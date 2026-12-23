package ru.ipkn;

import static java.util.Map.entry;

import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemoryLayout;
import java.lang.foreign.SymbolLookup;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

public class Native {
    private final static Linker linker = Linker.nativeLinker();
    private final static SymbolLookup stdlib = linker.defaultLookup();

    private static final Map<Class<?>, ValueLayout> LAYOUTS = Map.ofEntries(
        entry(boolean.class, ValueLayout.JAVA_BOOLEAN),
        entry(Boolean.class, ValueLayout.JAVA_BOOLEAN),
        entry(byte.class, ValueLayout.JAVA_BYTE),
        entry(Byte.class, ValueLayout.JAVA_BYTE),
        entry(char.class, ValueLayout.JAVA_CHAR),
        entry(Character.class, ValueLayout.JAVA_CHAR),
        entry(short.class, ValueLayout.JAVA_SHORT),
        entry(Short.class, ValueLayout.JAVA_SHORT),
        entry(int.class, ValueLayout.JAVA_INT),
        entry(Integer.class, ValueLayout.JAVA_INT),
        entry(long.class, ValueLayout.JAVA_LONG),
        entry(Long.class, ValueLayout.JAVA_LONG),
        entry(float.class, ValueLayout.JAVA_FLOAT),
        entry(Float.class, ValueLayout.JAVA_FLOAT),
        entry(double.class, ValueLayout.JAVA_DOUBLE),
        entry(Double.class, ValueLayout.JAVA_DOUBLE),
        entry(String.class, ValueLayout.ADDRESS)
    );
    
    public static <T> T load(String libPath, Class<T> interfaze) throws NativeException {
        SymbolLookup lookup;
        try {
            lookup = SymbolLookup.libraryLookup(libPath, Arena.ofAuto());
        } catch (IllegalArgumentException e) {
            throw new NativeException.LibNotFoundException(libPath);
        }

        return loadInner(lookup, interfaze);
    }

    public static <T> T load(Class<T> interfaze) throws NativeException {
        return loadInner(stdlib, interfaze);
    }
    
    private static <T> T loadInner(SymbolLookup lookup, Class<T> interfaze) throws NativeException {
        if (!interfaze.isInterface()) {
            throw new NativeException.ClassIsNotInterfaceException(interfaze);
        }

        var methodHandles = new HashMap<Method, MethodHandle>(interfaze.getMethods().length);
        for (var method : interfaze.getMethods()) {
            var name = Optional.ofNullable(method.getAnnotation(NativeName.class))
                .map(NativeName::value)
                .orElse(method.getName());
            var functionAddress = lookup.find(name)
                .orElseThrow(() -> new NativeException.MethodNotFoundException(name));

            var parameters = method.getParameterTypes();
            var layouts = new MemoryLayout[method.getParameterCount()];
            for (int i = 0; i < parameters.length; ++i) {
                var layout = LAYOUTS.get(parameters[i]);
                if (layout == null) {
                    throw new NativeException.UnsupportedMethodArgumentTypeException(parameters[i]);
                }
                layouts[i] = layout;
            }    

            var returnClass = method.getReturnType();
            FunctionDescriptor descriptor;
            if (returnClass == void.class || returnClass == Void.class) {
                descriptor = FunctionDescriptor.ofVoid(layouts);
            } else if (returnClass != String.class && LAYOUTS.containsKey(returnClass)) {
                descriptor = FunctionDescriptor.of(LAYOUTS.get(returnClass), layouts);
            } else {
                throw new NativeException.UnsupportedMethodReturnTypeException(returnClass);
            }

            var handle = linker.downcallHandle(functionAddress, descriptor);
            methodHandles.put(method, handle);
        }

        var invocatioHandler = new InvocationHandler() {
            @Override
            public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
                try (var arena = Arena.ofShared()) {
                    if (args != null) {
                        var mappedArgs = new Object[args.length];
                        for (int i = 0; i < args.length; i++) {
                            if (args[i] instanceof String s) {
                                if (s.chars().anyMatch(c -> c == 0 || c > 127)) {
                                    throw new NativeException.NonAsciiStringException(s);
                                }
                                mappedArgs[i] = arena.allocateFrom(s);
                            } else {
                                mappedArgs[i] = args[i];
                            }
                            
                        }
                        args = mappedArgs;
                    }
    
                    var handle = methodHandles.get(method);
                    return handle.invokeWithArguments(args);
                }
            }
        };
        
        return (T) Proxy.newProxyInstance(interfaze.getClassLoader(), new Class[] { interfaze }, invocatioHandler);
    }
}
