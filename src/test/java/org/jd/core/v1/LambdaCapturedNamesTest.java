/*
 * Copyright (c) 2026 Nicolas Baumann (@nbauma109), with Claude Sonnet 5.5.
 * This project is distributed under the GPLv3 license.
 * This is a copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */

package org.jd.core.v1;

import org.jd.core.v1.compiler.CompilerUtil;
import org.jd.core.v1.compiler.InMemoryJavaSourceFileObject;
import org.jd.core.v1.printer.NoLineNumberPrinter;
import org.junit.Test;

import java.util.Map;

/**
 * Without the table of the local variables, the variables are named after their types, and the method of a lambda, which only has
 * the erased types, does not number them as the enclosing method does.
 */
public class LambdaCapturedNamesTest extends AbstractJdTest {

    @Test
    public void testCapturedVariablesTakeTheNameWhichAnotherLeaves() throws Exception {
        String printed = decompileWithoutDebugInformation(
                "    public static <T> Consumer<T> two(Function<? super T, String> first, Function<T, Integer> second) {",
                "        return input -> System.out.println(first.apply(input) + second.apply(input) + second.apply(input));",
                "    }",
                "    public static Runnable three(Function<? super String, String> first, Function<String, Integer> second, Function<String, String> third) {",
                "        return () -> System.out.println(third.apply(\"\") + second.apply(\"\") + first.apply(\"\"));",
                "    }",
                "    public static Consumer<String> nested(Function<? super String, String> first, Function<String, Integer> second) {",
                "        return outer -> {",
                "            Runnable runnable = () -> System.out.println(second.apply(outer) + first.apply(outer));",
                "            runnable.run();",
                "        };",
                "    }");

        assertTrue(printed, printed.contains("paramFunction.apply(paramObject)"));
        assertTrue(printed, printed.contains("paramFunction1.apply(paramObject)"));
    }

    @Test
    public void testParameterOfTheLambdaNamedLikeACapturedVariable() throws Exception {
        String printed = decompileWithoutDebugInformation(
                "    public static Consumer<String> parameterName(String unused, String captured) {",
                "        return input -> System.out.println(captured + input);",
                "    }");

        assertTrue(printed, printed.contains("println(paramString2 + paramString21)"));
    }

    private String decompileWithoutDebugInformation(String... methods) throws Exception {
        String internalClassName = "lambda/CapturedNames";
        String source = String.join("\n",
                "package lambda;",
                "import java.util.function.Consumer;",
                "import java.util.function.Function;",
                "public class CapturedNames {",
                String.join("\n", methods),
                "}");
        String printed = decompileSuccess(RestoreMethodReferenceTest.compileForJava8("-g:none", Map.of(internalClassName, source)), new NoLineNumberPrinter(), internalClassName);

        assertTrue(printed, CompilerUtil.compile("17", new InMemoryJavaSourceFileObject(internalClassName, printed)));
        return printed;
    }
}
