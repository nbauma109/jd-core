/*
 * Copyright (c) 2026 Nicolas Baumann (@nbauma109), with Claude Sonnet 5.5.
 * This project is distributed under the GPLv3 license.
 * This is a copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */

package org.jd.core.v1;

import org.jd.core.v1.compiler.CompilerUtil;
import org.jd.core.v1.compiler.InMemoryJavaSourceFileObject;
import org.jd.core.v1.loader.ClassPathLoader;
import org.jd.core.v1.loader.ZipLoader;
import org.jd.core.v1.printer.NoLineNumberPrinter;
import org.jd.core.v1.stub.LambdaTypeVariables;
import org.junit.Test;

import java.io.InputStream;
import java.util.Map;

public class LambdaTypeVariablesTest extends AbstractJdTest {

    /** The variable is a 'K', not an 'Enum', and the casts of the compiler to the erasure of 'K' are not written */
    @Test
    public void testLocalVariablesOfABoundedTypeVariableInALambda() throws Exception {
        String internalClassName = LambdaTypeVariables.class.getName().replace('.', '/');
        String printed = decompileSuccess(new ClassPathLoader(), new NoLineNumberPrinter(), internalClassName);

        assertFalse(printed, printed.contains("(Enum)"));
        assertTrue(printed, printed.contains("K key = "));
        assertTrue(printed, printed.contains("K first = "));
        assertTrue(printed, printed.contains("Objects.<Number>requireNonNull((Number)value)"));
        // nor is the result of 'get' known to be a 'Number'
        assertTrue(printed, printed.contains("(Number)supplier.get()"));
        // the 'T' of 'choose' is not only the one of its first argument: the call is not taken to return what the cast checks
        assertTrue(printed, printed.contains("<K>choose(key, "));
        assertTrue(printed, CompilerUtil.compile("17", new InMemoryJavaSourceFileObject(internalClassName, printed)));
    }

    /** Without the table of the local variables, the type of the variable is the cast to the erasure of 'K' until its initializer is typed */
    @Test
    public void testLocalVariableOfABoundedTypeVariableInALambdaWithoutDebugInformation() throws Exception {
        String internalClassName = "lambda/WithoutDebugInformation";
        String source = String.join("\n",
                "package lambda;",
                "import java.util.function.Consumer;",
                "import java.util.function.Function;",
                "public class WithoutDebugInformation {",
                "    static <K extends Enum<K>> void put(K key) { }",
                "    public static <T, K extends Enum<K>> Consumer<T> keys(Function<? super T, ? extends K> keyFunction) {",
                "        return input -> {",
                "            K key = keyFunction.apply(input);",
                "            put(key);",
                "        };",
                "    }",
                "}");
        String printed = decompileSuccess(RestoreMethodReferenceTest.compileForJava8("-g:none", Map.of(internalClassName, source)), new NoLineNumberPrinter(), internalClassName);

        assertFalse(printed, printed.contains("(Enum)"));
        assertTrue(printed, printed.contains("K enum_ = "));
        assertTrue(printed, CompilerUtil.compile("17", new InMemoryJavaSourceFileObject(internalClassName, printed)));
    }

    /** Without debug information, the captured 'Function&lt;T, K&gt;' still returns a 'K' in the lambda, which a 'List&lt;K&gt;' and the return need */
    @Test
    public void testCapturedGenericVariableWithoutDebugInformation() throws Exception {
        String internalClassName = "lambda/CapturedWithoutDebugInformation";
        String source = String.join("\n",
                "package lambda;",
                "import java.util.List;",
                "import java.util.function.Consumer;",
                "import java.util.function.Function;",
                "import java.util.function.Supplier;",
                "public class CapturedWithoutDebugInformation {",
                "    public static <T, K extends Enum<K>> Consumer<T> add(Function<T, K> keyFunction, List<K> keys) {",
                "        return input -> {",
                "            K key = keyFunction.apply(input);",
                "            keys.add(key);",
                "            keys.add(key);",
                "        };",
                "    }",
                "    public static <K extends Enum<K>> Supplier<K> logged(Supplier<K> supplier, List<Object> log) {",
                "        return () -> {",
                "            K key = supplier.get();",
                "            log.add(key);",
                "            return key;",
                "        };",
                "    }",
                "}");
        String printed = decompileSuccess(RestoreMethodReferenceTest.compileForJava8("-g:none", Map.of(internalClassName, source)), new NoLineNumberPrinter(), internalClassName);

        assertFalse(printed, printed.contains("(Enum)"));
        assertTrue(printed, printed.contains("K enum_ = paramFunction.apply("));
        assertTrue(printed, printed.contains("K enum_ = paramSupplier.get();"));
        assertTrue(printed, CompilerUtil.compile("17", new InMemoryJavaSourceFileObject(internalClassName, printed)));
    }

    /** An array of 'K' is no 'Number': the cast checks the value (the '(Object)' of the source, which leaves no instruction, is not restored) */
    @Test
    public void testCastOfAnArrayOfABoundedTypeVariable() throws Exception {
        String internalClassName = "lambda/CheckedArray";
        String source = String.join("\n",
                "package lambda;",
                "import java.util.Objects;",
                "public class CheckedArray {",
                "    public static <K extends Number> Object checked(K[] values) {",
                "        return (Number) (Object) Objects.requireNonNull(values);",
                "    }",
                "}");
        String printed = decompileSuccess(RestoreMethodReferenceTest.compileForJava8("-g", Map.of(internalClassName, source)), new NoLineNumberPrinter(), internalClassName);

        assertTrue(printed, printed.contains("(Number)Objects.requireNonNull(values)"));
    }

    @Test
    public void testGenericVarargsOfTheEclipseCompiler() throws Exception {
        String printed;

        try (InputStream is = getClass().getResourceAsStream("/jar/ecj-generic-varargs-ecj-17.jar")) {
            printed = decompileSuccess(new ZipLoader(is), new NoLineNumberPrinter(), "org/jd/core/v1/stub/EcjGenericVarargs");
        }

        assertTrue(printed, printed.contains("allOf(Predicate<? super T>... components)"));
        assertTrue(printed, CompilerUtil.compile("17", new InMemoryJavaSourceFileObject("org/jd/core/v1/stub/EcjGenericVarargs", printed)));
    }
}
