package ru.ipkn;

import static java.util.Map.entry;

import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemoryLayout;
import java.lang.foreign.SymbolLookup;
import java.lang.foreign.ValueLayout;
import java.lang.reflect.Proxy;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;

public class Native {
    private final static Linker linker = Linker.nativeLinker();
    private final static SymbolLookup stdlib = linker.defaultLookup();
    // private final static Map<SymbolLookup, Arena> libMemories = Collections.synchronizedMap(new WeakHashMap<>());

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
        entry(Double.class, ValueLayout.JAVA_DOUBLE)
    );
    
    public static Object load(String libPath, Class<?> interfaze) throws NativeException {
        var arena = Arena.ofShared(); // TODO: надо привязать к возвращаемому объекту, иначе уже в конце этой функции память будет освобождена
        SymbolLookup lookup;
        try {
            lookup = SymbolLookup.libraryLookup(libPath, arena);
        } catch (IllegalArgumentException e) {
            throw new NativeException.LibNotFoundException(libPath);
        }

        return loadInner(lookup, interfaze);
    }

    public static Object load(Class<?> interfaze) throws NativeException {
        return loadInner(stdlib, interfaze);
    }
    
    private static Object loadInner(SymbolLookup lookup, Class<?> interfaze) throws NativeException {
        if (!interfaze.isInterface()) {
            throw new NativeException.ClassIsNotInterfaceException(interfaze);
        }

        for (var method : interfaze.getMethods()) {
            var name = Optional.ofNullable(method.getAnnotation(NativeName.class))
                .map(NativeName::name)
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
            } else if (LAYOUTS.containsKey(returnClass)) {
                descriptor = FunctionDescriptor.of(LAYOUTS.get(returnClass), layouts);
            } else {
                throw new NativeException.UnsupportedMethodReturnTypeException(returnClass);
            }

            var handle = linker.downcallHandle(functionAddress, descriptor);
        }
        
        return new Object();
    }
}
