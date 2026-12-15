/*
 * Copyright (c) 2026 Nicolas Baumann (@nbauma109).
 * This project is distributed under the GPLv3 license.
 * This is a Copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */

package org.jd.core.v1;

import org.jd.core.v1.api.loader.Loader;
import org.jd.core.v1.compiler.CompilerUtil;
import org.jd.core.v1.compiler.InMemoryClassLoader;
import org.jd.core.v1.compiler.InMemoryJavaSourceFileObject;
import org.jd.core.v1.printer.PlainTextPrinter;
import org.junit.Test;

import java.util.Map;

import static org.junit.Assert.assertTrue;

/** Minimal fixture for Bukkit YamlRepresenter / YamlConstructor inner-superclass errors. */
public class PackagePrivateOuterSuperclassTest {

    @Test
    public void testInnerClassExtendingInheritedProtectedInnerOfPackagePrivateBase() throws Exception {
        String base = """
                package p1;
                class PackagePrivateBase {
                    protected class NestedBase {
                        public Object handle(Object o) { return o; }
                    }
                }
                """;
        String pub = """
                package p1;
                public class PublicSub extends PackagePrivateBase {
                }
                """;
        String client = """
                package p2;
                import p1.PublicSub;
                public class Client extends PublicSub {
                    public Object make() {
                        return new Inner();
                    }
                    private class Inner extends NestedBase {
                        @Override
                        public Object handle(Object o) {
                            return super.handle(o);
                        }
                    }
                }
                """;
        InMemoryClassLoader original = new InMemoryClassLoader();
        assertTrue(CompilerUtil.compile("1.8", original,
                new InMemoryJavaSourceFileObject("p1/PackagePrivateBase", base),
                new InMemoryJavaSourceFileObject("p1/PublicSub", pub),
                new InMemoryJavaSourceFileObject("p2/Client", client)));

        PlainTextPrinter printer = new PlainTextPrinter();
        new ClassFileToJavaSourceDecompiler().decompile(original, printer, "p2/Client", Map.of());
        String decompiled = printer.toString();

        assertTrue(decompiled, CompilerUtil.compile("1.8",
                new InMemoryJavaSourceFileObject("p2/Client", decompiled),
                new InMemoryJavaSourceFileObject("p1/PackagePrivateBase", base),
                new InMemoryJavaSourceFileObject("p1/PublicSub", pub)));
    }

    @Test
    public void testInnerClassExtendingPublicOuterProtectedInner() throws Exception {
        String outer = """
                package p1;
                public class PublicOuter {
                    public class NestedBase {
                        public Object construct() { return null; }
                    }
                }
                """;
        String client = """
                package p2;
                import p1.PublicOuter;
                public class Client extends PublicOuter {
                    public Object make() {
                        return new Inner();
                    }
                    private class Inner extends NestedBase {
                        @Override
                        public Object construct() {
                            return super.construct();
                        }
                    }
                }
                """;
        InMemoryClassLoader original = new InMemoryClassLoader();
        assertTrue(CompilerUtil.compile("1.8", original,
                new InMemoryJavaSourceFileObject("p1/PublicOuter", outer),
                new InMemoryJavaSourceFileObject("p2/Client", client)));

        PlainTextPrinter printer = new PlainTextPrinter();
        new ClassFileToJavaSourceDecompiler().decompile(original, printer, "p2/Client", Map.of());
        String decompiled = printer.toString();

        assertTrue(decompiled, CompilerUtil.compile("1.8",
                new InMemoryJavaSourceFileObject("p2/Client", decompiled),
                new InMemoryJavaSourceFileObject("p1/PublicOuter", outer)));
    }

    @Test
    public void testSamePackageAndMultiHopSuperclassResolution() throws Exception {
        String base = """
                package p1;
                class PackagePrivateBase {
                    protected class NestedBase {
                        public Object handle(Object o) { return o; }
                    }
                }
                """;
        String mid = """
                package p1;
                class PackagePrivateMid extends PackagePrivateBase {
                }
                """;
        String pub = """
                package p1;
                public class PublicSub extends PackagePrivateMid {
                }
                """;
        String samePkgClient = """
                package p1;
                public class SamePkgClient extends PackagePrivateBase {
                    public Object make() {
                        return new Inner();
                    }
                    private class Inner extends NestedBase {
                        @Override
                        public Object handle(Object o) {
                            return super.handle(o);
                        }
                    }
                }
                """;
        String crossPkgClient = """
                package p2;
                import p1.PublicSub;
                public class CrossPkgClient extends PublicSub {
                    public Object make() {
                        return new Inner();
                    }
                    private class Inner extends NestedBase {
                        @Override
                        public Object handle(Object o) {
                            return super.handle(o);
                        }
                    }
                }
                """;
        InMemoryClassLoader original = new InMemoryClassLoader();
        assertTrue(CompilerUtil.compile("1.8", original,
                new InMemoryJavaSourceFileObject("p1/PackagePrivateBase", base),
                new InMemoryJavaSourceFileObject("p1/PackagePrivateMid", mid),
                new InMemoryJavaSourceFileObject("p1/PublicSub", pub),
                new InMemoryJavaSourceFileObject("p1/SamePkgClient", samePkgClient),
                new InMemoryJavaSourceFileObject("p2/CrossPkgClient", crossPkgClient)));

        PlainTextPrinter printer1 = new PlainTextPrinter();
        new ClassFileToJavaSourceDecompiler().decompile(original, printer1, "p1/SamePkgClient", Map.of());
        assertTrue(printer1.toString(), CompilerUtil.compile("1.8",
                new InMemoryJavaSourceFileObject("p1/SamePkgClient", printer1.toString()),
                new InMemoryJavaSourceFileObject("p1/PackagePrivateBase", base)));

        PlainTextPrinter printer2 = new PlainTextPrinter();
        new ClassFileToJavaSourceDecompiler().decompile(original, printer2, "p2/CrossPkgClient", Map.of());
        assertTrue(printer2.toString(), CompilerUtil.compile("1.8",
                new InMemoryJavaSourceFileObject("p2/CrossPkgClient", printer2.toString()),
                new InMemoryJavaSourceFileObject("p1/PackagePrivateBase", base),
                new InMemoryJavaSourceFileObject("p1/PackagePrivateMid", mid),
                new InMemoryJavaSourceFileObject("p1/PublicSub", pub)));

        Loader hidingLoader = new Loader() {
            @Override
            public boolean canLoad(String internalName) {
                return original.canLoad(internalName);
            }

            @Override
            public byte[] load(String internalName) throws java.io.IOException {
                if ("p1/PublicSub".equals(internalName)) {
                    throw new java.io.IOException("missing");
                }
                return original.load(internalName);
            }
        };
        PlainTextPrinter printer3 = new PlainTextPrinter();
        new ClassFileToJavaSourceDecompiler().decompile(hidingLoader, printer3, "p2/CrossPkgClient", Map.of());
        assertTrue(printer3.toString().contains("CrossPkgClient"));

        InMemoryClassLoader unrelated = new InMemoryClassLoader();
        assertTrue(CompilerUtil.compile("1.8", unrelated,
                new InMemoryJavaSourceFileObject("p1/PublicSub", "package p1; class PublicSub {}")));
        Loader unrelatedLoader = new Loader() {
            @Override
            public boolean canLoad(String internalName) {
                return original.canLoad(internalName);
            }

            @Override
            public byte[] load(String internalName) throws java.io.IOException {
                return "p1/PublicSub".equals(internalName) ? unrelated.load(internalName) : original.load(internalName);
            }
        };
        PlainTextPrinter printer4 = new PlainTextPrinter();
        new ClassFileToJavaSourceDecompiler().decompile(unrelatedLoader, printer4, "p2/CrossPkgClient", Map.of());
        assertTrue(printer4.toString().contains("CrossPkgClient"));
    }

    @Test
    public void testInterfaceEnclosingCrossPackageInnerAndShadowedMember() throws Exception {
        String outer = """
                package p1;
                public class Outer {
                    public static class Base {
                        public Object value() { return "base"; }
                    }
                }
                """;
        String ifaceClient = """
                package p2;
                import p1.Outer;
                public interface InterfaceClient {
                    class Child extends Outer.Base {
                    }
                }
                """;
        String base = """
                package p1;
                class PackagePrivateBase {
                    protected class NestedBase {
                        public int id() { return 1; }
                    }
                }
                """;
        String middle = """
                package p1;
                public class Middle extends PackagePrivateBase {
                }
                """;
        String shadowingSub = """
                package p1;
                public class ShadowingSub extends Middle {
                    protected class NestedBase {
                        public int id() { return 2; }
                    }
                }
                """;
        String shadowClient = """
                package p2;
                import p1.Middle;
                import p1.ShadowingSub;
                public class ShadowClient extends ShadowingSub {
                    public int run() {
                        return new Inner().id();
                    }
                    private class Inner extends Middle.NestedBase {
                        @Override
                        public int id() {
                            return super.id();
                        }
                    }
                }
                """;
        InMemoryClassLoader original = new InMemoryClassLoader();
        assertTrue(CompilerUtil.compile("1.8", original,
                new InMemoryJavaSourceFileObject("p1/Outer", outer),
                new InMemoryJavaSourceFileObject("p2/InterfaceClient", ifaceClient),
                new InMemoryJavaSourceFileObject("p1/PackagePrivateBase", base),
                new InMemoryJavaSourceFileObject("p1/Middle", middle),
                new InMemoryJavaSourceFileObject("p1/ShadowingSub", shadowingSub),
                new InMemoryJavaSourceFileObject("p2/ShadowClient", shadowClient)));

        PlainTextPrinter ifacePrinter = new PlainTextPrinter();
        new ClassFileToJavaSourceDecompiler().decompile(original, ifacePrinter, "p2/InterfaceClient", Map.of());
        assertTrue(ifacePrinter.toString(), CompilerUtil.compile("1.8",
                new InMemoryJavaSourceFileObject("p2/InterfaceClient", ifacePrinter.toString()),
                new InMemoryJavaSourceFileObject("p1/Outer", outer)));

        PlainTextPrinter shadowPrinter = new PlainTextPrinter();
        new ClassFileToJavaSourceDecompiler().decompile(original, shadowPrinter, "p2/ShadowClient", Map.of());
        String shadowDecompiled = shadowPrinter.toString();
        assertTrue(shadowDecompiled, shadowDecompiled.contains("Middle.NestedBase"));
        assertTrue(shadowDecompiled, CompilerUtil.compile("1.8",
                new InMemoryJavaSourceFileObject("p2/ShadowClient", shadowDecompiled),
                new InMemoryJavaSourceFileObject("p1/PackagePrivateBase", base),
                new InMemoryJavaSourceFileObject("p1/Middle", middle),
                new InMemoryJavaSourceFileObject("p1/ShadowingSub", shadowingSub)));
    }

    @Test
    public void testGenericOuterSuperclassPreservesTypeArguments() throws Exception {
        String base = """
                package p1;
                class GenericBase<T> {
                    protected class N<U> {
                        public U echo(U u) { return u; }
                    }
                }
                """;
        String sub = """
                package p1;
                public class GenericSub<T> extends GenericBase<T> {
                }
                """;
        String client = """
                package p2;
                import p1.GenericSub;
                public class GenericClient extends GenericSub<String> {
                    public Integer run() {
                        return new Inner().echo(1);
                    }
                    private class Inner extends N<Integer> {
                        @Override
                        public Integer echo(Integer u) {
                            return super.echo(u);
                        }
                    }
                }
                """;
        InMemoryClassLoader original = new InMemoryClassLoader();
        assertTrue(CompilerUtil.compile("1.8", original,
                new InMemoryJavaSourceFileObject("p1/GenericBase", base),
                new InMemoryJavaSourceFileObject("p1/GenericSub", sub),
                new InMemoryJavaSourceFileObject("p2/GenericClient", client)));

        PlainTextPrinter printer = new PlainTextPrinter();
        new ClassFileToJavaSourceDecompiler().decompile(original, printer, "p2/GenericClient", Map.of());
        String decompiled = printer.toString();

        assertTrue(decompiled, decompiled.contains("GenericSub<String>.N<Integer>"));
        assertTrue(decompiled, CompilerUtil.compile("1.8",
                new InMemoryJavaSourceFileObject("p2/GenericClient", decompiled),
                new InMemoryJavaSourceFileObject("p1/GenericBase", base),
                new InMemoryJavaSourceFileObject("p1/GenericSub", sub)));
    }

    @Test
    public void testStaticMemberOfGenericOuterErasesOuterTypeArguments() throws Exception {
        String base = """
                package p1;
                class StaticGenericBase<T> {
                    protected static class N<U> {
                        public U echo(U u) { return u; }
                    }
                }
                """;
        String sub = """
                package p1;
                public class StaticGenericSub<T> extends StaticGenericBase<T> {
                }
                """;
        String client = """
                package p2;
                import p1.StaticGenericSub;
                public class StaticGenericClient extends StaticGenericSub<String> {
                    public Integer run() {
                        return new Inner().echo(1);
                    }
                    private static class Inner extends N<Integer> {
                        @Override
                        public Integer echo(Integer u) {
                            return super.echo(u);
                        }
                    }
                }
                """;
        String explicitEnclosingBase = """
                package p1;
                class ExplicitOuterBase<T> {
                    protected class N<U> {
                        public T outerEcho(T t) { return t; }
                    }
                }
                """;
        String explicitEnclosingSub = """
                package p1;
                public class ExplicitOuterSub<T> extends ExplicitOuterBase<T> {
                }
                """;
        String explicitEnclosingClient = """
                package p2;
                import p1.ExplicitOuterSub;
                public class ExplicitOuterClient extends ExplicitOuterSub<String> {
                    public Integer run(ExplicitOuterSub<Integer> o) {
                        return new Inner(o).outerEcho(1);
                    }
                    private class Inner extends ExplicitOuterSub<Integer>.N<Integer> {
                        private Inner(ExplicitOuterSub<Integer> o) {
                            o.super();
                        }
                        @Override
                        public Integer outerEcho(Integer t) {
                            return super.outerEcho(t);
                        }
                    }
                }
                """;
        InMemoryClassLoader original = new InMemoryClassLoader();
        assertTrue(CompilerUtil.compile("1.8", original,
                new InMemoryJavaSourceFileObject("p1/StaticGenericBase", base),
                new InMemoryJavaSourceFileObject("p1/StaticGenericSub", sub),
                new InMemoryJavaSourceFileObject("p2/StaticGenericClient", client),
                new InMemoryJavaSourceFileObject("p1/ExplicitOuterBase", explicitEnclosingBase),
                new InMemoryJavaSourceFileObject("p1/ExplicitOuterSub", explicitEnclosingSub),
                new InMemoryJavaSourceFileObject("p2/ExplicitOuterClient", explicitEnclosingClient)));

        PlainTextPrinter printer = new PlainTextPrinter();
        new ClassFileToJavaSourceDecompiler().decompile(original, printer, "p2/StaticGenericClient", Map.of());
        String decompiled = printer.toString();
        assertTrue(decompiled, decompiled.contains("StaticGenericSub.N<Integer>"));
        assertTrue(decompiled, CompilerUtil.compile("1.8",
                new InMemoryJavaSourceFileObject("p2/StaticGenericClient", decompiled),
                new InMemoryJavaSourceFileObject("p1/StaticGenericBase", base),
                new InMemoryJavaSourceFileObject("p1/StaticGenericSub", sub)));

        PlainTextPrinter explicitPrinter = new PlainTextPrinter();
        new ClassFileToJavaSourceDecompiler().decompile(original, explicitPrinter, "p2/ExplicitOuterClient", Map.of());
        String explicitDecompiled = explicitPrinter.toString();
        assertTrue(explicitDecompiled, !explicitDecompiled.contains("ExplicitOuterSub<String>.N<Integer>"));
    }
}
