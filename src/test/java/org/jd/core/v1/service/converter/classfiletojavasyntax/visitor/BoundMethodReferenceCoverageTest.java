package org.jd.core.v1.service.converter.classfiletojavasyntax.visitor;

import org.apache.bcel.classfile.Attribute;
import org.apache.bcel.classfile.Method;
import org.apache.bcel.generic.ClassGen;
import org.apache.bcel.generic.ConstantPoolGen;
import org.jd.core.v1.model.classfile.ClassFile;
import org.jd.core.v1.model.javasyntax.expression.BaseExpression;
import org.jd.core.v1.model.javasyntax.expression.Expression;
import org.jd.core.v1.model.javasyntax.expression.IntegerConstantExpression;
import org.jd.core.v1.model.javasyntax.expression.ObjectTypeReferenceExpression;
import org.jd.core.v1.model.javasyntax.statement.ReturnExpressionStatement;
import org.jd.core.v1.model.javasyntax.type.BaseType;
import org.jd.core.v1.model.javasyntax.type.ObjectType;
import org.jd.core.v1.model.javasyntax.type.Types;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.declaration.ClassFileBodyDeclaration;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.declaration.ClassFileMethodDeclaration;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.expression.ClassFileLocalVariableReferenceExpression;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.expression.ClassFileMethodInvocationExpression;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.expression.ClassFileMethodReferenceExpression;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.localvariable.ObjectLocalVariable;
import org.junit.Test;

import java.util.List;
import java.util.Map;

import static org.apache.bcel.Const.ACC_PUBLIC;
import static org.apache.bcel.Const.ACC_STATIC;
import static org.apache.bcel.Const.ACC_SYNTHETIC;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

public class BoundMethodReferenceCoverageTest {
    private static final ObjectType OWNER = new ObjectType("example/Owner", "example.Owner", "Owner");
    private static final ObjectType OTHER = new ObjectType("example/Other", "example.Other", "Other");
    private static final String ACCESSOR = "access$target";
    private static final String NO_ARGUMENTS = "()Ljava/lang/String;";
    private static final String ONE_ARGUMENT = "(Ljava/lang/String;)Ljava/lang/String;";
    private static final String RECEIVER_ONLY = "(Lexample/Owner;)Ljava/lang/String;";
    private static final String RECEIVER_AND_ARGUMENT = "(Lexample/Owner;Ljava/lang/String;)Ljava/lang/String;";

    @Test
    public void testRestoresBoundReferenceWithoutArguments() {
        ClassFileMethodDeclaration accessor = accessor(ACC_SYNTHETIC, RECEIVER_ONLY, OWNER, call(local(0), null, NO_ARGUMENTS));
        UpdateBridgeMethodVisitor visitor = visitor(accessor);
        ClassFileMethodReferenceExpression reference = reference(local(2), OWNER, ACCESSOR, RECEIVER_ONLY);

        assertRestored(visitor, reference, NO_ARGUMENTS);
    }

    @Test
    public void testRestoresBoundReferenceWithArgument() {
        BaseExpression argument = new ClassFileLocalVariableReferenceExpression(1, 0,
                new ObjectLocalVariable(null, 1, 0, ObjectType.TYPE_STRING, "argument"));
        ClassFileMethodDeclaration accessor = accessor(ACC_SYNTHETIC, RECEIVER_AND_ARGUMENT,
                new Types(OWNER, ObjectType.TYPE_STRING), call(local(0), argument, ONE_ARGUMENT));
        UpdateBridgeMethodVisitor visitor = visitor(accessor);

        assertRestored(visitor, reference(local(2), OWNER, ACCESSOR, RECEIVER_AND_ARGUMENT), ONE_ARGUMENT);
    }

    @Test
    public void testKeepsTypeReferenceAndOrdinaryMethodReference() {
        UpdateBridgeMethodVisitor visitor = visitor(accessor(ACC_SYNTHETIC, RECEIVER_ONLY, OWNER, call(local(0), null, NO_ARGUMENTS)));
        assertUnchanged(visitor, reference(new ObjectTypeReferenceExpression(OWNER), OWNER, ACCESSOR, RECEIVER_ONLY));
        assertUnchanged(visitor, reference(local(2), OWNER, "target", NO_ARGUMENTS));
    }

    @Test
    public void testKeepsReferenceWithoutMatchingAccessor() {
        UpdateBridgeMethodVisitor visitor = visitor(accessor(ACC_SYNTHETIC, RECEIVER_ONLY, OWNER, call(local(0), null, NO_ARGUMENTS)));
        assertUnchanged(visitor, reference(local(2), OTHER, ACCESSOR, RECEIVER_ONLY));
        assertUnchanged(visitor, reference(local(2), OWNER, "access$missing", RECEIVER_ONLY));
    }

    @Test
    public void testKeepsNonSyntheticAccessor() {
        UpdateBridgeMethodVisitor visitor = visitor(accessor(0, RECEIVER_ONLY, OWNER, call(local(0), null, NO_ARGUMENTS)));
        assertUnchanged(visitor, reference(local(2), OWNER, ACCESSOR, RECEIVER_ONLY));
    }

    @Test
    public void testKeepsAccessorWithoutInstanceInvocation() {
        UpdateBridgeMethodVisitor visitor = visitor(accessor(ACC_SYNTHETIC, NO_ARGUMENTS, null, new IntegerConstantExpression(1)));
        assertUnchanged(visitor, reference(local(2), OWNER, ACCESSOR, NO_ARGUMENTS));

        visitor = visitor(accessor(ACC_SYNTHETIC, NO_ARGUMENTS, null,
                call(new ObjectTypeReferenceExpression(OWNER), null, NO_ARGUMENTS)));
        assertUnchanged(visitor, reference(local(2), OWNER, ACCESSOR, NO_ARGUMENTS));
    }

    @Test
    public void testKeepsAccessorWithUnusedParameter() {
        UpdateBridgeMethodVisitor visitor = visitor(accessor(ACC_SYNTHETIC, RECEIVER_AND_ARGUMENT,
                new Types(OWNER, ObjectType.TYPE_STRING), call(local(0), null, NO_ARGUMENTS)));
        assertUnchanged(visitor, reference(local(2), OWNER, ACCESSOR, RECEIVER_AND_ARGUMENT));
    }

    @Test
    public void testKeepsAccessorWhenReceiverChangesAfterInitialization() {
        ClassFileMethodDeclaration accessor = accessor(ACC_SYNTHETIC, RECEIVER_ONLY, OWNER, call(local(0), null, NO_ARGUMENTS));
        UpdateBridgeMethodVisitor visitor = visitor(accessor);
        accessor.setStatements(new ReturnExpressionStatement(call(local(1), null, NO_ARGUMENTS)));

        assertUnchanged(visitor, reference(local(2), OWNER, ACCESSOR, RECEIVER_ONLY));
    }

    @Test
    public void testKeepsAccessorWithoutReceiverParameterAfterInitialization() {
        ClassFileMethodDeclaration accessor = accessor(ACC_SYNTHETIC, NO_ARGUMENTS, null, new IntegerConstantExpression(1));
        UpdateBridgeMethodVisitor visitor = visitor(accessor);
        accessor.setStatements(new ReturnExpressionStatement(call(local(0), null, NO_ARGUMENTS)));

        assertUnchanged(visitor, reference(local(2), OWNER, ACCESSOR, NO_ARGUMENTS));
    }

    private static ClassFileMethodDeclaration accessor(int flags, String descriptor, BaseType parameters, Expression body) {
        ClassGen owner = new ClassGen("example.Owner", "java.lang.Object", "Owner.java", ACC_PUBLIC, new String[0]);
        ConstantPoolGen pool = owner.getConstantPool();
        Method method = new Method(ACC_STATIC | flags, pool.addUtf8(ACCESSOR), pool.addUtf8(descriptor),
                new Attribute[0], pool.getConstantPool());
        ClassFile classFile = new ClassFile(owner.getJavaClass());
        ClassFileBodyDeclaration declaration = new ClassFileBodyDeclaration(classFile, Map.of(), Map.of(), null);
        ClassFileMethodDeclaration accessor = new ClassFileMethodDeclaration(declaration, classFile, method, ACCESSOR,
                ObjectType.TYPE_STRING, parameters, Map.of(), Map.of(), 1);
        accessor.setStatements(new ReturnExpressionStatement(body));
        declaration.setMethodDeclarations(List.of(accessor));
        return accessor;
    }

    private static UpdateBridgeMethodVisitor visitor(ClassFileMethodDeclaration accessor) {
        UpdateBridgeMethodVisitor visitor = new UpdateBridgeMethodVisitor(null);
        assertTrue(visitor.init(accessor.getBodyDeclaration()));
        return visitor;
    }

    private static ClassFileLocalVariableReferenceExpression local(int index) {
        return new ClassFileLocalVariableReferenceExpression(1, 0, new ObjectLocalVariable(null, index, 0, OWNER, "receiver"));
    }

    private static ClassFileMethodInvocationExpression call(Expression receiver, BaseExpression arguments, String descriptor) {
        return new ClassFileMethodInvocationExpression(1, ObjectType.TYPE_STRING, receiver, OWNER.getInternalName(),
                "target", descriptor, arguments, null);
    }

    private static ClassFileMethodReferenceExpression reference(Expression receiver, ObjectType owner, String name, String descriptor) {
        return new ClassFileMethodReferenceExpression(7, ObjectType.TYPE_OBJECT, receiver, owner.getInternalName(), name, descriptor, ONE_ARGUMENT);
    }

    private static void assertUnchanged(UpdateBridgeMethodVisitor visitor, ClassFileMethodReferenceExpression reference) {
        assertSame(reference, visitor.updateExpression(reference));
    }

    private static void assertRestored(UpdateBridgeMethodVisitor visitor, ClassFileMethodReferenceExpression reference, String descriptor) {
        Expression expression = visitor.updateExpression(reference);
        assertTrue(expression instanceof ClassFileMethodReferenceExpression);
        ClassFileMethodReferenceExpression restored = (ClassFileMethodReferenceExpression) expression;
        assertEquals("target", restored.getName());
        assertEquals(descriptor, restored.getDescriptor());
        assertEquals(OWNER.getInternalName(), restored.getInternalTypeName());
        assertEquals(reference.getInstantiatedDescriptor(), restored.getInstantiatedDescriptor());
        assertEquals(reference.getLineNumber(), restored.getLineNumber());
        assertEquals(reference.getType(), restored.getType());
        assertSame(reference.getExpression(), restored.getExpression());
    }
}
