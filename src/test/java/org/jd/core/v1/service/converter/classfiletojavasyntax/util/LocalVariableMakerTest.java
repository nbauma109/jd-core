/*
 * Copyright (c) 2026 Nicolas Baumann (@nbauma109).
 * This project is distributed under the GPLv3 license.
 * This is a copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */
package org.jd.core.v1.service.converter.classfiletojavasyntax.util;

import org.apache.bcel.Const;
import org.apache.bcel.classfile.Attribute;
import org.apache.bcel.classfile.Code;
import org.apache.bcel.classfile.ConstantPool;
import org.apache.bcel.classfile.LocalVariable;
import org.apache.bcel.classfile.LocalVariableTable;
import org.apache.bcel.classfile.Method;
import org.apache.bcel.generic.ClassGen;
import org.apache.bcel.generic.ConstantPoolGen;
import org.jd.core.v1.loader.ClassPathLoader;
import org.jd.core.v1.model.classfile.ClassFile;
import org.jd.core.v1.model.javasyntax.type.ObjectType;
import org.jd.core.v1.model.javasyntax.type.PrimitiveType;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.declaration.ClassFileMethodDeclaration;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.localvariable.AbstractLocalVariable;
import org.junit.Test;

import java.util.Map;

import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertSame;

public class LocalVariableMakerTest {

    @Test
    public void testGetLocalVariableInNullAssignmentRespectsIdentityAcrossGaps() {
        ClassGen cg = new ClassGen("TestNullGap", "java.lang.Object", "TestNullGap.java", Const.ACC_PUBLIC, new String[0]);
        ConstantPoolGen pool = cg.getConstantPool();
        int name = pool.addUtf8("run");
        int descriptor = pool.addUtf8("()V");
        int codeAttr = pool.addUtf8("Code");
        int lvtAttr = pool.addUtf8("LocalVariableTable");
        int sName = pool.addUtf8("s");
        int sDesc = pool.addUtf8("Ljava/lang/String;");
        int aName = pool.addUtf8("a");
        int bName = pool.addUtf8("b");
        ConstantPool constants = pool.getFinalConstantPool();

        LocalVariable[] lvt = {
                new LocalVariable(2, 4, sName, sDesc, 1, constants),
                new LocalVariable(10, 4, sName, sDesc, 1, constants),
                new LocalVariable(2, 4, aName, sDesc, 2, constants),
                new LocalVariable(10, 4, bName, sDesc, 2, constants)
        };
        LocalVariableTable table = new LocalVariableTable(lvtAttr, 2 + 10 * lvt.length, lvt, constants);
        byte[] bytecode = new byte[16];
        Code code = new Code(codeAttr, 12 + bytecode.length + 6 + table.getLength(), 2, 4, bytecode, null, new Attribute[] { table }, constants);
        Method method = new Method(Const.ACC_PUBLIC | Const.ACC_STATIC, name, descriptor, new Attribute[] { code }, constants);
        cg.setConstantPool(new ConstantPoolGen(constants));
        cg.addMethod(method);

        ClassFile classFile = new ClassFile(cg.getJavaClass());
        ClassFileMethodDeclaration comd = new ClassFileMethodDeclaration(
                null, classFile, method, "run", PrimitiveType.TYPE_VOID, null, Map.of(), Map.of(), 1);
        LocalVariableMaker maker = new LocalVariableMaker(new TypeMaker(new ClassPathLoader()), comd, false);

        AbstractLocalVariable s = maker.getLocalVariableInAssignment(Map.of(), 1, 2, ObjectType.TYPE_STRING);
        assertSame(s, maker.getLocalVariableInNullAssignment(1, 4, ObjectType.TYPE_OBJECT));
        assertSame(s, maker.getLocalVariableInNullAssignment(1, 8, ObjectType.TYPE_OBJECT));

        AbstractLocalVariable a = maker.getLocalVariableInAssignment(Map.of(), 2, 2, ObjectType.TYPE_STRING);
        assertNotSame(a, maker.getLocalVariableInNullAssignment(2, 8, ObjectType.TYPE_OBJECT));
        assertNotSame(a, maker.getLocalVariableInNullAssignment(3, 8, ObjectType.TYPE_OBJECT));
    }
}
