/*
 * Copyright (c) 2026 Nicolas Baumann (@nbauma109).
 * This project is distributed under the GPLv3 license.
 * This is a copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */

package org.jd.core.v1;

import org.jd.core.v1.compiler.CompilerUtil;
import org.jd.core.v1.compiler.InMemoryClassLoader;
import org.jd.core.v1.compiler.InMemoryJavaSourceFileObject;
import org.jd.core.v1.api.loader.Loader;
import org.jd.core.v1.loader.ClassPathLoader;
import org.jd.core.v1.model.javasyntax.declaration.ArrayVariableInitializer;
import org.jd.core.v1.model.javasyntax.declaration.ExpressionVariableInitializer;
import org.jd.core.v1.model.javasyntax.expression.Expression;
import org.jd.core.v1.model.javasyntax.expression.NullExpression;
import org.jd.core.v1.model.javasyntax.type.ObjectType;
import org.jd.core.v1.model.javasyntax.type.PrimitiveType;
import org.jd.core.v1.model.javasyntax.type.Type;
import org.jd.core.v1.printer.NoLineNumberPrinter;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.expression.ClassFileNewExpression;
import org.jd.core.v1.service.converter.classfiletojavasyntax.util.TypeMaker;
import org.jd.core.v1.service.converter.classfiletojavasyntax.visitor.AddCastExpressionVisitor;
import org.junit.Test;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.List;

/**
 * Verifies that array initializers are simplified at static/instance field declarations
 * and that varargs constructor invocations expand trailing initialized/empty arrays when safe.
 */
public class ArraySimplificationTest extends AbstractJdTest {

    private String roundTripSame(String name, String source) throws Exception {
        String printed = null;

        for (String compiler : new String[] {"javac", "ecj", "ecj-build"}) {
            InMemoryClassLoader original = new InMemoryClassLoader();
            InMemoryJavaSourceFileObject file = new InMemoryJavaSourceFileObject(name, source);
            List<String> errors = switch (compiler) {
                case "javac" -> CompilerUtil.compileWithJavac("17", original, file);
                case "ecj" -> CompilerUtil.compileWithEclipse("17", original, file);
                default -> CompilerUtil.compileWithEclipseDiscardingUnusedValues("17", original, file);
            };

            assertEquals(compiler + " compile original", List.of(), errors);

            printed = decompileSuccess(original, new NoLineNumberPrinter(), name);
            assertFalse(compiler + "\n" + printed, printed.contains("Decompilation failed"));

            InMemoryClassLoader rebuilt = new InMemoryClassLoader();
            assertTrue(compiler + "\n" + printed, CompilerUtil.compile("17", rebuilt, new InMemoryJavaSourceFileObject(name, printed)));

            Object expected = original.findClassByInternalName(name).getMethod("run").invoke(null);
            Object actual = rebuilt.findClassByInternalName(name).getMethod("run").invoke(null);
            assertEquals(compiler + "\n" + printed, expected, actual);
        }
        return printed;
    }

    @Test
    public void testFieldArrayDeclarationsAndNonArrayNegativeCase() throws Exception {
        String source = """
                import java.util.Arrays;

                public class FieldArrays {
                    public static final String[] STATIC_STRINGS = {"a", "b"};
                    public static final int[] STATIC_INTS = {1, 2, 3};
                    public static final Object AS_OBJECT = new String[] {"kept"};

                    public final String[] instanceStrings = {"x", "y"};
                    public final int[] instanceInts = {4, 5};
                    public final Object instanceAsObject = new String[] {"instKept"};

                    public static Object run() {
                        FieldArrays f = new FieldArrays();
                        return Arrays.toString(STATIC_STRINGS)
                                + "|" + Arrays.toString(STATIC_INTS)
                                + "|" + Arrays.toString((String[]) AS_OBJECT)
                                + "|" + Arrays.toString(f.instanceStrings)
                                + "|" + Arrays.toString(f.instanceInts)
                                + "|" + Arrays.toString((String[]) f.instanceAsObject);
                    }
                }
                """;
        String printed = roundTripSame("FieldArrays", source);
        assertTrue(printed, printed.contains("STATIC_STRINGS = { \"a\", \"b\" }"));
        assertTrue(printed, printed.contains("STATIC_INTS = { 1, 2, 3 }"));
        assertTrue(printed, printed.contains("AS_OBJECT = new String[] { \"kept\" }"));
        assertTrue(printed, printed.contains("instanceStrings = { \"x\", \"y\" }"));
        assertTrue(printed, printed.contains("instanceInts = { 4, 5 }"));
        assertTrue(printed, printed.contains("instanceAsObject = new String[] { \"instKept\" }"));
    }

    @Test
    public void testConstructorVarArgsExpansionAndBoundaryCases() throws Exception {
        String source = """
                import java.io.Serializable;
                import java.util.Arrays;

                public class ConstructorVarArgs {
                    static class Holder {
                        final String label;
                        Holder(String... items) {
                            this.label = "var:" + Arrays.toString(items);
                        }
                    }

                    static class PrefixedHolder {
                        final String label;
                        PrefixedHolder(int id, String... items) {
                            this.label = id + ":" + Arrays.toString(items);
                        }
                    }

                    static class ObjectHolder {
                        final int length;
                        final Object first;
                        ObjectHolder(Object... items) {
                            this.length = items == null ? -1 : items.length;
                            this.first = (items == null || items.length == 0) ? "none" : items[0];
                        }
                    }

                    static class OverloadedHolder {
                        final String label;
                        OverloadedHolder(String single) {
                            this.label = "single:" + single;
                        }
                        OverloadedHolder(String... items) {
                            this.label = "var:" + Arrays.toString(items);
                        }
                    }

                    static class OverloadedEmptyHolder {
                        final String label;
                        OverloadedEmptyHolder() {
                            this.label = "noarg";
                        }
                        OverloadedEmptyHolder(String... items) {
                            this.label = "var:" + Arrays.toString(items);
                        }
                    }

                    static class MatrixHolder {
                        final int rows;
                        MatrixHolder(Object[]... rows) {
                            this.rows = rows.length;
                        }
                    }

                    static class CompetingVarArgs {
                        final String label;
                        CompetingVarArgs(Object... values) {
                            this.label = "obj:" + Arrays.toString(values);
                        }
                        CompetingVarArgs(String... values) {
                            this.label = "str:" + Arrays.toString(values);
                        }
                    }

                    static class CompetingPrefixedVarArgs {
                        final String label;
                        CompetingPrefixedVarArgs(int id) {
                            this.label = id + ":fixed";
                        }
                        String label() {
                            return label;
                        }
                        CompetingPrefixedVarArgs(int id, Object... values) {
                            this.label = id + ":obj:" + Arrays.toString(values);
                        }
                        CompetingPrefixedVarArgs(java.util.List<?> id, String... values) {
                            this.label = id + ":sstr:" + Arrays.toString(values);
                        }
                        CompetingPrefixedVarArgs(int a, int b, int c, int d, String... values) {
                            this.label = a + ":" + b + ":" + c + ":" + d + ":" + Arrays.toString(values);
                        }
                        CompetingPrefixedVarArgs(int id, String... values) {
                            this.label = id + ":str:" + Arrays.toString(values);
                        }
                    }

                    static class CloneableHolder {
                        final int length;
                        final Object first;
                        CloneableHolder(Cloneable... values) {
                            this.length = values.length;
                            this.first = values[0];
                        }
                    }

                    static class SerializableHolder {
                        final int length;
                        final Object first;
                        SerializableHolder(Serializable... values) {
                            this.length = values.length;
                            this.first = values[0];
                        }
                    }

                    static class CloneableFixedOverload {
                        final String label;
                        CloneableFixedOverload(Object... values) {
                            this.label = "obj:" + values.length;
                        }
                        CloneableFixedOverload(Cloneable a, Cloneable b) {
                            this.label = "cloneable:" + a.getClass().getSimpleName() + "," + b.getClass().getSimpleName();
                        }
                    }

                    static class WidenedEmptyOverload {
                        final String label;
                        WidenedEmptyOverload(Object prefix) {
                            this.label = "fixed:" + prefix;
                        }
                        WidenedEmptyOverload(String prefix, Object... values) {
                            this.label = "var:" + prefix + ":" + values.length;
                        }
                    }

                    static class PrimitiveArrayCompetingVarArgs {
                        final String label;
                        PrimitiveArrayCompetingVarArgs(Object... values) {
                            this.label = "obj:" + values.length + ":" + values[0].getClass().getSimpleName();
                        }
                        PrimitiveArrayCompetingVarArgs(int... values) {
                            this.label = "int:" + Arrays.toString(values);
                        }
                    }

                    public static Object run() {
                        Holder hMany = new Holder("h1", "h2");
                        Holder hOne = new Holder("only");
                        Holder hEmpty = new Holder();
                        String[] existing = {"e1", "e2"};
                        Holder hExisting = new Holder(existing);
                        PrefixedHolder pMany = new PrefixedHolder(7, "a", "b");
                        PrefixedHolder pEmpty = new PrefixedHolder(8);
                        ObjectHolder oNull = new ObjectHolder(new Object[] {null});
                        ObjectHolder oArr = new ObjectHolder(new Object[] {new String[] {"nested"}});
                        ObjectHolder oDeepArr = new ObjectHolder(new Object[] {new int[][] {{1}}});
                        ObjectHolder oPrimArr = new ObjectHolder(new Object[] {new int[] {1, 2}});
                        ObjectHolder oSingle = new ObjectHolder(new Object[] {"plain"});
                        ObjectHolder oEmptyStrArr = new ObjectHolder(new String[0]);
                        ObjectHolder oStrArr = new ObjectHolder(new String[] {"s1", "s2"});
                        MatrixHolder mRow = new MatrixHolder(new Object[][] {new String[] {"m"}});
                        CompetingVarArgs cva = new CompetingVarArgs(new Object[] {"a", "b"});
                        CompetingVarArgs cvaEmpty = new CompetingVarArgs(new Object[0]);
                        CompetingVarArgs cvaInt = new CompetingVarArgs(new Object[] {1, 2});
                        CompetingPrefixedVarArgs cpva = new CompetingPrefixedVarArgs(3, new Object[] {"a", "b"});
                        CompetingPrefixedVarArgs cpvaEmpty = new CompetingPrefixedVarArgs(4, new Object[0]);
                        CloneableFixedOverload cfo = new CloneableFixedOverload(new Object[] {new int[] {1}, new int[] {2}});
                        WidenedEmptyOverload weo = new WidenedEmptyOverload("x", new Object[0]);
                        PrimitiveArrayCompetingVarArgs pac = new PrimitiveArrayCompetingVarArgs(new Object[] {new int[] {1, 2}});
                        CloneableHolder ch = new CloneableHolder(new Cloneable[] {new String[][] {{"x"}, {"y"}}});
                        SerializableHolder sh = new SerializableHolder(new Serializable[] {new String[][] {{"p"}, {"q"}}});
                        OverloadedHolder ov = new OverloadedHolder(new String[] {"v"});
                        OverloadedEmptyHolder ovEmpty = new OverloadedEmptyHolder(new String[0]);
                        return hMany.label + "|" + hOne.label + "|" + hEmpty.label
                                + "|" + hExisting.label
                                + "|" + pMany.label + "|" + pEmpty.label
                                + "|" + oNull.length + ":" + oNull.first
                                + "|" + oArr.length + ":" + oArr.first.getClass().getSimpleName()
                                + "|" + oDeepArr.length + ":" + oDeepArr.first.getClass().getSimpleName()
                                + "|" + oPrimArr.length + "|" + oSingle.length
                                + "|" + oEmptyStrArr.length + "|" + oStrArr.length + "|" + mRow.rows
                                + "|" + cva.label + "|" + cvaEmpty.label + "|" + cvaInt.label
                                + "|" + cpva.label + "|" + cpvaEmpty.label + "|" + cfo.label
                                + "|" + weo.label + "|" + pac.label
                                + "|" + ch.length + ":" + ch.first.getClass().getSimpleName()
                                + "|" + sh.length + ":" + sh.first.getClass().getSimpleName()
                                + "|" + ov.label + "|" + ovEmpty.label;
                    }
                }
                """;
        String printed = roundTripSame("ConstructorVarArgs", source);
        assertTrue(printed, printed.contains("new Holder(\"h1\", \"h2\")"));
        assertTrue(printed, printed.contains("new Holder(\"only\")"));
        assertTrue(printed, printed.contains("new Holder()"));
        assertTrue(printed, printed.contains("new Holder(existing)"));
        assertTrue(printed, printed.contains("new PrefixedHolder(7, \"a\", \"b\")"));
        assertTrue(printed, printed.contains("new PrefixedHolder(8)"));
        assertTrue(printed, printed.contains("new ObjectHolder(new Object[] { null })")
                || printed.contains("new ObjectHolder(new Object[1])"));
        assertTrue(printed, printed.contains("new ObjectHolder(new Object[] { new String[] { \"nested\" } })"));
        assertTrue(printed, printed.contains("new OverloadedHolder(new String[] { \"v\" })"));
        assertTrue(printed, printed.contains("new OverloadedEmptyHolder(new String[0])"));
        assertTrue(printed, printed.contains("new CompetingVarArgs(new Object[] { \"a\", \"b\" })"));
        assertTrue(printed, printed.contains("new CompetingVarArgs(new Object[0])"));
        assertTrue(printed, printed.contains("new CompetingPrefixedVarArgs(3, new Object[] { \"a\", \"b\" })"));
        assertTrue(printed, printed.contains("new CompetingPrefixedVarArgs(4, new Object[0])"));
        assertTrue(printed, printed.contains("new CloneableFixedOverload(new Object[] { new int[] { 1 }, new int[] { 2 } })"));
        assertTrue(printed, printed.contains("new WidenedEmptyOverload(\"x\", new Object[0])"));
        assertTrue(printed, printed.contains("new PrimitiveArrayCompetingVarArgs(new Object[] { new int[] { 1, 2 } })"));
        assertTrue(printed, printed.contains("new CloneableHolder(new Cloneable[] {"));
        assertTrue(printed, printed.contains("new SerializableHolder(new Serializable[] {"));
    }

    @Test
    public void testVarArgsDefensiveGuards() throws Exception {
        TypeMaker typeMaker = new TypeMaker(new ClassPathLoader());
        AddCastExpressionVisitor visitor = new AddCastExpressionVisitor(typeMaker);

        Method keep = AddCastExpressionVisitor.class.getDeclaredMethod(
                "keepNewExpressionVarArgsArray", ClassFileNewExpression.class, org.jd.core.v1.model.javasyntax.type.BaseType.class);
        keep.setAccessible(true);
        ClassFileNewExpression ne = new ClassFileNewExpression(1, ObjectType.TYPE_OBJECT, true, false);
        ne.set(null, PrimitiveType.TYPE_INT, new NullExpression(1, ObjectType.TYPE_OBJECT));
        keep.invoke(visitor, ne, PrimitiveType.TYPE_INT);
        assertTrue(ne.isVarArgs());

        // The overload checks live in a package-private class of the visitors
        String visitors = AddCastExpressionVisitor.class.getPackageName();
        Class<?> classFilesType = Class.forName(visitors + ".ClassFiles");
        Class<?> overloadsType = Class.forName(visitors + ".VarArgsOverloads");
        Constructor<?> classFiles = classFilesType.getDeclaredConstructor(Loader.class);
        classFiles.setAccessible(true);
        Constructor<?> constructor = overloadsType.getDeclaredConstructor(TypeMaker.class, classFilesType);
        constructor.setAccessible(true);
        Object overloads = constructor.newInstance(typeMaker, classFiles.newInstance((Object) null));

        Method hasOther = overloadsType.getDeclaredMethod(
                "hasOtherVarArgsConstructorOverload", String.class, String.class, List.class);
        hasOther.setAccessible(true);
        assertFalse((Boolean) hasOther.invoke(overloads, "nonexistent/MissingClass", "()V", List.of()));

        Method takesVarArgs = overloadsType.getDeclaredMethod(
                "takesVarArgs", org.apache.bcel.generic.Type[].class, List.class);
        takesVarArgs.setAccessible(true);
        assertFalse((Boolean) takesVarArgs.invoke(overloads, new org.apache.bcel.generic.Type[0], List.of()));
        assertFalse((Boolean) takesVarArgs.invoke(overloads, new org.apache.bcel.generic.Type[] {org.apache.bcel.generic.Type.INT}, List.of()));

        Method isArraySuper = overloadsType.getDeclaredMethod("isArraySuperType", ObjectType.class);
        isArraySuper.setAccessible(true);
        assertFalse((Boolean) isArraySuper.invoke(null, ObjectType.TYPE_STRING));

        Method isAmbiguous = overloadsType.getDeclaredMethod(
                "isAmbiguousSingleVarArgElement", ArrayVariableInitializer.class, Type.class);
        isAmbiguous.setAccessible(true);
        ArrayVariableInitializer nullElem = new ArrayVariableInitializer(ObjectType.TYPE_OBJECT);
        nullElem.add(new ExpressionVariableInitializer((Expression) null));
        assertTrue((Boolean) isAmbiguous.invoke(overloads, nullElem, ObjectType.TYPE_OBJECT.createType(1)));
    }
}
