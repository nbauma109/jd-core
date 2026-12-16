/*
 * Copyright (c) 2008, 2019 Emmanuel Dupuy.
 * Copyright (c) 2026 Nicolas Baumann (@nbauma109), with Claude Sonnet 5.5.
 * This project is distributed under the GPLv3 license.
 * This is a Copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */
package org.jd.core.v1.service.converter.classfiletojavasyntax.util;

import org.apache.bcel.Const;
import org.apache.bcel.classfile.BootstrapMethod;
import org.apache.bcel.classfile.BootstrapMethods;
import org.apache.bcel.classfile.Constant;
import org.apache.bcel.classfile.ConstantCP;
import org.apache.bcel.classfile.ConstantClass;
import org.apache.bcel.classfile.ConstantDouble;
import org.apache.bcel.classfile.ConstantFloat;
import org.apache.bcel.classfile.ConstantInteger;
import org.apache.bcel.classfile.ConstantLong;
import org.apache.bcel.classfile.ConstantMethodHandle;
import org.apache.bcel.classfile.ConstantMethodType;
import org.apache.bcel.classfile.ConstantNameAndType;
import org.apache.bcel.classfile.ConstantPool;
import org.apache.bcel.classfile.ConstantString;
import org.apache.bcel.classfile.ConstantUtf8;
import org.apache.bcel.classfile.Method;
import org.jd.core.v1.model.classfile.ClassFile;
import org.jd.core.v1.model.javasyntax.AbstractJavaSyntaxVisitor;
import org.jd.core.v1.model.javasyntax.declaration.AbstractNopDeclarationVisitor;
import org.jd.core.v1.model.javasyntax.declaration.BaseFormalParameter;
import org.jd.core.v1.model.javasyntax.declaration.BodyDeclaration;
import org.jd.core.v1.model.javasyntax.declaration.FieldDeclarator;
import org.jd.core.v1.model.javasyntax.declaration.FormalParameter;
import org.jd.core.v1.model.javasyntax.declaration.FormalParameters;
import org.jd.core.v1.model.javasyntax.declaration.MethodDeclaration;
import org.jd.core.v1.model.javasyntax.expression.ArrayExpression;
import org.jd.core.v1.model.javasyntax.expression.BaseExpression;
import org.jd.core.v1.model.javasyntax.expression.BinaryOperatorExpression;
import org.jd.core.v1.model.javasyntax.expression.CastExpression;
import org.jd.core.v1.model.javasyntax.expression.ConstructorReferenceExpression;
import org.jd.core.v1.model.javasyntax.expression.DoubleConstantExpression;
import org.jd.core.v1.model.javasyntax.expression.Expression;
import org.jd.core.v1.model.javasyntax.expression.Expressions;
import org.jd.core.v1.model.javasyntax.expression.FieldReferenceExpression;
import org.jd.core.v1.model.javasyntax.expression.FloatConstantExpression;
import org.jd.core.v1.model.javasyntax.expression.InstanceOfExpression;
import org.jd.core.v1.model.javasyntax.expression.IntegerConstantExpression;
import org.jd.core.v1.model.javasyntax.expression.LambdaIdentifiersExpression;
import org.jd.core.v1.model.javasyntax.expression.LengthExpression;
import org.jd.core.v1.model.javasyntax.expression.LongConstantExpression;
import org.jd.core.v1.model.javasyntax.expression.MethodInvocationExpression;
import org.jd.core.v1.model.javasyntax.expression.MethodReferenceExpression;
import org.jd.core.v1.model.javasyntax.expression.NewArray;
import org.jd.core.v1.model.javasyntax.expression.NewExpression;
import org.jd.core.v1.model.javasyntax.expression.NoExpression;
import org.jd.core.v1.model.javasyntax.expression.NullExpression;
import org.jd.core.v1.model.javasyntax.expression.ParenthesesExpression;
import org.jd.core.v1.model.javasyntax.expression.ObjectTypeReferenceExpression;
import org.jd.core.v1.model.javasyntax.expression.PostOperatorExpression;
import org.jd.core.v1.model.javasyntax.expression.PreOperatorExpression;
import org.jd.core.v1.model.javasyntax.expression.QualifiedSuperExpression;
import org.jd.core.v1.model.javasyntax.expression.StringConstantExpression;
import org.jd.core.v1.model.javasyntax.expression.SuperExpression;
import org.jd.core.v1.model.javasyntax.expression.ThisExpression;
import org.jd.core.v1.model.javasyntax.expression.TypeReferenceDotClassExpression;
import org.jd.core.v1.model.javasyntax.statement.BaseStatement;
import org.jd.core.v1.model.javasyntax.statement.ExpressionStatement;
import org.jd.core.v1.model.javasyntax.statement.ReturnExpressionStatement;
import org.jd.core.v1.model.javasyntax.statement.Statement;
import org.jd.core.v1.model.javasyntax.statement.Statements;
import org.jd.core.v1.model.javasyntax.statement.SwitchStatement;
import org.jd.core.v1.model.javasyntax.statement.ThrowStatement;
import org.jd.core.v1.model.javasyntax.type.BaseType;
import org.jd.core.v1.model.javasyntax.type.InnerObjectType;
import org.jd.core.v1.model.javasyntax.type.GenericType;
import org.jd.core.v1.model.javasyntax.type.ObjectType;
import org.jd.core.v1.model.javasyntax.type.PrimitiveType;
import org.jd.core.v1.model.javasyntax.type.Type;
import org.jd.core.v1.model.javasyntax.type.TypeParameterWithTypeBounds;
import org.jd.core.v1.model.javasyntax.type.WildcardTypeArgument;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.ControlFlowGraph;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.declaration.ClassFileBodyDeclaration;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.declaration.ClassFileClassDeclaration;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.declaration.ClassFileConstructorOrMethodDeclaration;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.declaration.ClassFileFieldDeclaration;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.declaration.ClassFileFormalParameter;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.declaration.ClassFileMethodDeclaration;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.declaration.ClassFileTypeDeclaration;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.expression.ClassFileCmpExpression;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.expression.ClassFileLocalVariableReferenceExpression;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.expression.ClassFileFieldReferenceExpression;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.expression.ClassFileMethodInvocationExpression;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.expression.ClassFileInstanceOfPatternExpression;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.expression.ClassFileConstructorReferenceExpression;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.expression.ClassFileMethodReferenceExpression;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.expression.ClassFileMethodReferenceLambdaExpression;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.expression.ClassFileNewExpression;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.expression.ClassFileTypeSwitchExpression;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.statement.ClassFileMonitorEnterStatement;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.statement.ClassFileMonitorExitStatement;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.localvariable.AbstractLocalVariable;
import org.jd.core.v1.service.converter.classfiletojavasyntax.util.TypeMaker.TypeTypes;
import org.jd.core.v1.service.converter.classfiletojavasyntax.visitor.CreateInstructionsVisitor;
import org.jd.core.v1.service.converter.classfiletojavasyntax.visitor.EraseTypeArgumentVisitor;
import org.jd.core.v1.service.converter.classfiletojavasyntax.visitor.RenameLocalVariablesVisitor;
import org.jd.core.v1.service.converter.classfiletojavasyntax.visitor.RestoreMethodReferenceVisitor;
import org.jd.core.v1.service.converter.classfiletojavasyntax.visitor.ReplaceLocalVariableVisitor;
import org.jd.core.v1.service.converter.classfiletojavasyntax.visitor.SearchFirstLineNumberVisitor;
import org.jd.core.v1.util.DefaultList;
import org.jd.core.v1.util.DefaultStack;
import org.jd.core.v1.util.StringConstants;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.StreamSupport;

import static org.apache.bcel.Const.*;
import static org.jd.core.v1.model.javasyntax.statement.ReturnStatement.RETURN;
import static org.jd.core.v1.model.javasyntax.type.ObjectType.TYPE_CLASS;
import static org.jd.core.v1.model.javasyntax.type.ObjectType.TYPE_OBJECT;
import static org.jd.core.v1.model.javasyntax.type.ObjectType.TYPE_UNDEFINED_OBJECT;
import static org.jd.core.v1.model.javasyntax.type.PrimitiveType.FLAG_BOOLEAN;
import static org.jd.core.v1.model.javasyntax.type.PrimitiveType.FLAG_DOUBLE;
import static org.jd.core.v1.model.javasyntax.type.PrimitiveType.FLAG_FLOAT;
import static org.jd.core.v1.model.javasyntax.type.PrimitiveType.FLAG_LONG;
import static org.jd.core.v1.model.javasyntax.type.PrimitiveType.MAYBE_BOOLEAN_TYPE;
import static org.jd.core.v1.model.javasyntax.type.PrimitiveType.MAYBE_BYTE_TYPE;
import static org.jd.core.v1.model.javasyntax.type.PrimitiveType.MAYBE_NEGATIVE_BYTE_TYPE;
import static org.jd.core.v1.model.javasyntax.type.PrimitiveType.TYPE_BOOLEAN;
import static org.jd.core.v1.model.javasyntax.type.PrimitiveType.TYPE_BYTE;
import static org.jd.core.v1.model.javasyntax.type.PrimitiveType.TYPE_CHAR;
import static org.jd.core.v1.model.javasyntax.type.PrimitiveType.TYPE_DOUBLE;
import static org.jd.core.v1.model.javasyntax.type.PrimitiveType.TYPE_FLOAT;
import static org.jd.core.v1.model.javasyntax.type.PrimitiveType.TYPE_INT;
import static org.jd.core.v1.model.javasyntax.type.PrimitiveType.TYPE_LONG;
import static org.jd.core.v1.model.javasyntax.type.PrimitiveType.TYPE_SHORT;
import static org.jd.core.v1.model.javasyntax.type.PrimitiveType.TYPE_VOID;

public class ByteCodeParser {
    private static final JsrReturnAddressExpression JSR_RETURN_ADDRESS_EXPRESSION = new JsrReturnAddressExpression();

    private final MemberVisitor memberVisitor = new MemberVisitor();
    private final SearchFirstLineNumberVisitor searchFirstLineNumberVisitor = new SearchFirstLineNumberVisitor();
    private final EraseTypeArgumentVisitor eraseTypeArgumentVisitor = new EraseTypeArgumentVisitor();
    private final LambdaParameterNamesVisitor lambdaParameterNamesVisitor = new LambdaParameterNamesVisitor();
    private final RenameLocalVariablesVisitor renameLocalVariablesVisitor = new RenameLocalVariablesVisitor();

    /** First instruction offset of the loads of local variables and fields. Only used to check for explicit line numbers. */
    private final Map<Expression, Integer> loadStartOffsets = new IdentityHashMap<>();
    /** Offset of the end of the creation of the anonymous classes. Only used to check for explicit line numbers. */
    private final Map<Expression, Integer> anonymousClassEndOffsets = new IdentityHashMap<>();
    /** The receivers which javac null-checks ('Objects.requireNonNull', since Java 9) before it captures them in a method reference */
    private final Set<Expression> nullCheckedReceivers = Collections.newSetFromMap(new IdentityHashMap<>());

    private final TypeMaker typeMaker;
    private final LocalVariableMaker localVariableMaker;
    private final boolean diamondSupported;
    private final boolean genericTypesSupported;
    private final int majorVersion;
    private final String internalTypeName;
    private final Set<String> fieldNamesInScope = new HashSet<>();
    private final Set<String> enclosingTypeNames = new HashSet<>();
    private final ClassFile classFile;
    private final TypeSwitchParser typeSwitchParser;
    private final AbstractTypeParametersToTypeArgumentsBinder typeParametersToTypeArgumentsBinder;
    private final BootstrapMethods attributeBootstrapMethods;
    private final ClassFileBodyDeclaration bodyDeclaration;
    private final Map<String, BaseType> typeBounds;
    private final Type returnedType;
    private final BaseType exceptionTypes;

    public ByteCodeParser(
            TypeMaker typeMaker, LocalVariableMaker localVariableMaker, ClassFile classFile,
            ClassFileBodyDeclaration bodyDeclaration, ClassFileConstructorOrMethodDeclaration comd) {
        this.typeMaker = typeMaker;
        this.localVariableMaker = localVariableMaker;
        this.majorVersion = classFile.getMajorVersion();
        this.diamondSupported = majorVersion >= MAJOR_1_7;
        this.genericTypesSupported = majorVersion >= MAJOR_1_5;
        this.internalTypeName = classFile.getInternalTypeName();
        this.classFile = classFile;
        for (ClassFile cf = classFile; cf != null; cf = cf.getOuterClassFile()) {
            enclosingTypeNames.add(cf.getInternalTypeName());
            for (org.apache.bcel.classfile.Field field : cf.getFields()) {
                fieldNamesInScope.add(field.getName());
            }
        }
        this.attributeBootstrapMethods = classFile.getAttribute(ATTR_BOOTSTRAP_METHODS);
        this.bodyDeclaration = bodyDeclaration;
        this.typeSwitchParser = new TypeSwitchParser(typeMaker, comd.getMethod());
        this.returnedType = comd.getReturnedType();
        this.exceptionTypes = comd.getExceptionTypes();
        this.typeBounds = comd.getTypeBounds();

        if (this.genericTypesSupported) {
            this.typeParametersToTypeArgumentsBinder = new Java5TypeParametersToTypeArgumentsBinder(typeMaker, this.internalTypeName, comd);
        } else {
            this.typeParametersToTypeArgumentsBinder = new JavaTypeParametersToTypeArgumentsBinder();
        }

        // Needed to bind a callee's checked-exception type variable to this method's own (e.g. a method
        // declaring '<E extends Throwable> ... throws E' delegating to a sibling overload also declaring E),
        // not just for void-returning static calls used as statements.
        this.typeParametersToTypeArgumentsBinder.setExceptionTypes(this.exceptionTypes);
    }

    public void parse(BasicBlock basicBlock, Statements statements, DefaultStack<Expression> stack, Deque<Expression> enclosingInstances) {
        ControlFlowGraph cfg = basicBlock.getControlFlowGraph();
        int fromOffset = basicBlock.getFromOffset();
        int toOffset = basicBlock.getToOffset();

        Method method = cfg.getMethod();
        ConstantPool constants = method.getConstantPool();
        byte[] code = method.getCode().getCode();

        Expression indexRef;
        Expression arrayRef;
        Expression valueRef;
        Expression expression1;
        Expression expression2;
        Expression expression3;
        Type type1;
        Type type2;
        Type type3;
        ConstantCP constantMemberRef;
        ConstantNameAndType constantNameAndType;
        String typeName;
        String name;
        String descriptor;
        ObjectType ot;
        int i;
        int count;
        int value;
        AbstractLocalVariable localVariable;

        int opcode;
        int lineNumber;
        int offset = fromOffset;
        Map<Integer, InstanceOfPatternBinding> bindings = findPatternBindings(method, code);
        while (offset < toOffset) {
            int startOffset = offset;
            opcode = code[offset] & 255;
            lineNumber = cfg.getLineNumber(offset);

            Integer skippedLength = skippedInstructionLengths.get(offset);
            if (skippedLength != null) {
                // 'aload; checkcast; astore' which binds the variable of 'o instanceof T v'
                offset += skippedLength;
                continue;
            }

            switch (opcode) {
                case NOP:
                    break;
                case ACONST_NULL:
                    stack.push(new NullExpression(lineNumber, TYPE_UNDEFINED_OBJECT));
                    break;
                case ICONST_M1:
                    stack.push(new IntegerConstantExpression(lineNumber, MAYBE_NEGATIVE_BYTE_TYPE, -1));
                    break;
                case ICONST_0, ICONST_1:
                    stack.push(new IntegerConstantExpression(lineNumber, MAYBE_BOOLEAN_TYPE, opcode - 3));
                    break;
                case ICONST_2, ICONST_3, ICONST_4, ICONST_5:
                    stack.push(new IntegerConstantExpression(lineNumber, MAYBE_BYTE_TYPE, opcode - 3));
                    break;
                case LCONST_0, LCONST_1:
                    stack.push(new LongConstantExpression(lineNumber, opcode - 9L));
                    break;
                case FCONST_0, FCONST_1, FCONST_2:
                    stack.push(new FloatConstantExpression(lineNumber, opcode - 11F));
                    break;
                case DCONST_0, DCONST_1:
                    stack.push(new DoubleConstantExpression(lineNumber, opcode - 14D));
                    break;
                case BIPUSH:
                    value = (byte)(code[++offset] & 255);
                    stack.push(new IntegerConstantExpression(lineNumber, PrimitiveTypeUtil.getPrimitiveTypeFromValue(value), value));
                    break;
                case SIPUSH:
                    value = (short)((code[++offset] & 255) << 8 | code[++offset] & 255);
                    stack.push(new IntegerConstantExpression(lineNumber, PrimitiveTypeUtil.getPrimitiveTypeFromValue(value), value));
                    break;
                case LDC:
                    parseLDC(stack, constants, lineNumber, constants.getConstant(code[++offset] & 255));
                    break;
                case LDC_W, LDC2_W:
                    parseLDC(stack, constants, lineNumber, constants.getConstant((code[++offset] & 255) << 8 | code[++offset] & 255));
                    break;
                case ILOAD:
                    localVariable = localVariableMaker.getLocalVariable(code[++offset] & 255, offset);
                    parseILOAD(statements, stack, lineNumber, offset, localVariable);
                    break;
                case LLOAD, FLOAD, DLOAD:
                    localVariable = localVariableMaker.getLocalVariable(code[++offset] & 255, offset);
                    stack.push(new ClassFileLocalVariableReferenceExpression(lineNumber, offset, localVariable));
                    break;
                case ALOAD:
                    i = code[++offset] & 255;
                    localVariable = localVariableMaker.getLocalVariable(i, offset);
                    if (i == 0 && (method.getAccessFlags() & ACC_STATIC) == 0) {
                        stack.push(new ThisExpression(lineNumber, localVariable.getType()));
                    } else {
                        stack.push(new ClassFileLocalVariableReferenceExpression(lineNumber, offset, localVariable));
                    }
                    break;
                case ILOAD_0, ILOAD_1, ILOAD_2, ILOAD_3:
                    localVariable = localVariableMaker.getLocalVariable(opcode - 26, offset);
                    parseILOAD(statements, stack, lineNumber, offset, localVariable);
                    break;
                case LLOAD_0, LLOAD_1, LLOAD_2, LLOAD_3:
                    localVariable = localVariableMaker.getLocalVariable(opcode - 30, offset);
                    stack.push(new ClassFileLocalVariableReferenceExpression(lineNumber, offset, localVariable));
                    break;
                case FLOAD_0, FLOAD_1, FLOAD_2, FLOAD_3:
                    localVariable = localVariableMaker.getLocalVariable(opcode - 34, offset);
                    stack.push(new ClassFileLocalVariableReferenceExpression(lineNumber, offset, localVariable));
                    break;
                case DLOAD_0, DLOAD_1, DLOAD_2, DLOAD_3:
                    localVariable = localVariableMaker.getLocalVariable(opcode - 38, offset);
                    stack.push(new ClassFileLocalVariableReferenceExpression(lineNumber, offset, localVariable));
                    break;
                case ALOAD_0:
                    localVariable = localVariableMaker.getLocalVariable(0, offset);
                    if ((method.getAccessFlags() & ACC_STATIC) == 0) {
                        stack.push(new ThisExpression(lineNumber, localVariable.getType()));
                    } else {
                        stack.push(new ClassFileLocalVariableReferenceExpression(lineNumber, offset, localVariable));
                    }
                    break;
                case ALOAD_1, ALOAD_2, ALOAD_3:
                    localVariable = localVariableMaker.getLocalVariable(opcode - 42, offset);
                    stack.push(new ClassFileLocalVariableReferenceExpression(lineNumber, offset, localVariable));
                    break;
                case IALOAD, LALOAD, FALOAD, DALOAD, AALOAD, BALOAD, CALOAD, SALOAD:
                    indexRef = stack.pop();
                    arrayRef = stack.pop();
                    arrayRef = completeNewArray(statements, stack, arrayRef);
                    stack.push(new ArrayExpression(lineNumber, arrayRef, indexRef));
                    break;
                case ISTORE, LSTORE, FSTORE, DSTORE:
                    valueRef = stack.pop();
                    valueRef = widenStoredValue(stack, valueRef, typeStoredBy(opcode));
                    localVariable = getLocalVariableInAssignment(code[++offset] & 255, offset + 2, valueRef);
                    localVariable.setAssigned(true);
                    parseSTORE(statements, stack, lineNumber, offset, localVariable, valueRef);
                    break;
                case ASTORE:
                    valueRef = stack.pop();
                    localVariable = getLocalVariableInAssignment(code[++offset] & 255, offset + 1, valueRef);
                    parseASTORE(statements, stack, lineNumber, offset, localVariable, valueRef);
                    break;
                case ISTORE_0, ISTORE_1, ISTORE_2, ISTORE_3:
                    valueRef = stack.pop();
                    localVariable = getLocalVariableInAssignment(opcode - 59, offset + 1, valueRef);
                    parseSTORE(statements, stack, lineNumber, offset, localVariable, valueRef);
                    break;
                case LSTORE_0, LSTORE_1, LSTORE_2, LSTORE_3:
                    valueRef = stack.pop();
                    valueRef = widenStoredValue(stack, valueRef, TYPE_LONG);
                    localVariable = getLocalVariableInAssignment(opcode - 63, offset + 1, valueRef);
                    parseSTORE(statements, stack, lineNumber, offset, localVariable, valueRef);
                    break;
                case FSTORE_0, FSTORE_1, FSTORE_2, FSTORE_3:
                    valueRef = stack.pop();
                    valueRef = widenStoredValue(stack, valueRef, TYPE_FLOAT);
                    localVariable = getLocalVariableInAssignment(opcode - 67, offset + 1, valueRef);
                    parseSTORE(statements, stack, lineNumber, offset, localVariable, valueRef);
                    break;
                case DSTORE_0, DSTORE_1, DSTORE_2, DSTORE_3:
                    valueRef = stack.pop();
                    valueRef = widenStoredValue(stack, valueRef, TYPE_DOUBLE);
                    localVariable = getLocalVariableInAssignment(opcode - 71, offset + 1, valueRef);
                    parseSTORE(statements, stack, lineNumber, offset, localVariable, valueRef);
                    break;
                case ASTORE_0, ASTORE_1, ASTORE_2, ASTORE_3:
                    valueRef = stack.pop();
                    localVariable = getLocalVariableInAssignment(opcode - 75, offset + 1, valueRef);
                    parseASTORE(statements, stack, lineNumber, offset, localVariable, valueRef);
                    break;
                case IASTORE, LASTORE, FASTORE, DASTORE, BASTORE, CASTORE, SASTORE:
                    valueRef = stack.pop();
                    indexRef = stack.pop();
                    arrayRef = completeStoredArray(statements, stack, stack.pop());
                    createAssignment(statements, stack, lineNumber, new ArrayExpression(lineNumber, arrayRef, indexRef), valueRef, !isDuplicate(code, offset + 1));
                    break;
                case AASTORE:
                    valueRef = stack.pop();
                    indexRef = stack.pop();
                    arrayRef = completeStoredArray(statements, stack, stack.pop());
                    type1 = arrayRef.getType();
                    type2 = type1.createType(type1.getDimension()>0 ? type1.getDimension()-1 : 0);
                    typeParametersToTypeArgumentsBinder.bindParameterTypesWithArgumentTypes(type2, valueRef);
                    parseAASTORE(statements, stack, lineNumber, new ArrayExpression(lineNumber, arrayRef, indexRef), valueRef);
                    break;
                case POP, POP2:
                    expression1 = stack.pop();
                    if (expression1.isMethodInvocationExpression() && "getClass".equals(expression1.getName())
                            && (expression1.getExpression().getType().isInnerObjectType() || isEnclosingInstanceNullCheck(expression1, stack))) {
                        // (the Eclipse compiler and 'javac' before Java 9 check that way that the instance which qualifies a creation is not null)
                        enclosingInstances.push(expression1.getExpression());
                    } else if (isSyntheticMethodReferenceNullCheck(expression1, stack)) {
                        // javac emits 'dup + Objects.requireNonNull + pop' before bound method references
                        // and before qualified inner-class instantiations ('outer.new Inner(...)').
                        // Keep it on bytecode stack for invokedynamic capture, but don't print as a source statement.
                        MethodInvocationExpression nullCheck = (MethodInvocationExpression) expression1;
                        Expression outerCandidate = nullCheck.getParameters().getFirst();
                        nullCheckedReceivers.add(outerCandidate);
                        if (isPendingInnerClassConstruction(stack)) {
                            // Only a 'NEW innerType' still awaiting its INVOKESPECIAL <init> can be
                            // qualified by this outer instance; otherwise this is the receiver of a
                            // bound method reference, consumed by the following INVOKEDYNAMIC, and must
                            // not be kept as a stale qualifier for some later, unrelated NEW. The outer
                            // instance's own type is not necessarily an inner type (e.g. 'outer.new
                            // Inner()' where 'Outer' is top-level), so it cannot gate this decision.
                            enclosingInstances.push(outerCandidate);
                        }
                    } else if (!expression1.isLocalVariableReferenceExpression() && !expression1.isFieldReferenceExpression() && !expression1.isThisExpression()) {
                        typeParametersToTypeArgumentsBinder.bindParameterTypesWithArgumentTypes(TYPE_OBJECT, expression1);
                        statements.add(new ExpressionStatement(expression1.isCastExpression()? expression1.getExpression() : expression1));
                    }
                    break;
                case DUP: // ..., value => ..., value, value
                    expression1 = stack.pop();
                    stack.push(expression1);
                    stack.push(expression1);
                    break;
                case DUP_X1: // ..., value2, value1 => ..., value1, value2, value1
                    expression1 = stack.pop();
                    expression2 = stack.pop();
                    stack.push(expression1);
                    stack.push(expression2);
                    stack.push(expression1);
                    break;
                case DUP_X2:
                    expression1 = stack.pop();
                    expression2 = stack.pop();

                    type2 = expression2.getType();

                    if (TYPE_LONG.equals(type2) || TYPE_DOUBLE.equals(type2)) {
                        // ..., value2, value1 => ..., value1, value2, value1
                        stack.push(expression1);
                    } else {
                        // ..., value3, value2, value1 => ..., value1, value3, value2, value1
                        expression3 = stack.pop();
                        stack.push(expression1);
                        stack.push(expression3);
                    }
                    stack.push(expression2);
                    stack.push(expression1);
                    break;
                case DUP2:
                    expression1 = stack.pop();

                    type1 = expression1.getType();

                    if (TYPE_LONG.equals(type1) || TYPE_DOUBLE.equals(type1)) {
                        // ..., value => ..., value, value
                        stack.push(expression1);
                    } else {
                        // ..., value2, value1 => ..., value2, value1, value2, value1
                        expression2 = stack.pop();
                        stack.push(expression2);
                        stack.push(expression1);
                        stack.push(expression2);
                    }
                    stack.push(expression1);
                    break;
                case DUP2_X1:
                    expression1 = stack.pop();
                    expression2 = stack.pop();

                    type1 = expression1.getType();

                    if (TYPE_LONG.equals(type1) || TYPE_DOUBLE.equals(type1)) {
                        // ..., value2, value1 => ..., value1, value2, value1
                        stack.push(expression1);
                    } else {
                        // ..., value3, value2, value1 => ..., value2, value1, value3, value2, value1
                        expression3 = stack.pop();
                        stack.push(expression2);
                        stack.push(expression1);
                        stack.push(expression3);
                    }
                    stack.push(expression2);
                    stack.push(expression1);
                    break;
                case DUP2_X2:
                    expression1 = stack.pop();
                    expression2 = stack.pop();

                    type1 = expression1.getType();

                    if (TYPE_LONG.equals(type1) || TYPE_DOUBLE.equals(type1)) {
                        type2 = expression2.getType();

                        if (TYPE_LONG.equals(type2) || TYPE_DOUBLE.equals(type2)) {
                            // ..., value2, value1 => ..., value1, value2, value1
                            stack.push(expression1);
                        } else {
                            // ..., value3, value2, value1 => ..., value1, value3, value2, value1
                            expression3 = stack.pop();
                            stack.push(expression1);
                            stack.push(expression3);
                        }
                    } else {
                        expression3 = stack.pop();
                        type3 = expression3.getType();

                        if (TYPE_LONG.equals(type3) || TYPE_DOUBLE.equals(type3)) {
                            // ..., value3, value2, value1 => ..., value2, value1, value3, value2, value1
                            stack.push(expression2);
                            stack.push(expression1);
                        } else {
                            // ..., value4, value3, value2, value1 => ..., value2, value1, value4, value3, value2, value1
                            Expression expression4 = stack.pop();
                            stack.push(expression2);
                            stack.push(expression1);
                            stack.push(expression4);
                        }
                        stack.push(expression3);
                    }
                    stack.push(expression2);
                    stack.push(expression1);
                    break;
                case SWAP: // ..., value2, value1 => ..., value1, value2
                    expression1 = stack.pop();
                    expression2 = stack.pop();
                    stack.push(expression1);
                    stack.push(expression2);
                    break;
                case IADD:
                    expression2 = stack.pop();
                    expression1 = stack.pop();
                    stack.push(newIntegerBinaryOperatorExpression(lineNumber, expression1, "+", expression2, 6));
                    break;
                case LADD:
                    expression2 = stack.pop();
                    expression1 = stack.pop();
                    stack.push(new BinaryOperatorExpression(lineNumber, TYPE_LONG, expression1, "+", expression2, 6));
                    break;
                case FADD:
                    expression2 = stack.pop();
                    expression1 = stack.pop();
                    stack.push(new BinaryOperatorExpression(lineNumber, TYPE_FLOAT, expression1, "+", expression2, 6));
                    break;
                case DADD:
                    expression2 = stack.pop();
                    expression1 = stack.pop();
                    stack.push(new BinaryOperatorExpression(lineNumber, TYPE_DOUBLE, expression1, "+", expression2, 6));
                    break;
                case ISUB:
                    expression2 = stack.pop();
                    expression1 = stack.pop();
                    stack.push(newIntegerBinaryOperatorExpression(lineNumber, expression1, "-", expression2, 6));
                    break;
                case LSUB:
                    expression2 = stack.pop();
                    expression1 = stack.pop();
                    stack.push(new BinaryOperatorExpression(lineNumber, TYPE_LONG, expression1, "-", expression2, 6));
                    break;
                case FSUB:
                    expression2 = stack.pop();
                    expression1 = stack.pop();
                    stack.push(new BinaryOperatorExpression(lineNumber, TYPE_FLOAT, expression1, "-", expression2, 6));
                    break;
                case DSUB:
                    expression2 = stack.pop();
                    expression1 = stack.pop();
                    stack.push(new BinaryOperatorExpression(lineNumber, TYPE_DOUBLE, expression1, "-", expression2, 6));
                    break;
                case IMUL:
                    expression2 = stack.pop();
                    expression1 = stack.pop();
                    stack.push(newIntegerBinaryOperatorExpression(lineNumber, expression1, "*", expression2, 5));
                    break;
                case LMUL:
                    expression2 = stack.pop();
                    expression1 = stack.pop();
                    stack.push(new BinaryOperatorExpression(lineNumber, TYPE_LONG, expression1, "*", expression2, 5));
                    break;
                case FMUL:
                    expression2 = stack.pop();
                    expression1 = stack.pop();
                    stack.push(new BinaryOperatorExpression(lineNumber, TYPE_FLOAT, expression1, "*", expression2, 5));
                    break;
                case DMUL:
                    expression2 = stack.pop();
                    expression1 = stack.pop();
                    stack.push(new BinaryOperatorExpression(lineNumber, TYPE_DOUBLE, expression1, "*", expression2, 5));
                    break;
                case IDIV:
                    expression2 = stack.pop();
                    expression1 = stack.pop();
                    stack.push(newIntegerBinaryOperatorExpression(lineNumber, expression1, "/", expression2, 5));
                    break;
                case LDIV:
                    expression2 = stack.pop();
                    expression1 = stack.pop();
                    stack.push(new BinaryOperatorExpression(lineNumber, TYPE_LONG, expression1, "/", expression2, 5));
                    break;
                case FDIV:
                    expression2 = stack.pop();
                    expression1 = stack.pop();
                    stack.push(new BinaryOperatorExpression(lineNumber, TYPE_FLOAT, expression1, "/", expression2, 5));
                    break;
                case DDIV:
                    expression2 = stack.pop();
                    expression1 = stack.pop();
                    stack.push(new BinaryOperatorExpression(lineNumber, TYPE_DOUBLE, expression1, "/", expression2, 5));
                    break;
                case IREM:
                    expression2 = stack.pop();
                    expression1 = stack.pop();
                    stack.push(newIntegerBinaryOperatorExpression(lineNumber, expression1, "%", expression2, 5));
                    break;
                case LREM:
                    expression2 = stack.pop();
                    expression1 = stack.pop();
                    stack.push(new BinaryOperatorExpression(lineNumber, TYPE_LONG, expression1, "%", expression2, 5));
                    break;
                case FREM:
                    expression2 = stack.pop();
                    expression1 = stack.pop();
                    stack.push(new BinaryOperatorExpression(lineNumber, TYPE_FLOAT, expression1, "%", expression2, 5));
                    break;
                case DREM:
                    expression2 = stack.pop();
                    expression1 = stack.pop();
                    stack.push(new BinaryOperatorExpression(lineNumber, TYPE_DOUBLE, expression1, "%", expression2, 5));
                    break;
                case INEG, LNEG, FNEG, DNEG:
                    stack.push(newPreArithmeticOperatorExpression(lineNumber, "-", stack.pop()));
                    break;
                case ISHL:
                    expression2 = stack.pop();
                    expression1 = stack.pop();
                    stack.push(newIntegerBinaryOperatorExpression(lineNumber, expression1, "<<", expression2, 7));
                    break;
                case LSHL:
                    expression2 = stack.pop();
                    expression1 = stack.pop();
                    stack.push(new BinaryOperatorExpression(lineNumber, TYPE_LONG, expression1, "<<", expression2, 7));
                    break;
                case ISHR:
                    expression2 = stack.pop();
                    expression1 = stack.pop();
                    stack.push(new BinaryOperatorExpression(lineNumber, TYPE_INT, expression1, ">>", expression2, 7));
                    break;
                case LSHR:
                    expression2 = stack.pop();
                    expression1 = stack.pop();
                    stack.push(new BinaryOperatorExpression(lineNumber, TYPE_LONG, expression1, ">>", expression2, 7));
                    break;
                case IUSHR:
                    expression2 = stack.pop();
                    expression1 = stack.pop();
                    stack.push(newIntegerBinaryOperatorExpression(lineNumber, expression1, ">>>", expression2, 7));
                    break;
                case LUSHR:
                    expression2 = stack.pop();
                    expression1 = stack.pop();
                    stack.push(new BinaryOperatorExpression(lineNumber, TYPE_LONG, expression1, ">>>", expression2, 7));
                    break;
                case IAND:
                    expression2 = stack.pop();
                    expression1 = stack.pop();
                    stack.push(newIntegerOrBooleanBinaryOperatorExpression(lineNumber, expression1, "&", expression2, 10));
                    break;
                case LAND:
                    expression2 = stack.pop();
                    expression1 = stack.pop();
                    stack.push(new BinaryOperatorExpression(lineNumber, TYPE_LONG, expression1, "&", expression2, 10));
                    break;
                case IOR:
                    expression2 = stack.pop();
                    expression1 = stack.pop();
                    stack.push(newIntegerOrBooleanBinaryOperatorExpression(lineNumber, expression1, "|", expression2, 12));
                    break;
                case LOR:
                    expression2 = stack.pop();
                    expression1 = stack.pop();
                    stack.push(new BinaryOperatorExpression(lineNumber, TYPE_LONG, expression1, "|", expression2, 12));
                    break;
                case IXOR:
                    expression2 = stack.pop();
                    expression1 = stack.pop();
                    stack.push(newIntegerOrBooleanBinaryOperatorExpression(lineNumber, expression1, "^", expression2, 11));
                    break;
                case LXOR:
                    expression2 = stack.pop();
                    expression1 = stack.pop();
                    stack.push(new BinaryOperatorExpression(lineNumber, TYPE_LONG, expression1, "^", expression2, 11));
                    break;
                case IINC:
                    localVariable = localVariableMaker.getLocalVariable(code[++offset] & 255, offset);
                    // The offset of the expressions is the one of the index of the variable, as it always was
                    int variableIndexOffset = offset;
                    count = (byte)(code[++offset] & 255);
                    offset += parseIINC(statements, stack, lineNumber, variableIndexOffset, localVariable, count, new FollowingCode(code, offset + 1, toOffset));
                    break;
                case I2L:
                    stack.push(new CastExpression(lineNumber, TYPE_LONG, forceExplicitCastExpression(stack.pop())));
                    break;
                case I2F:
                    stack.push(new CastExpression(lineNumber, TYPE_FLOAT, forceExplicitCastExpression(stack.pop())));
                    break;
                case I2D, L2D, F2D:
                    stack.push(new CastExpression(lineNumber, TYPE_DOUBLE, forceExplicitCastExpression(stack.pop())));
                    break;
                case L2I, F2I, D2I:
                    stack.push(new CastExpression(lineNumber, TYPE_INT, forceExplicitCastExpression(stack.pop())));
                    break;
                case L2F, D2F:
                    stack.push(new CastExpression(lineNumber, TYPE_FLOAT, forceExplicitCastExpression(stack.pop())));
                    break;
                case F2L, D2L:
                    stack.push(new CastExpression(lineNumber, TYPE_LONG, forceExplicitCastExpression(stack.pop())));
                    break;
                case I2B:
                    stack.push(new CastExpression(lineNumber, TYPE_BYTE, forceExplicitCastExpression(stack.pop())));
                    break;
                case I2C:
                    stack.push(new CastExpression(lineNumber, TYPE_CHAR, forceExplicitCastExpression(stack.pop())));
                    break;
                case I2S:
                    stack.push(new CastExpression(lineNumber, TYPE_SHORT, forceExplicitCastExpression(stack.pop())));
                    break;
                case LCMP:
                    expression2 = stack.pop();
                    expression1 = stack.pop();
                    stack.push(new ClassFileCmpExpression(lineNumber, expression1, expression2, 0));
                    break;
                case FCMPL, DCMPL:
                    expression2 = stack.pop();
                    expression1 = stack.pop();
                    stack.push(new ClassFileCmpExpression(lineNumber, expression1, expression2, -1));
                    break;
                case FCMPG, DCMPG:
                    expression2 = stack.pop();
                    expression1 = stack.pop();
                    stack.push(new ClassFileCmpExpression(lineNumber, expression1, expression2, 1));
                    break;
                case IFEQ:
                    parseIF(stack, lineNumber, basicBlock, "!=", "==", 8);
                    offset += 2; // Skip branch offset
                    break;
                case IFNE:
                    parseIF(stack, lineNumber, basicBlock, "==", "!=", 8);
                    offset += 2; // Skip branch offset
                    break;
                case IFLT:
                    parseIF(stack, lineNumber, basicBlock, ">=", "<", 7);
                    offset += 2; // Skip branch offset
                    break;
                case IFGE:
                    parseIF(stack, lineNumber, basicBlock, "<", ">=", 7);
                    offset += 2; // Skip branch offset
                    break;
                case IFGT:
                    parseIF(stack, lineNumber, basicBlock, "<=", ">", 7);
                    offset += 2; // Skip branch offset
                    break;
                case IFLE:
                    parseIF(stack, lineNumber, basicBlock, ">", "<=", 7);
                    offset += 2; // Skip branch offset
                    break;
                case IF_ICMPEQ, IF_ACMPEQ:
                    expression2 = stack.pop();
                    expression1 = stack.pop();
                    stack.push(newIntegerOrBooleanComparisonOperatorExpression(lineNumber, expression1, basicBlock.mustInverseCondition() ? "!=" : "==", expression2, 9));
                    offset += 2; // Skip branch offset
                    break;
                case IF_ICMPNE, IF_ACMPNE:
                    expression2 = stack.pop();
                    expression1 = stack.pop();
                    stack.push(newIntegerOrBooleanComparisonOperatorExpression(lineNumber, expression1, basicBlock.mustInverseCondition() ? "==" : "!=", expression2, 9));
                    offset += 2; // Skip branch offset
                    break;
                case IF_ICMPLT:
                    expression2 = stack.pop();
                    expression1 = stack.pop();
                    stack.push(newIntegerComparisonOperatorExpression(lineNumber, expression1, basicBlock.mustInverseCondition() ? ">=" : "<", expression2, 8));
                    offset += 2; // Skip branch offset
                    break;
                case IF_ICMPGE:
                    expression2 = stack.pop();
                    expression1 = stack.pop();
                    stack.push(newIntegerComparisonOperatorExpression(lineNumber, expression1, basicBlock.mustInverseCondition() ? "<" : ">=", expression2, 8));
                    offset += 2; // Skip branch offset
                    break;
                case IF_ICMPGT:
                    expression2 = stack.pop();
                    expression1 = stack.pop();
                    stack.push(newIntegerComparisonOperatorExpression(lineNumber, expression1, basicBlock.mustInverseCondition() ? "<=" : ">", expression2, 8));
                    offset += 2; // Skip branch offset
                    break;
                case IF_ICMPLE:
                    expression2 = stack.pop();
                    expression1 = stack.pop();
                    stack.push(newIntegerComparisonOperatorExpression(lineNumber, expression1, basicBlock.mustInverseCondition() ? ">" : "<=", expression2, 8));
                    offset += 2; // Skip branch offset
                    break;
                case JSR:
                    stack.push(JSR_RETURN_ADDRESS_EXPRESSION);
                    // intended fall through
                case GOTO:
                    offset += 2; // Skip branch offset
                    break;
                case RET:
                    offset++; // Skip index
                    break;
                case TABLESWITCH:
                    offset = offset+4 & 0xFFFC; // Skip padding
                    offset += 4; // Skip default offset

                    int low = (code[offset++] & 255) << 24 | (code[offset++] & 255) << 16 | (code[offset++] & 255) << 8 |  code[offset++] & 255;
                    int high = (code[offset++] & 255) << 24 | (code[offset++] & 255) << 16 | (code[offset++] & 255) << 8 |  code[offset++] & 255;

                    offset += 4 * (high - low + 1) - 1;

                    statements.add(new SwitchStatement(stack.pop(), new DefaultList<>(high - low + 2)));
                    break;
                case LOOKUPSWITCH:
                    offset = offset+4 & 0xFFFC; // Skip padding
                    offset += 4; // Skip default offset

                    count = (code[offset++] & 255) << 24 | (code[offset++] & 255) << 16 | (code[offset++] & 255) << 8 |  code[offset++] & 255;

                    offset += 8 * count - 1;

                    statements.add(new SwitchStatement(stack.pop(), new DefaultList<>(count+1)));
                    break;
                case IRETURN, LRETURN, FRETURN, DRETURN, ARETURN:
                    parseXRETURN(statements, stack, lineNumber);
                    break;
                case Const.RETURN:
                    if (method.isSynthetic() && method.getName().contains("lambda$") && !stack.isEmpty()) {
                        statements.add(new ExpressionStatement(stack.pop()));
                    } else {
                        statements.add(RETURN);
                    }
                    break;
                case GETSTATIC:
                    parseGetStatic(stack, constants, lineNumber, (code[++offset] & 255) << 8 | code[++offset] & 255);
                    break;
                case PUTSTATIC:
                    parsePutStatic(statements, stack, constants, lineNumber, (code[++offset] & 255) << 8 | code[++offset] & 255);
                    break;
                case GETFIELD:
                    parseGetField(stack, constants, lineNumber, (code[++offset] & 255) << 8 | code[++offset] & 255);
                    break;
                case PUTFIELD:
                    parsePutField(statements, stack, constants, lineNumber, (code[++offset] & 255) << 8 | code[++offset] & 255);
                    break;
                case INVOKEVIRTUAL, INVOKESPECIAL, INVOKESTATIC, INVOKEINTERFACE:
                    constantMemberRef = constants.getConstant( (code[++offset] & 255) << 8 | code[++offset] & 255 );
                    typeName = constants.getConstantString(constantMemberRef.getClassIndex(), CONSTANT_Class);
                    ot = typeMaker.makeFromDescriptorOrInternalTypeName(typeName);
                    constantNameAndType = constants.getConstant(constantMemberRef.getNameAndTypeIndex());
                    name = constants.getConstantString(constantNameAndType.getNameIndex(), CONSTANT_Utf8);
                    descriptor = constants.getConstantString(constantNameAndType.getSignatureIndex(), CONSTANT_Utf8);

                    TypeMaker.MethodTypes methodTypes = makeMethodTypes(ot.getInternalName(), name, descriptor);

                    methodTypes.handlePolymorphicSignature(typeName, name);

                    BaseExpression parameters = extractParametersFromStack(statements, stack, methodTypes.getParameterTypes());

                    withoutInheritedLineNumbersAfterAnonymousClass(cfg, parameters, startOffset);

                    if (opcode == INVOKESTATIC) {
                        // javac qualifies an inherited static call made from an anonymous class (e.g. an enum constant body) with
                        // that anonymous class, which has no name to print: leave the call unqualified
                        Expression receiver = ot.getName() == null && ot.getInternalName().equals(internalTypeName)
                                ? NoExpression.NO_EXPRESSION
                                : new ObjectTypeReferenceExpression(lineNumber, unshadowedType(ot));
                        expression1 = typeParametersToTypeArgumentsBinder.newMethodInvocationExpression(lineNumber, receiver, ot, name, descriptor, methodTypes, parameters);
                        if (TYPE_VOID.equals(methodTypes.getReturnedType())) {
                            typeParametersToTypeArgumentsBinder.setExceptionTypes(exceptionTypes);
                            typeParametersToTypeArgumentsBinder.bindParameterTypesWithArgumentTypes(TYPE_OBJECT, expression1);
                            statements.add(new ExpressionStatement(expression1));
                        } else {
                            stack.push(expression1);
                        }
                    } else {
                        expression1 = stack.pop();
                        expression1 = completeNewArray(statements, stack, expression1);
                        expression1 = withExplicitLineNumberOnly(cfg, expression1, lineNumber);
                        if (expression1 instanceof NewExpression newExpression && expression1.getType().isInnerObjectType() && !enclosingInstances.isEmpty()) {
                            Expression outerInstance = enclosingInstances.pop();

                            if (isPassedAsOuterInstance(descriptor, outerInstance)) {
                                newExpression.setQualifier(outerInstance);
                            }
                        }
                        if (expression1.isLocalVariableReferenceExpression()) {
                            ((ClassFileLocalVariableReferenceExpression)expression1).getLocalVariable().typeOnLeft(typeBounds, ot);
                        }
                        if (opcode == INVOKEINTERFACE) {
                            offset += 2; // Skip 'count' and one byte
                        }
                        if (TYPE_VOID.equals(methodTypes.getReturnedType()) || isPolymorphicSignature(methodTypes) && descriptor.endsWith(")V")) {
                            if (opcode == INVOKESPECIAL &&
                                StringConstants.INSTANCE_CONSTRUCTOR.equals(name)) {
                                if (expression1.isNewExpression()) {
                                    typeParametersToTypeArgumentsBinder.updateNewExpression((ClassFileNewExpression)expression1, descriptor, methodTypes, parameters);
                                    if (((ClassFileNewExpression)expression1).getBodyDeclaration() != null) {
                                        anonymousClassEndOffsets.put(expression1, offset);
                                    }
                                    // The Eclipse compiler does not duplicate an object which nothing uses: its creation is a statement
                                    if (stack.isEmpty() || stack.peek() != expression1) {
                                        statements.add(new ExpressionStatement(expression1));
                                    }
                                } else if (ot.getDescriptor().equals(expression1.getType().getDescriptor())) {
                                    statements.add(new ExpressionStatement(typeParametersToTypeArgumentsBinder.newConstructorInvocationExpression(lineNumber, ot, descriptor, methodTypes, parameters)));
                                } else {
                                    statements.add(new ExpressionStatement(typeParametersToTypeArgumentsBinder.newSuperConstructorInvocationExpression(lineNumber, ot, descriptor, methodTypes, parameters)));
                                }
                            } else {
                                expression1 = typeParametersToTypeArgumentsBinder.newMethodInvocationExpression(
                                    lineNumber, getMethodInstanceReference(expression1, ot, name, descriptor, opcode == INVOKESPECIAL), ot, name, descriptor, methodTypes, parameters);
                                typeParametersToTypeArgumentsBinder.bindParameterTypesWithArgumentTypes(TYPE_OBJECT, expression1);
                                statements.add(new ExpressionStatement(expression1));
                            }
                        } else {
                            if (opcode == INVOKEVIRTUAL && "toString".equals(name) && "()Ljava/lang/String;".equals(descriptor)) {
                                typeName = constants.getConstantString(constantMemberRef.getClassIndex(), CONSTANT_Class);
                                if (StringConstants.JAVA_LANG_STRING_BUILDER.equals(typeName) || StringConstants.JAVA_LANG_STRING_BUFFER.equals(typeName)) {
                                    stack.push(StringConcatenationUtil.create(expression1, lineNumber, typeName));
                                    break;
                                }
                            }
                            expression1 = typeParametersToTypeArgumentsBinder.newMethodInvocationExpression(
                                lineNumber, getMethodInstanceReference(expression1, ot, name, descriptor, opcode == INVOKESPECIAL), ot, name, descriptor, methodTypes, parameters);
                            stack.push(isPolymorphicSignature(methodTypes) ? castToDescriptorReturnType(lineNumber, expression1, descriptor) : expression1);
                        }
                    }
                    break;
                case INVOKEDYNAMIC:
                    parseInvokeDynamic(statements, stack, constants, lineNumber, startOffset, (code[++offset] & 255) << 8 | code[++offset] & 255);
                    offset += 2; // Skip 2 bytes
                    break;
                case NEW:
                    typeName = constants.getConstantString((code[++offset] & 255) << 8 | code[++offset] & 255, CONSTANT_Class);
                    stack.push(newNewExpression(lineNumber, typeName));
                    break;
                case NEWARRAY:
                    type1 = PrimitiveTypeUtil.getPrimitiveTypeFromTag( code[++offset] & 255 ).createType(1);
                    stack.push(new NewArray(lineNumber, type1, stack.pop()));
                    break;
                case ANEWARRAY:
                    typeName = constants.getConstantString((code[++offset] & 255) << 8 | code[++offset] & 255, CONSTANT_Class);
                    if (typeName.charAt(0) == '[') {
                        type1 = typeMaker.makeFromDescriptor(typeName);
                        type1 = type1.createType(type1.getDimension()+1);
                    } else {
                        type1 = typeMaker.makeFromInternalTypeName(typeName).createType(1);
                    }
                    if (typeName.endsWith(TYPE_CLASS.getInternalName())) {
                        ot = (ObjectType)type1;
                        if (ot.getTypeArguments() == null) {
                            type1 = ot.createType(WildcardTypeArgument.WILDCARD_TYPE_ARGUMENT);
                        }
                    }
                    stack.push(new NewArray(lineNumber, type1, stack.pop()));
                    break;
                case ARRAYLENGTH:
                    arrayRef = completeNewArray(statements, stack, stack.pop());
                    stack.push(new LengthExpression(lineNumber, arrayRef));
                    break;
                case ATHROW:
                    statements.add(new ThrowStatement(stack.pop()));
                    break;
                case CHECKCAST:
                    typeName = constants.getConstantString((code[++offset] & 255) << 8 | code[++offset] & 255, CONSTANT_Class);
                    type1 = typeMaker.makeFromDescriptorOrInternalTypeName(typeName);
                    expression1 = stack.peek();
                    boolean skipCast = false;
                    if (type1.isObjectType() && expression1.getType().isObjectType()) {
                        ObjectType castObjectType = (ObjectType) type1;
                        ObjectType expressionObjectType = (ObjectType) expression1.getType();
                        // A bytecode checkcast from raw Object to a concrete reference type carries semantic type information.
                        // Keep it even if generic raw-assignability heuristics claim it is assignable.
                        boolean castFromRawObjectToConcreteType = TYPE_OBJECT.rawEquals(expressionObjectType) && !TYPE_OBJECT.rawEquals(castObjectType);
                        skipCast = !castFromRawObjectToConcreteType && typeMaker.isRawTypeAssignable(castObjectType, expressionObjectType);
                    }
                    if (!type1.isObjectType() || !expression1.getType().isObjectType() || !skipCast) {
                        if (expression1.isCastExpression()) {
                            Expression castOperand = expression1.getExpression();
                            boolean functionalExpression = castOperand instanceof LambdaIdentifiersExpression
                                    || castOperand instanceof MethodReferenceExpression
                                    || castOperand instanceof ConstructorReferenceExpression;
                            if (functionalExpression && "java/io/Serializable".equals(expression1.getType().getInternalName())) {
                                ((CastExpression) expression1).setIntersectType(type1);
                            } else {
                                // Skip double cast
                                ((CastExpression) expression1).setType(type1);
                            }
                        } else {
                            boolean castNeeded = true;
                            if (expression1.getType().isGenericType()) {
                                TypeTypes typeTypes = typeMaker.makeTypeTypes(typeName);
                                if (typeTypes != null && typeTypes.getTypeParameters() instanceof TypeParameterWithTypeBounds typeParameterWithTypeBounds) {
                                    String identifier = typeParameterWithTypeBounds.getIdentifier();
                                    if (identifier.equals(expression1.getType().getName())
                                            && type1 instanceof ObjectType ot1
                                            && typeParameterWithTypeBounds.getTypeBounds() instanceof ObjectType ot2
                                            && typeMaker.isRawTypeAssignable(ot1, ot2)) {
                                        castNeeded = false;
                                    }
                                }
                            }
                            if (isImplementationCastOfTypeVariable(expression1, type1)) {
                                castNeeded = false;
                            }
                            // The type of an anonymous class cannot be written: the value keeps the type which the call gives it
                            if (type1 instanceof ObjectType anonymous && anonymous.getDimension() == 0 && LocalVariableMaker.isAnonymousClassName(anonymous.getInternalName())) {
                                castNeeded = false;
                                if (expression1 instanceof ClassFileMethodInvocationExpression call) {
                                    call.setAnonymousCast(true);
                                    call.setAnonymousCastName(anonymous.getInternalName());
                                } else if (expression1 instanceof FieldReferenceExpression field && !(expression1 instanceof ClassFileFieldReferenceExpression)) {
                                    stack.pop();
                                    stack.push(new ClassFileFieldReferenceExpression(field, anonymous.getInternalName()));
                                }
                            }
                            if (castNeeded) {
                                searchFirstLineNumberVisitor.init();
                                expression1.accept(searchFirstLineNumberVisitor);
                                CastExpression castExpression = new CastExpression(searchFirstLineNumberVisitor.getLineNumber(), type1, forceExplicitCastExpression(stack.pop()), true, true);
                                stack.push(castExpression);
                            }
                        }
                    }
                    break;
                case INSTANCEOF:
                    typeName = constants.getConstantString((code[++offset] & 255) << 8 | code[++offset] & 255, CONSTANT_Class);
                    type1 = typeMaker.makeFromDescriptorOrInternalTypeName(typeName);
                    if (type1 == null) {
                        type1 = PrimitiveTypeUtil.getPrimitiveTypeFromDescriptor(typeName);
                    }
                    InstanceOfPatternBinding binding = bindings.get(startOffset);
                    // The Eclipse compiler keeps the tested value in a variable which only the pattern reads: '(v = this.f) instanceof T t' is 'this.f instanceof T t'
                    // (the binding of an operand which is no load is the one of 'dup; astore': the value of the operand is the assignment)
                    boolean keptInATemporary = binding != null && stack.peek().isBinaryOperatorExpression();
                    if (binding != null && (keptInATemporary || isTestedOperand(stack.peek()))) {
                        expression1 = stack.pop();
                        if (keptInATemporary) {
                            localVariableMaker.removeLocalVariable(((ClassFileLocalVariableReferenceExpression) expression1.getLeftExpression()).getLocalVariable());
                            expression1 = expression1.getRightExpression();
                        }
                        valueRef = new CastExpression(lineNumber, type1, expression1, true, true);
                        localVariable = getLocalVariableInAssignment(binding.storeIndex(), binding.storeEndOffset(), valueRef);
                        localVariable.setAssigned(true);
                        localVariable.setDeclared(true);
                        // The variable keeps its type arguments ('o instanceof List<String> list') when it has the class of the test
                        Type patternType = localVariable.getType() instanceof ObjectType variableType && variableType.getDimension() == type1.getDimension()
                                && variableType.getInternalName().equals(type1.getInternalName()) ? variableType : rawQualifiedInstanceOfType(type1);

                        stack.push(new ClassFileInstanceOfPatternExpression(lineNumber, parenthesizedAssignment(expression1), patternType, localVariable));
                    } else {
                        stack.push(new InstanceOfExpression(lineNumber, parenthesizedAssignment(stack.pop()), rawQualifiedInstanceOfType(type1)));
                    }
                    break;
                case MONITORENTER:
                    statements.add(new ClassFileMonitorEnterStatement(stack.pop()));
                    break;
                case MONITOREXIT:
                    statements.add(new ClassFileMonitorExitStatement(stack.pop()));
                    break;
                case WIDE:
                    opcode = code[++offset] & 255;
                    i = (code[++offset] & 255) << 8 | code[++offset] & 255;

                    if (opcode == IINC) {
                        count = (short)( (code[++offset] & 255) << 8 | code[++offset] & 255 );
                        // The reference points to the byte following the 'wide' opcode, as for a plain 'iinc'
                        offset += parseIINC(statements, stack, lineNumber, offset - 4, localVariableMaker.getLocalVariable(i, offset), count, new FollowingCode(code, offset + 1, toOffset));
                    } else {
                        switch (opcode) {
                            case ILOAD:
                                localVariable = localVariableMaker.getLocalVariable(i, offset + 4);
                                // The reference points to the byte following the 'wide' opcode, as for a plain 'iload'
                                parseILOAD(statements, stack, lineNumber, offset - 2, localVariable);
                                break;
                            case LLOAD, FLOAD, DLOAD, ALOAD:
                                stack.push(new ClassFileLocalVariableReferenceExpression(lineNumber, offset, localVariableMaker.getLocalVariable(i, offset)));
                                break;
                            case ISTORE:
                                valueRef = stack.pop();
                                localVariable = getLocalVariableInAssignment(i, offset + 4, valueRef);
                                statements.add(new ExpressionStatement(new BinaryOperatorExpression(lineNumber, localVariable.getType(), new ClassFileLocalVariableReferenceExpression(lineNumber, offset, localVariable), "=", valueRef, 16)));
                                break;
                            case LSTORE:
                                valueRef = stack.pop();
                                localVariable = getLocalVariableInAssignment(i, offset + 4, valueRef);
                                statements.add(new ExpressionStatement(new BinaryOperatorExpression(lineNumber, TYPE_LONG, new ClassFileLocalVariableReferenceExpression(lineNumber, offset, localVariable), "=", valueRef, 16)));
                                break;
                            case FSTORE:
                                valueRef = stack.pop();
                                localVariable = getLocalVariableInAssignment(i, offset + 4, valueRef);
                                statements.add(new ExpressionStatement(new BinaryOperatorExpression(lineNumber, TYPE_FLOAT, new ClassFileLocalVariableReferenceExpression(lineNumber, offset, localVariable), "=", valueRef, 16)));
                                break;
                            case DSTORE:
                                valueRef = stack.pop();
                                localVariable = getLocalVariableInAssignment(i, offset + 4, valueRef);
                                statements.add(new ExpressionStatement(new BinaryOperatorExpression(lineNumber, TYPE_DOUBLE, new ClassFileLocalVariableReferenceExpression(lineNumber, offset, localVariable), "=", valueRef, 16)));
                                break;
                            case ASTORE:
                                valueRef = stack.pop();
                                localVariable = getLocalVariableInAssignment(i, offset + 4, valueRef);
                                parseASTORE(statements, stack, lineNumber, offset, localVariable, valueRef);
                                break;
                            case RET:
                                break;
                        }
                    }
                    break;
                case MULTIANEWARRAY:
                    typeName = constants.getConstantString((code[++offset] & 255) << 8 | code[++offset] & 255, CONSTANT_Class);
                    type1 = typeMaker.makeFromDescriptor(typeName);
                    i = code[++offset] & 255;

                    Expressions dimensions = new Expressions(i);

                    while (i-- > 0) {
                        dimensions.add(stack.pop());
                    }

                    Collections.reverse(dimensions);
                    stack.push(new NewArray(lineNumber, type1, dimensions));
                    break;
                case IFNULL:
                    expression1 = stack.pop();
                    typeParametersToTypeArgumentsBinder.bindParameterTypesWithArgumentTypes(TYPE_OBJECT, expression1);
                    stack.push(new BinaryOperatorExpression(lineNumber, TYPE_BOOLEAN, expression1, basicBlock.mustInverseCondition() ? "!=" : "==", new NullExpression(expression1.getLineNumber(), expression1.getType()), 9));
                    offset += 2; // Skip branch offset
                    checkStack(stack, code, offset);
                    break;
                case IFNONNULL:
                    expression1 = stack.pop();
                    typeParametersToTypeArgumentsBinder.bindParameterTypesWithArgumentTypes(TYPE_OBJECT, expression1);
                    stack.push(new BinaryOperatorExpression(lineNumber, TYPE_BOOLEAN, expression1, basicBlock.mustInverseCondition() ? "==" : "!=", new NullExpression(expression1.getLineNumber(), expression1.getType()), 9));
                    offset += 2; // Skip branch offset
                    checkStack(stack, code, offset);
                    break;
                case JSR_W:
                    stack.push(JSR_RETURN_ADDRESS_EXPRESSION);
                    // intended fall through
                case GOTO_W:
                    offset += 4; // Skip branch offset
                    break;
            }

            recordLoadStartOffset(opcode, startOffset, stack);
            offset++;
        }
    }

    /**
     * Remembers the offset of the first instruction of the loads of a local variable or of a field, to tell later
     * whether their line number is explicitly recorded (see {@link #withExplicitLineNumberOnly}).
     */
    private void recordLoadStartOffset(int opcode, int startOffset, DefaultStack<Expression> stack) {
        if (stack.isEmpty()) {
            return;
        }
        boolean load = opcode == ALOAD || opcode >= ALOAD_0 && opcode <= ALOAD_3 || opcode == GETSTATIC || opcode == GETFIELD;
        if (!load) {
            return;
        }
        Expression expression = stack.peek();
        Integer start = startOffset;
        if (opcode == GETFIELD && expression.isFieldReferenceExpression() && expression.getExpression() != null) {
            start = loadStartOffsets.getOrDefault(expression.getExpression(), startOffset);
        }
        loadStartOffsets.put(expression, start);
    }

    /**
     * The arguments which follow an anonymous class are after its body, which has several lines. javac records no line number for them (they
     * inherit the one of the call, which is before the body) as long as no line number starts between the end of the anonymous class and the
     * call: such a line cannot be the one of these arguments. ECJ records the lines of the arguments, they are kept.
     */
    private void withoutInheritedLineNumbersAfterAnonymousClass(ControlFlowGraph cfg, BaseExpression parameters, int invocationOffset) {
        if (!(parameters instanceof Expressions list) || list.size() < 2) {
            return;
        }

        for (int i = 0; i < list.size() - 1; i++) {
            Integer end = anonymousClassEndOffsets.get(list.get(i));

            if (end != null && !hasLineNumberStart(cfg, end + 1, invocationOffset)) {
                // The arguments up to the next anonymous class
                for (int j = i + 1; j < list.size() && !anonymousClassEndOffsets.containsKey(list.get(j)); j++) {
                    list.set(j, list.get(j).copyTo(Expression.UNKNOWN_LINE_NUMBER));
                }
            }
        }
    }

    private static boolean hasLineNumberStart(ControlFlowGraph cfg, int fromOffset, int toOffset) {
        for (int offset = fromOffset; offset < toOffset; offset++) {
            if (cfg.isLineNumberStart(offset)) {
                return true;
            }
        }
        return false;
    }

    /**
     * javac only records a line number for statements and calls: a field or local variable load in the middle of
     * an expression merely inherits the line of the previous entry. Such an inherited line must not be mistaken for
     * the line on which the receiver of a call is written, so it is replaced by the line of the call. A receiver
     * whose first instruction starts a line number entry (ECJ style) keeps its own line.
     */
    private Expression withExplicitLineNumberOnly(ControlFlowGraph cfg, Expression receiver, int invocationLineNumber) {
        int receiverLineNumber = receiver.getLineNumber();

        if (receiverLineNumber > 0 && receiverLineNumber < invocationLineNumber
         && (receiver.isFieldReferenceExpression() || receiver.isLocalVariableReferenceExpression())) {
            Integer start = loadStartOffsets.get(receiver);

            if (start == null || !cfg.isLineNumberStart(start)) {
                return receiver.copyTo(invocationLineNumber);
            }
        }
        return receiver;
    }

    private static BaseExpression extractParametersFromStack(Statements statements, DefaultStack<Expression> stack, BaseType parameterTypes) {
        if (parameterTypes == null) {
            return null;
        }

        switch (parameterTypes.size()) {
            case 0:
                return null;
            case 1:
                Expression parameter = stack.pop();
                if (parameter.isNewArray()) {
                    parameter = NewArrayMaker.make(statements, parameter);
                }
                return checkIfLastStatementIsAMultiAssignment(statements, parameter);
            default:
                Expressions parameters = new Expressions(parameterTypes.size());
                int count = parameterTypes.size() - 1;

                for (int i=count; i>=0; --i) {
                    if (!stack.isEmpty()) {
                        parameter = stack.pop();
                        if (parameter.isNewArray()) {
                            parameter = NewArrayMaker.make(statements, parameter);
                        }
                        parameters.add(checkIfLastStatementIsAMultiAssignment(statements, parameter));
                    }
                }

                Collections.reverse(parameters);
                return parameters;
        }
    }

    /** Turns the element stores of an array which is used as an operand into its initializer, in the operand and in its copies left on the stack by a dup */
    private static Expression completeNewArray(Statements statements, DefaultStack<Expression> stack, Expression array) {
        if (array.isNewArray()) {
            Expression initialized = NewArrayMaker.make(statements, array);

            if (initialized != array) {
                // DefaultStack.replace stops at the first other value, but a copy below an index is not at the top
                List<Expression> copies = new ArrayList<>(stack.size());

                while (!stack.isEmpty()) {
                    Expression expression = stack.pop();
                    copies.add(expression == array ? initialized : expression);
                }
                Collections.reverse(copies);
                copies.forEach(stack::push);
            }
            return initialized;
        }
        return array;
    }

    /**
     * Completes an array which is the target of a store, unless the store is an element of its initializer: the array of such a
     * store is a duplicate, its original is still on the top of the stack.
     */
    private static Expression completeStoredArray(Statements statements, DefaultStack<Expression> stack, Expression array) {
        if (stack.isEmpty() || stack.peek() != array) {
            return completeNewArray(statements, stack, array);
        }
        return array;
    }

    private static Expression checkIfLastStatementIsAMultiAssignment(Statements statements, Expression parameter) {
        if (!statements.isEmpty()) {
            Expression expression = statements.getLast().getExpression();

            if (expression.isBinaryOperatorExpression() && getLastRightExpression(expression) == parameter) {
                // Return multi assignment expression
                statements.removeLast();
                return expression;
            }
        }

        return parameter;
    }

    /** The type arguments of the branches of such a ternary are only bound once the assignment is created, like those of a call */
    private static boolean isTernaryOfMethodInvocations(Expression value) {
        return value.isTernaryOperatorExpression()
            && isMethodInvocationOrNull(value.getTrueExpression()) && isMethodInvocationOrNull(value.getFalseExpression())
            && (!value.getTrueExpression().isNullExpression() || !value.getFalseExpression().isNullExpression());
    }

    private static boolean isMethodInvocationOrNull(Expression value) {
        return value.isMethodInvocationExpression() || value.isNullExpression() || isTernaryOfMethodInvocations(value);
    }

    private AbstractLocalVariable getLocalVariableInAssignment(int index, int offset, Expression value) {
        Type valueType = value.getType();

        if (value.isNullExpression()) {
            return localVariableMaker.getLocalVariableInNullAssignment(index, offset, valueType);
        }
        if (value.isLocalVariableReferenceExpression()) {
            AbstractLocalVariable valueLocalVariable = ((ClassFileLocalVariableReferenceExpression)value).getLocalVariable();
            AbstractLocalVariable lv = localVariableMaker.getLocalVariableInAssignment(typeBounds, index, offset, valueLocalVariable);
            valueLocalVariable.variableOnLeft(typeBounds, lv);
            return lv;
        }
        if (value.isMethodInvocationExpression() || isTernaryOfMethodInvocations(value)) {
            if (valueType.isObjectType()) {
                // Remove type arguments
                valueType = ((ObjectType)valueType).createType(null);
            } else if (valueType.isGenericType()) {
                valueType = TYPE_UNDEFINED_OBJECT;
            }
        }
        return localVariableMaker.getLocalVariableInAssignment(typeBounds, index, offset, valueType);
    }

    private void parseLDC(DefaultStack<Expression> stack, ConstantPool constants, int lineNumber, Constant constant) {
        switch (constant.getTag()) {
            case CONSTANT_Integer:
                int i = ((ConstantInteger)constant).getBytes();
                stack.push(new IntegerConstantExpression(lineNumber, PrimitiveTypeUtil.getPrimitiveTypeFromValue(i), i));
                break;
            case CONSTANT_Float:
                float f = ((ConstantFloat)constant).getBytes();

                if (Float.compare(f, Integer.MIN_VALUE) == 0) {
                    stack.push(new FieldReferenceExpression(lineNumber, TYPE_INT, new ObjectTypeReferenceExpression(lineNumber, ObjectType.TYPE_INTEGER), StringConstants.JAVA_LANG_INTEGER, StringConstants.MIN_VALUE, "I"));
                } else if (Float.compare(f, Integer.MAX_VALUE) == 0) {
                    stack.push(new FieldReferenceExpression(lineNumber, TYPE_INT, new ObjectTypeReferenceExpression(lineNumber, ObjectType.TYPE_INTEGER), StringConstants.JAVA_LANG_INTEGER, StringConstants.MAX_VALUE, "I"));
                } else if (Float.compare(f, Float.MIN_VALUE) == 0) {
                    stack.push(new FieldReferenceExpression(lineNumber, TYPE_FLOAT, new ObjectTypeReferenceExpression(lineNumber, ObjectType.TYPE_FLOAT), StringConstants.JAVA_LANG_FLOAT, StringConstants.MIN_VALUE, "F"));
                } else if (Float.compare(f, Float.MAX_VALUE) == 0) {
                    stack.push(new FieldReferenceExpression(lineNumber, TYPE_FLOAT, new ObjectTypeReferenceExpression(lineNumber, ObjectType.TYPE_FLOAT), StringConstants.JAVA_LANG_FLOAT, StringConstants.MAX_VALUE, "F"));
                } else if (Float.compare(f, Float.NEGATIVE_INFINITY) == 0) {
                    stack.push(new FieldReferenceExpression(lineNumber, TYPE_FLOAT, new ObjectTypeReferenceExpression(lineNumber, ObjectType.TYPE_FLOAT), StringConstants.JAVA_LANG_FLOAT, "NEGATIVE_INFINITY", "F"));
                } else if (Float.compare(f, Float.POSITIVE_INFINITY) == 0) {
                    stack.push(new FieldReferenceExpression(lineNumber, TYPE_FLOAT, new ObjectTypeReferenceExpression(lineNumber, ObjectType.TYPE_FLOAT), StringConstants.JAVA_LANG_FLOAT, "POSITIVE_INFINITY", "F"));
                } else if (Float.isNaN(f)) {
                    stack.push(new FieldReferenceExpression(lineNumber, TYPE_FLOAT, new ObjectTypeReferenceExpression(lineNumber, ObjectType.TYPE_FLOAT), StringConstants.JAVA_LANG_FLOAT, "NaN", "F"));
                } else {
                    stack.push(new FloatConstantExpression(lineNumber, f));
                }
                break;
            case CONSTANT_Class:
                int typeNameIndex = ((ConstantClass) constant).getNameIndex();
                String typeName = ((ConstantUtf8)constants.getConstant(typeNameIndex)).getBytes();
                Type type = typeMaker.makeFromDescriptorOrInternalTypeName(typeName);
                if (type == null) {
                    type = PrimitiveTypeUtil.getPrimitiveTypeFromDescriptor(typeName);
                }
                stack.push(new TypeReferenceDotClassExpression(lineNumber, type));
                break;
            case CONSTANT_Long:
                long l = ((ConstantLong)constant).getBytes();

                if (Long.compare(l, Integer.MIN_VALUE) == 0) {
                    stack.push(new FieldReferenceExpression(lineNumber, TYPE_INT, new ObjectTypeReferenceExpression(lineNumber, ObjectType.TYPE_INTEGER), StringConstants.JAVA_LANG_INTEGER, StringConstants.MIN_VALUE, "I"));
                } else if (Long.compare(l, Integer.MAX_VALUE) == 0) {
                    stack.push(new FieldReferenceExpression(lineNumber, TYPE_INT, new ObjectTypeReferenceExpression(lineNumber, ObjectType.TYPE_INTEGER), StringConstants.JAVA_LANG_INTEGER, StringConstants.MAX_VALUE, "I"));
                } else if (l == Long.MIN_VALUE) {
                    stack.push(new FieldReferenceExpression(lineNumber, TYPE_LONG, new ObjectTypeReferenceExpression(lineNumber, ObjectType.TYPE_LONG), StringConstants.JAVA_LANG_LONG, StringConstants.MIN_VALUE, "J"));
                } else if (l == Long.MAX_VALUE) {
                    stack.push(new FieldReferenceExpression(lineNumber, TYPE_LONG, new ObjectTypeReferenceExpression(lineNumber, ObjectType.TYPE_LONG), StringConstants.JAVA_LANG_LONG, StringConstants.MAX_VALUE, "J"));
                } else {
                    stack.push(new LongConstantExpression(lineNumber, l));
                }
                break;
            case CONSTANT_Double:
                double d = ((ConstantDouble)constant).getBytes();

                if (Double.compare(d, Float.MIN_VALUE) == 0) {
                    stack.push(new FieldReferenceExpression(lineNumber, TYPE_FLOAT, new ObjectTypeReferenceExpression(lineNumber, ObjectType.TYPE_FLOAT), StringConstants.JAVA_LANG_FLOAT, StringConstants.MIN_VALUE, "F"));
                } else if (Double.compare(d, Float.MAX_VALUE) == 0) {
                    stack.push(new FieldReferenceExpression(lineNumber, TYPE_FLOAT, new ObjectTypeReferenceExpression(lineNumber, ObjectType.TYPE_FLOAT), StringConstants.JAVA_LANG_FLOAT, StringConstants.MAX_VALUE, "F"));
                } else if (Double.compare(d, Integer.MIN_VALUE) == 0) {
                    stack.push(new FieldReferenceExpression(lineNumber, TYPE_INT, new ObjectTypeReferenceExpression(lineNumber, ObjectType.TYPE_INTEGER), StringConstants.JAVA_LANG_INTEGER, StringConstants.MIN_VALUE, "I"));
                } else if (Double.compare(d, Integer.MAX_VALUE) == 0) {
                    stack.push(new FieldReferenceExpression(lineNumber, TYPE_INT, new ObjectTypeReferenceExpression(lineNumber, ObjectType.TYPE_INTEGER), StringConstants.JAVA_LANG_INTEGER, StringConstants.MAX_VALUE, "I"));
                } else if (Double.compare(d, Double.MIN_VALUE) == 0) {
                    stack.push(new FieldReferenceExpression(lineNumber, TYPE_DOUBLE, new ObjectTypeReferenceExpression(lineNumber, ObjectType.TYPE_DOUBLE), StringConstants.JAVA_LANG_DOUBLE, StringConstants.MIN_VALUE, "D"));
                } else if (Double.compare(d, Double.MAX_VALUE) == 0) {
                    stack.push(new FieldReferenceExpression(lineNumber, TYPE_DOUBLE, new ObjectTypeReferenceExpression(lineNumber, ObjectType.TYPE_DOUBLE), StringConstants.JAVA_LANG_DOUBLE, StringConstants.MAX_VALUE, "D"));
                } else if (Double.compare(d, Double.NEGATIVE_INFINITY) == 0) {
                    stack.push(new FieldReferenceExpression(lineNumber, TYPE_DOUBLE, new ObjectTypeReferenceExpression(lineNumber, ObjectType.TYPE_DOUBLE), StringConstants.JAVA_LANG_DOUBLE, "NEGATIVE_INFINITY", "D"));
                } else if (Double.compare(d, Double.POSITIVE_INFINITY) == 0) {
                    stack.push(new FieldReferenceExpression(lineNumber, TYPE_DOUBLE, new ObjectTypeReferenceExpression(lineNumber, ObjectType.TYPE_DOUBLE), StringConstants.JAVA_LANG_DOUBLE, "POSITIVE_INFINITY", "D"));
                } else if (Double.isNaN(d)) {
                    stack.push(new FieldReferenceExpression(lineNumber, TYPE_DOUBLE, new ObjectTypeReferenceExpression(lineNumber, ObjectType.TYPE_DOUBLE), StringConstants.JAVA_LANG_DOUBLE, "NaN", "D"));
                } else if (Double.compare(d, Math.E) == 0) {
                    stack.push(new FieldReferenceExpression(lineNumber, TYPE_DOUBLE, new ObjectTypeReferenceExpression(lineNumber, ObjectType.TYPE_MATH), StringConstants.JAVA_LANG_MATH, "E", "D"));
                } else if (Double.compare(d, Math.PI) == 0) {
                    stack.push(new FieldReferenceExpression(lineNumber, TYPE_DOUBLE, new ObjectTypeReferenceExpression(lineNumber, ObjectType.TYPE_MATH), StringConstants.JAVA_LANG_MATH, "PI", "D"));
                } else {
                    stack.push(new DoubleConstantExpression(lineNumber, d));
                }
                break;
            case CONSTANT_String:
                int stringIndex = ((ConstantString)constant).getStringIndex();
                stack.push(new StringConstantExpression(lineNumber, constants.getConstantString(stringIndex, CONSTANT_Utf8)));
                break;
            default:
                break;
        }
    }

    private byte[] patternBindingsCode;
    private Map<Integer, InstanceOfPatternBinding> patternBindings = Map.of();
    private final Map<Integer, Integer> skippedInstructionLengths = new HashMap<>();

    /** @return true if the expression is one which a pattern tests: a variable, 'this' or a field (the Eclipse compiler reads it again to bind the variable) */
    private static boolean isTestedOperand(Expression expression) {
        return expression.isLocalVariableReferenceExpression() || expression instanceof ThisExpression || expression instanceof FieldReferenceExpression;
    }

    private Map<Integer, InstanceOfPatternBinding> findPatternBindings(Method method, byte[] code) {
        if (patternBindingsCode != code) {
            patternBindingsCode = code;
            patternBindings = InstanceOfPatternBinding.isSupportedBy(majorVersion) ? InstanceOfPatternBinding.find(method) : Map.of();
            skippedInstructionLengths.clear();
            patternBindings.values().forEach(binding -> skippedInstructionLengths.putAll(binding.skippedInstructions(code)));
        }
        return patternBindings;
    }

    private static void parseILOAD(Statements statements, DefaultStack<Expression> stack, int lineNumber, int offset, AbstractLocalVariable localVariable) {
        if (! statements.isEmpty()) {
            Expression expression = statements.getLast().getExpression();

            if (expression.getLineNumber() == lineNumber && expression.isPreOperatorExpression() && expression.getExpression().isLocalVariableReferenceExpression()) {
                ClassFileLocalVariableReferenceExpression cflvre = (ClassFileLocalVariableReferenceExpression)expression.getExpression();

                if (cflvre.getLocalVariable() == localVariable) {
                    // IINC pattern found -> Remove last statement and create a pre-incrementation
                    statements.removeLast();
                    stack.push(expression);
                    return;
                }
            }
        }
        if (!localVariable.isAssigned() && localVariable.getNext() != null && localVariable.getNext().isAssigned()) {
            stack.push(new ClassFileLocalVariableReferenceExpression(lineNumber, offset, localVariable.getNext()));
        } else {
            stack.push(new ClassFileLocalVariableReferenceExpression(lineNumber, offset, localVariable));
        }
    }

    /**
     * The long (float, double) constant which is 'Integer.MAX_VALUE' is written with the int field: the variable it is stored in is a long (float, double), not
     * an int; the expression keeps its int type elsewhere, where 'Long.valueOf(Integer.MAX_VALUE)' is a boxing of an int constant
     */
    private static Type typeStoredBy(int opcode) {
        return switch (opcode) {
            case LSTORE -> TYPE_LONG;
            case FSTORE -> TYPE_FLOAT;
            case DSTORE -> TYPE_DOUBLE;
            default -> TYPE_INT;
        };
    }

    /** The value which the store keeps on the stack (a DUP) is the same expression: it is replaced there too */
    private static Expression widenStoredValue(DefaultStack<Expression> stack, Expression valueRef, Type type) {
        Expression widened = widenIntegerLimit(valueRef, type);

        if (widened != valueRef) {
            stack.replace(valueRef, widened);
        }
        return widened;
    }

    private static Expression widenIntegerLimit(Expression valueRef, Type type) {
        if (type != TYPE_INT && valueRef instanceof FieldReferenceExpression field && TYPE_INT.equals(field.getType())
                && StringConstants.JAVA_LANG_INTEGER.equals(field.getInternalTypeName())) {
            return new FieldReferenceExpression(field.getLineNumber(), type, field.getExpression(), field.getInternalTypeName(), field.getName(), field.getDescriptor());
        }
        return valueRef;
    }

    private void parseSTORE(Statements statements, DefaultStack<Expression> stack, int lineNumber, int offset, AbstractLocalVariable localVariable, Expression valueRef) {
        ClassFileLocalVariableReferenceExpression vre = new ClassFileLocalVariableReferenceExpression(lineNumber, offset, localVariable);

        typeParametersToTypeArgumentsBinder.bindParameterTypesWithArgumentTypes(vre.getType(), valueRef);

        if (valueRef.getLineNumber() == lineNumber && valueRef.isBinaryOperatorExpression() && valueRef.getLeftExpression().isLocalVariableReferenceExpression()) {
            ClassFileLocalVariableReferenceExpression lvr = (ClassFileLocalVariableReferenceExpression) valueRef.getLeftExpression();

            if (lvr.getLocalVariable() == localVariable) {
                BinaryOperatorExpression boe = (BinaryOperatorExpression) valueRef;
                Expression expression;

                switch (boe.getOperator()) {
                    case "*":
                        expression = createAssignment(boe, "*=");
                        break;
                    case "/":
                        expression = createAssignment(boe, "/=");
                        break;
                    case "%":
                        expression = createAssignment(boe, "%=");
                        break;
                    case "<<":
                        expression = createAssignment(boe, "<<=");
                        break;
                    case ">>":
                        expression = createAssignment(boe, ">>=");
                        break;
                    case ">>>":
                        expression = createAssignment(boe, ">>>=");
                        break;
                    case "&":
                        expression = createAssignment(boe, "&=");
                        break;
                    case "^":
                        expression = createAssignment(boe, "^=");
                        break;
                    case "|":
                        expression = createAssignment(boe, "|=");
                        break;
                    case "=":
                        expression = boe;
                        break;
                    case "+":
                        if (isPositiveOne(boe.getRightExpression())) {
                            if (stackContainsLocalVariableReference(stack, localVariable)) {
                                stack.pop();
                                stack.push(valueRef);
                                expression = newPostArithmeticOperatorExpression(boe.getLineNumber(), boe.getLeftExpression(), "++");
                            } else {
                                expression = newPreArithmeticOperatorExpression(boe.getLineNumber(), "++", boe.getLeftExpression());
                            }
                        } else if (isNegativeOne(boe.getRightExpression())) {
                            if (stackContainsLocalVariableReference(stack, localVariable)) {
                                stack.pop();
                                stack.push(valueRef);
                                expression = newPostArithmeticOperatorExpression(boe.getLineNumber(), boe.getLeftExpression(), "--");
                            } else {
                                expression = newPreArithmeticOperatorExpression(boe.getLineNumber(), "--", boe.getLeftExpression());
                            }
                        } else {
                            expression = createAssignment(boe, "+=");
                        }
                        break;
                    case "-":
                        if (isPositiveOne(boe.getRightExpression())) {
                            if (stackContainsLocalVariableReference(stack, localVariable)) {
                                stack.pop();
                                stack.push(valueRef);
                                expression = newPostArithmeticOperatorExpression(boe.getLineNumber(), boe.getLeftExpression(), "--");
                            } else {
                                expression = newPreArithmeticOperatorExpression(boe.getLineNumber(), "--", boe.getLeftExpression());
                            }
                        } else if (isNegativeOne(boe.getRightExpression())) {
                            if (stackContainsLocalVariableReference(stack, localVariable)) {
                                stack.pop();
                                stack.push(valueRef);
                                expression = newPostArithmeticOperatorExpression(boe.getLineNumber(), boe.getLeftExpression(), "++");
                            } else {
                                expression = newPreArithmeticOperatorExpression(boe.getLineNumber(), "++", boe.getLeftExpression());
                            }
                        } else {
                            expression = createAssignment(boe, "-=");
                        }
                        break;
                    default:
                        throw new IllegalStateException("Unexpected value expression");
                }

                if (!stack.isEmpty() && stack.peek() == valueRef) {
                    stack.replace(valueRef, expression);
                } else {
                    statements.add(new ExpressionStatement(expression));
                }
                return;
            }
        }

        createAssignment(statements, stack, lineNumber, vre, valueRef);
    }

    private static boolean stackContainsLocalVariableReference(DefaultStack<Expression> stack, AbstractLocalVariable localVariable) {
        if (!stack.isEmpty()) {
            Expression expression = stack.peek();

            if (expression.isLocalVariableReferenceExpression()) {
                ClassFileLocalVariableReferenceExpression lvr = (ClassFileLocalVariableReferenceExpression) expression;
                return lvr.getLocalVariable() == localVariable;
            }
        }

        return false;
    }

    private void parsePUT(Statements statements, DefaultStack<Expression> stack, int lineNumber, FieldReferenceExpression fr, Expression valueRef) {
        if (valueRef.isNewArray()) {
            Expression oldValueRef = valueRef;
            valueRef = NewArrayMaker.make(statements, valueRef);
            if (oldValueRef != valueRef) {
                stack.replace(oldValueRef, valueRef);
            }
        }

        // javac narrows a boolean compound-assignment's int result with i2b (there is no dedicated
        // boolean narrowing instruction); a (byte) cast has no equivalent in Java source for a boolean.
        // Keep the original (possibly shared, e.g. duplicated on the stack by DUP_X1) cast expression
        // for identity purposes, but suppress printing the illegal cast and look through it below.
        Expression original = valueRef;
        boolean unwrapBooleanCast = TYPE_BOOLEAN.equals(fr.getType()) && valueRef.isCastExpression() && TYPE_BYTE.equals(valueRef.getType());
        if (unwrapBooleanCast) {
            ((CastExpression) valueRef).setExplicit(false);
            valueRef = valueRef.getExpression();
        }

        typeParametersToTypeArgumentsBinder.bindParameterTypesWithArgumentTypes(fr.getType(), valueRef);

        if (valueRef.getLineNumber() == lineNumber
         && valueRef.isBinaryOperatorExpression()
         && valueRef.getLeftExpression().isFieldReferenceExpression()) {
            FieldReferenceExpression boefr = (FieldReferenceExpression)valueRef.getLeftExpression();

            if (boefr.getName().equals(fr.getName())
             && isSameFieldReceiver(boefr.getExpression(), fr.getExpression())) {
                BinaryOperatorExpression boe = (BinaryOperatorExpression)valueRef;
                Expression expression;

                switch (boe.getOperator()) {
                    case "*":
                        expression = createAssignment(boe, "*=");
                        break;
                    case "/":
                        expression = createAssignment(boe, "/=");
                        break;
                    case "%":
                        expression = createAssignment(boe, "%=");
                        break;
                    case "<<":
                        expression = createAssignment(boe, "<<=");
                        break;
                    case ">>":
                        expression = createAssignment(boe, ">>=");
                        break;
                    case ">>>":
                        expression = createAssignment(boe, ">>>=");
                        break;
                    case "&":
                        expression = createAssignment(boe, "&=");
                        break;
                    case "^":
                        expression = createAssignment(boe, "^=");
                        break;
                    case "|":
                        expression = createAssignment(boe, "|=");
                        break;
                    case "=":
                        expression = boe;
                        break;
                    case "+":
                        if (isPositiveOne(boe.getRightExpression())) {
                            if (stackContainsFieldReference(stack, fr)) {
                                stack.pop();
                                stack.push(valueRef);
                                expression = newPostArithmeticOperatorExpression(boe.getLineNumber(), boe.getLeftExpression(), "++");
                            } else {
                                expression = newPreArithmeticOperatorExpression(boe.getLineNumber(), "++", boe.getLeftExpression());
                            }
                        } else if (isNegativeOne(boe.getRightExpression())) {
                            if (stackContainsFieldReference(stack, fr)) {
                                stack.pop();
                                stack.push(valueRef);
                                expression = newPostArithmeticOperatorExpression(boe.getLineNumber(), boe.getLeftExpression(), "--");
                            } else {
                                expression = newPreArithmeticOperatorExpression(boe.getLineNumber(), "--", boe.getLeftExpression());
                            }
                        } else {
                            expression = createAssignment(boe, "+=");
                        }
                        break;
                    case "-":
                        if (isPositiveOne(boe.getRightExpression())) {
                            if (stackContainsFieldReference(stack, fr)) {
                                stack.pop();
                                stack.push(valueRef);
                                expression = newPostArithmeticOperatorExpression(boe.getLineNumber(), boe.getLeftExpression(), "--");
                            } else {
                                expression = newPreArithmeticOperatorExpression(boe.getLineNumber(), "--", boe.getLeftExpression());
                            }
                        } else if (isNegativeOne(boe.getRightExpression())) {
                            if (stackContainsFieldReference(stack, fr)) {
                                stack.pop();
                                stack.push(valueRef);
                                expression = newPostArithmeticOperatorExpression(boe.getLineNumber(), boe.getLeftExpression(), "++");
                            } else {
                                expression = newPreArithmeticOperatorExpression(boe.getLineNumber(), "++", boe.getLeftExpression());
                            }
                        } else {
                            expression = createAssignment(boe, "-=");
                        }
                        break;
                    default:
                        throw new IllegalStateException("Unexpected value expression");
                }

                // 'expression' (the mutated 'boe') is visible through 'original' too, since the cast we
                // suppressed above still wraps the very same 'boe' instance shared with the bytecode stack.
                Expression replacement = unwrapBooleanCast ? original : expression;

                if (!stack.isEmpty() && stack.peek() == original) {
                    stack.replace(original, replacement);
                } else {
                    statements.add(new ExpressionStatement(replacement));
                }
                return;
            }
        }

        createAssignment(statements, stack, lineNumber, fr, valueRef);
    }

    private void parseInvokeDynamic(Statements statements, DefaultStack<Expression> stack, ConstantPool constants, int lineNumber, int invokeOffset, int index) {
        removePreviousGetClass(statements, stack);

        // Create expression
        ConstantCP constantMemberRef = constants.getConstant(index);

        ConstantNameAndType indyCnat = constants.getConstant(constantMemberRef.getNameAndTypeIndex());
        String indyMethodName = constants.getConstantString(indyCnat.getNameIndex(), CONSTANT_Utf8);
        String indyDescriptor = constants.getConstantString(indyCnat.getSignatureIndex(), CONSTANT_Utf8);
        TypeMaker.MethodTypes indyMethodTypes = typeMaker.makeMethodTypes(internalTypeName, indyMethodName, indyDescriptor);

        BaseExpression indyParameters = extractParametersFromStack(statements, stack, indyMethodTypes.getParameterTypes());
        BootstrapMethod bootstrapMethod = attributeBootstrapMethods.getBootstrapMethods()[constantMemberRef.getClassIndex()];
        int[] bootstrapArguments = bootstrapMethod.getBootstrapArguments();

        ClassFileTypeSwitchExpression typeSwitch = typeSwitchParser.parse(constants, attributeBootstrapMethods.getBootstrapMethods(), constantMemberRef.getClassIndex(),
                indyMethodName, indyParameters, lineNumber, invokeOffset);

        if (typeSwitch != null) {
            stack.push(typeSwitch);
        } else if ("makeConcatWithConstants".equals(indyMethodName)) {
            // Create Java 9+ string concatenation
            String recipe = constants.getConstantString(bootstrapArguments[0], CONSTANT_String);
            stack.push(StringConcatenationUtil.create(recipe, indyParameters));
        } else if ("makeConcat".equals(indyMethodName)) {
            // Create Java 9+ string concatenation
            stack.push(StringConcatenationUtil.create(indyParameters));
        } else {
            parseLambdaOrMethodReference(statements, stack, constants, lineNumber, indyMethodTypes, indyParameters, bootstrapArguments);
        }
    }

    /** @return true if the receiver of the call is on the top of the stack too: the 'dup; invokevirtual getClass; pop' of a null check */
    private static boolean isDuplicatedReceiver(Expression call, DefaultStack<Expression> stack) {
        return !stack.isEmpty() && stack.peek() == call.getExpression();
    }

    private void removePreviousGetClass(Statements statements, DefaultStack<Expression> stack) {
        if (statements.isEmpty()) {
            return;
        }
        // Remove the previous 'getClass()' which checks a receiver of the instruction: the one of the source checks another value
        Expression expression = statements.getLast().getExpression();

        if (!isDuplicatedReceiver(expression, stack)) {
            return;
        }
        if (expression instanceof MethodInvocationExpression mie
         && "getClass".equals(mie.getName()) && "()Ljava/lang/Class;".equals(mie.getDescriptor()) && StringConstants.JAVA_LANG_OBJECT.equals(mie.getInternalTypeName())) {
            statements.removeLast();
        }
    }

    /** @return the third bootstrap argument of a lambda metafactory, the method type which the call site instantiates; null when there is none */
    private static String instantiatedDescriptor(ConstantPool constants, int[] bootstrapArguments) {
        if (bootstrapArguments.length < 3 || !(constants.getConstant(bootstrapArguments[2]) instanceof ConstantMethodType instantiated)) {
            return null;
        }
        return constants.getConstantString(instantiated.getDescriptorIndex(), CONSTANT_Utf8);
    }

    private void parseLambdaOrMethodReference(Statements statements, DefaultStack<Expression> stack, ConstantPool constants, int lineNumber,
            TypeMaker.MethodTypes indyMethodTypes, BaseExpression indyParameters, int[] bootstrapArguments) {
        ConstantMethodType cmt0 = constants.getConstant(bootstrapArguments[0]);
        String descriptor0 = constants.getConstantString(cmt0.getDescriptorIndex(), CONSTANT_Utf8);
        TypeMaker.MethodTypes methodTypes0 = typeMaker.makeMethodTypes(internalTypeName, null, descriptor0);
        int parameterCount = methodTypes0.getParameterTypes() == null ? 0 : methodTypes0.getParameterTypes().size();
        ConstantMethodHandle constantMethodHandle1 = constants.getConstant(bootstrapArguments[1]);
        ConstantCP cmr1 = constants.getConstant(constantMethodHandle1.getReferenceIndex());
        String typeName = constants.getConstantString(cmr1.getClassIndex(), CONSTANT_Class);
        ConstantNameAndType cnat1 = constants.getConstant(cmr1.getNameAndTypeIndex());
        String name1 = constants.getConstantString(cnat1.getNameIndex(), CONSTANT_Utf8);
        String descriptor1 = constants.getConstantString(cnat1.getSignatureIndex(), CONSTANT_Utf8);

        if (typeName.equals(internalTypeName)) {
            ClassFileMethodDeclaration cfmd = findLambdaMethod(name1, descriptor1);

            if (cfmd != null) {
                stack.push(createLambda(statements, cfmd, lineNumber, indyMethodTypes, indyParameters, descriptor1, parameterCount));
                return;
            }
        }

        if (indyParameters == null) {
            // Create static method reference
            ObjectType ot = typeMaker.makeFromInternalTypeName(typeName);

            if (StringConstants.INSTANCE_CONSTRUCTOR.equals(name1)) {
                stack.push(new ClassFileConstructorReferenceExpression(lineNumber, indyMethodTypes.getReturnedType(), ot, descriptor1, instantiatedDescriptor(constants, bootstrapArguments)));
            } else {
                stack.push(new ClassFileMethodReferenceExpression(lineNumber, indyMethodTypes.getReturnedType(), new ObjectTypeReferenceExpression(lineNumber, ot), typeName, name1,
                        descriptor1, instantiatedDescriptor(constants, bootstrapArguments)));
            }
            return;
        }

        // Create method reference
        String instantiatedDescriptor = instantiatedDescriptor(constants, bootstrapArguments);

        // The receiver of a bound method reference ('toMap(map)::get') is not consumed by a call or an assignment: bind the type variables of its own call here
        if (indyParameters instanceof Expression e && e.isMethodInvocationExpression()) {
            typeParametersToTypeArgumentsBinder.bindParameterTypesWithArgumentTypes(TYPE_OBJECT, e);
        }
        if (indyParameters instanceof Expression e) {
            stack.push(new ClassFileMethodReferenceExpression(lineNumber, indyMethodTypes.getReturnedType(), e, typeName, name1, descriptor1, instantiatedDescriptor));
        }
        if (indyParameters instanceof Expressions e) {
            stack.push(new ClassFileMethodReferenceExpression(lineNumber, indyMethodTypes.getReturnedType(), e.getFirst(), typeName, name1, descriptor1, instantiatedDescriptor));
        }
    }

    /**
     * 'put(requireNonNull(key))' with a 'K extends Enum&lt;K&gt; key': the erased call returns an Object which the compiler casts to the erasure of K.
     * The source has no cast: a K is an Enum already.
     */
    private boolean isImplementationCastOfTypeVariable(Expression expression, Type castType) {
        if (!(expression instanceof ClassFileMethodInvocationExpression call) || !(call.getType() instanceof GenericType returned) || returned.getDimension() != 0
                || !(castType instanceof ObjectType objectType) || objectType.getDimension() != 0) {
            return false;
        }
        // The variable which the call returns is one of the called method or of its class: it is not the one of the same name here
        if (!Java5TypeParametersToTypeArgumentsBinder.declares(call.getTypeParameters(), returned.getName())) {
            return false;
        }
        return typeOfTheArgumentsOf(call, returned) instanceof GenericType genericType && genericType.getDimension() == 0
                && typeBounds.get(genericType.getName()) instanceof ObjectType bound
                && bound.getInternalName().equals(objectType.getInternalName());
    }

    /**
     * @return the type of all the arguments which give its value to the type variable of the call; null if there is none, if they differ, if one is not a
     * variable (the type of 'supplier.get()' is still the unbound one of 'get'), or if another parameter could constrain the variable ('Supplier&lt;T&gt;',
     * 'T[]', 'S extends T')
     */
    private static Type typeOfTheArgumentsOf(ClassFileMethodInvocationExpression call, GenericType typeVariable) {
        BaseType parameterTypes = call.getParameterTypes();

        if (parameterTypes == null) {
            return null;
        }
        Iterator<Expression> arguments = call.getParameters().iterator();
        Type type = null;

        for (Type parameterType : parameterTypes) {
            Expression argument = arguments.next();

            if (typeVariable.equals(parameterType)) {
                // Only the declared type of a variable is known here: those of the other expressions are not bound yet
                if (!(argument instanceof ClassFileLocalVariableReferenceExpression) || type != null && !type.equals(argument.getType())) {
                    return null;
                }
                type = argument.getType();
            } else if (!parameterType.isPrimitiveType() && ((parameterType.getClass() != ObjectType.class) || (((ObjectType) parameterType).getTypeArguments() != null))) {
                return null;
            }
        }
        return type;
    }

    private ClassFileMethodDeclaration findLambdaMethod(String name, String descriptor) {
        for (ClassFileConstructorOrMethodDeclaration methodDeclaration : bodyDeclaration.getMethodDeclarations()) {
            if ((methodDeclaration.getFlags() & (ACC_SYNTHETIC|ACC_PRIVATE)) == (ACC_SYNTHETIC|ACC_PRIVATE) && methodDeclaration.getMethod().getName().equals(name) && methodDeclaration.getMethod().getSignature().equals(descriptor)) {
                return (ClassFileMethodDeclaration)methodDeclaration;
            }
        }
        return null;
    }

    private Expression createLambda(Statements statements, ClassFileMethodDeclaration cfmd, int lineNumber, TypeMaker.MethodTypes indyMethodTypes, BaseExpression indyParameters,
            String descriptor, int parameterCount) {
        if (cfmd.getStatements() == null) {
            cfmd.setCapturedParameterTypes(capturedParameterTypes(indyParameters, (cfmd.getFlags() & ACC_STATIC) == 0));
            cfmd.inheritTypeBounds(typeBounds);
            CreateInstructionsVisitor createInstructionsVisitor = new CreateInstructionsVisitor(typeMaker);
            createInstructionsVisitor.createParametersVariablesAndStatements(cfmd, false);
        }
        // Only a lambda which is known to be restored to a method reference may keep the receiver evaluated by the call site in its body (it is evaluated once there)
        boolean methodReferenceWithReceiver = capturesReceiverOfMethodReference(cfmd) && isReceiverNullChecked(statements, indyParameters);
        if (methodReferenceWithReceiver) {
            indyParameters = unwrapReceiverTemporary(statements, indyParameters);
        }
        MethodReferenceExpression arrayConstructorReference = tryMakeArrayConstructorReference(cfmd, lineNumber, indyMethodTypes, indyParameters, descriptor);
        if (arrayConstructorReference != null) {
            return arrayConstructorReference;
        }
        List<String> lambdaParameterNames = prepareLambdaParameterNames(cfmd.getFormalParameters(), parameterCount);
        // The captured variables and the parameters are renamed at once: the name which a variable takes can be the one which another leaves
        Map<String, String> lambdaVariableMapping = new HashMap<>();
        BaseStatement lambdaStatements = prepareLambdaStatements(cfmd, indyParameters, parameterCount, methodReferenceWithReceiver, lambdaVariableMapping);
        lambdaVariableMapping.putAll(prepareUniqueLambdaParameterNames(lambdaParameterNames));
        if (!lambdaVariableMapping.isEmpty() && lambdaStatements != null) {
            renameLocalVariablesVisitor.init(lambdaVariableMapping, true);
            lambdaStatements.accept(renameLocalVariablesVisitor);
        }
        // The invokedynamic call site's own "returned type" is the functional interface itself
        // (e.g. Supplier), not the SAM method's return type, so it is never a usable stand-in for
        // the lambda body's return type. The synthetic method's own declared return type is
        // sometimes narrower than Object (e.g. a stream .map(...) lambda whose synthetic method
        // javac compiled with the stream's actual inferred element type) and, when it is, is a
        // more precise cast-insertion target for the lambda body's return statements; otherwise
        // fall back to plain Object, matching this expression's pre-existing behavior.
        Type cfmdReturnedType = cfmd.getReturnedType();
        Type lambdaReturnedType = cfmdReturnedType != null && !ObjectType.TYPE_OBJECT.equals(cfmdReturnedType)
                ? cfmdReturnedType : ObjectType.TYPE_OBJECT;
        LambdaIdentifiersExpression lambda = methodReferenceWithReceiver
                ? new ClassFileMethodReferenceLambdaExpression(lineNumber, indyMethodTypes.getReturnedType(), lambdaReturnedType, lambdaParameterNames, lambdaStatements)
                : new LambdaIdentifiersExpression(lineNumber, indyMethodTypes.getReturnedType(), lambdaReturnedType, lambdaParameterNames, lambdaStatements);
        lambda.setParameterTypes(prepareLambdaParameterTypes(cfmd.getFormalParameters(), parameterCount));
        return lambda;
    }

    private static boolean isSyntheticMethodReferenceNullCheck(Expression expression, DefaultStack<Expression> stack) {
        if (!(expression instanceof MethodInvocationExpression methodInvocationExpression) || stack.isEmpty()) {
            return false;
        }
        if (!"java/util/Objects".equals(methodInvocationExpression.getInternalTypeName())
                || !"requireNonNull".equals(methodInvocationExpression.getName())
                || !"(Ljava/lang/Object;)Ljava/lang/Object;".equals(methodInvocationExpression.getDescriptor())) {
            return false;
        }
        BaseExpression parameters = methodInvocationExpression.getParameters();
        if (parameters == null || parameters.isList()) {
            return false;
        }
        return parameters.getFirst() == stack.peek();
    }

    /**
     * For 'outer.new Inner(...)', javac emits 'NEW Inner; DUP; ...; ALOAD outer; DUP;
     * INVOKESTATIC Objects.requireNonNull; POP; ...; INVOKESPECIAL Inner.&lt;init&gt;', so a pending,
     * not-yet-initialized inner-class NewExpression sits immediately below the outer-instance
     * candidate on the stack. A bound method reference receiver ('outer::method') uses the same
     * null-check idiom but has no such pending construction beneath it.
     */
    private static boolean isPolymorphicSignature(TypeMaker.MethodTypes methodTypes) {
        return methodTypes.getReturnedType() instanceof GenericType returned && "XXX".equals(returned.getName());
    }

    /** 'handle.invokeExact(...)' has the type of the call site: the source casts the result to it, the descriptor tells which */
    private Expression castToDescriptorReturnType(int lineNumber, Expression call, String descriptor) {
        Type returned = typeMaker.makeFromDescriptor(descriptor.substring(descriptor.indexOf(')') + 1));

        return TYPE_OBJECT.equals(returned) ? call : new CastExpression(lineNumber, returned, call);
    }

    /** The first parameter of the constructor of a (non static) inner class is the outer instance: a static nested class has none */
    private boolean isPassedAsOuterInstance(String constructorDescriptor, Expression outerCandidate) {
        if (!constructorDescriptor.startsWith("(L") || !(outerCandidate.getType() instanceof ObjectType candidateType)) {
            return true;
        }
        ObjectType firstParameterType = typeMaker.makeFromInternalTypeName(constructorDescriptor.substring(2, constructorDescriptor.indexOf(';')));

        return typeMaker.isRawTypeAssignable(firstParameterType, candidateType);
    }

    /** @return true if the instance which was checked stays on the stack, above the creation of an inner class which it qualifies */
    private static boolean isEnclosingInstanceNullCheck(Expression call, DefaultStack<Expression> stack) {
        return isDuplicatedReceiver(call, stack) && isPendingInnerClassConstruction(stack);
    }

    private static boolean isPendingInnerClassConstruction(DefaultStack<Expression> stack) {
        Expression outerCandidate = stack.pop();
        boolean pending = !stack.isEmpty() && stack.peek().isNewExpression() && stack.peek().getType().isInnerObjectType();
        stack.push(outerCandidate);
        return pending;
    }

    private List<String> prepareLambdaParameterNames(BaseFormalParameter formalParameters, int parameterCount) {
        if (formalParameters == null || parameterCount == 0) {
            return Collections.emptyList();
        }
        lambdaParameterNamesVisitor.init();
        formalParameters.accept(lambdaParameterNamesVisitor);
        List<String> names = lambdaParameterNamesVisitor.getNames();
        assert names.size() >= parameterCount;
        if (names.size() == parameterCount) {
            return names;
        }
        return names.subList(names.size() - parameterCount, names.size());
    }

    private List<Type> prepareLambdaParameterTypes(BaseFormalParameter formalParameters, int parameterCount) {
        if (formalParameters == null || parameterCount == 0) {
            return null;
        }
        lambdaParameterNamesVisitor.init();
        formalParameters.accept(lambdaParameterNamesVisitor);
        List<Type> types = lambdaParameterNamesVisitor.getTypes();

        return types.size() == parameterCount ? types : types.subList(types.size() - parameterCount, types.size());
    }

    private Map<String, String> prepareUniqueLambdaParameterNames(List<String> lambdaParameterNames) {
        if (Utils.isEmptyCollection(lambdaParameterNames)) {
            return Collections.emptyMap();
        }
        Map<String, String> mapping = new HashMap<>();
        Set<String> usedNames = new HashSet<>();

        for (int i = 0; i < lambdaParameterNames.size(); i++) {
            String oldName = lambdaParameterNames.get(i);

            if (oldName == null) {
                continue;
            }

            String newName = oldName;
            int counter = 1;

            while (localVariableMaker.containsName(newName) || usedNames.contains(newName)) {
                newName = oldName + counter++;
            }

            if (!oldName.equals(newName)) {
                mapping.put(oldName, newName);
                lambdaParameterNames.set(i, newName);
            }

            usedNames.add(newName);
        }

        return mapping;
    }

    private MethodReferenceExpression tryMakeArrayConstructorReference(
            ClassFileMethodDeclaration cfmd,
            int lineNumber,
            TypeMaker.MethodTypes indyMethodTypes,
            BaseExpression indyParameters,
            String methodDescriptor) {
        if (!Utils.isEmpty(indyParameters)) {
            return null;
        }
        BaseFormalParameter formalParameters = cfmd.getFormalParameters();
        if (formalParameters == null || formalParameters.size() != 1) {
            return null;
        }
        FormalParameter formalParameter = formalParameters.getFirst();
        String parameterName = formalParameter == null ? null : formalParameter.getName();
        if (parameterName == null) {
            return null;
        }
        ReturnExpressionStatement returnStatement = extractSingleReturnExpressionStatement(cfmd.getStatements());
        if (returnStatement == null) {
            return null;
        }
        Expression returnedExpression = returnStatement.getExpression();
        if (returnedExpression == null) {
            return null;
        }
        if (returnedExpression.isCastExpression()) {
            returnedExpression = returnedExpression.getExpression();
        }
        if (!returnedExpression.isNewArray()) {
            return null;
        }
        NewArray newArray = (NewArray)returnedExpression;
        BaseExpression dimensions = newArray.getDimensionExpressionList();
        if (dimensions == null) {
            return null;
        }
        Expression dimensionExpression;
        if (dimensions.isList()) {
            if (dimensions.size() != 1) {
                return null;
            }
            dimensionExpression = dimensions.getFirst();
        } else if (dimensions instanceof Expression e) {
            dimensionExpression = e;
        } else {
            return null;
        }
        if (dimensionExpression == null || !dimensionExpression.isLocalVariableReferenceExpression() || !parameterName.equals(dimensionExpression.getName())) {
            return null;
        }
        Type arrayType = newArray.getType();
        if (!arrayType.isObjectType()) {
            return null;
        }
        ObjectType arrayObjectType = (ObjectType)arrayType;
        if (arrayObjectType.getDimension() <= 0) {
            return null;
        }
        Type returnedType = cfmd.getReturnedType();
        if (returnedType == null || !arrayType.getDescriptor().equals(returnedType.getDescriptor())) {
            return null;
        }
        Type methodReferenceType = indyMethodTypes.getReturnedType();
        if (methodReferenceType instanceof ObjectType methodObjectType && methodObjectType.getTypeArguments() == null) {
            methodReferenceType = methodObjectType.createType(arrayType);
        }
        Expression typeReference = new ObjectTypeReferenceExpression(lineNumber, arrayObjectType);
        String internalTypeName = arrayType.getDescriptor();
        return new MethodReferenceExpression(
                lineNumber,
                methodReferenceType,
                typeReference,
                internalTypeName,
                "new",
                methodDescriptor);
    }

    private static ReturnExpressionStatement extractSingleReturnExpressionStatement(BaseStatement statements) {
        if (statements != null) {
            if (statements.isReturnExpressionStatement()) {
                return (ReturnExpressionStatement)statements;
            }
            if (statements.isStatements()) {
                Statements list = (Statements)statements;
                if (list.size() != 1) {
                    return null;
                }
                Statement statement = list.get(0);
                if (statement instanceof ReturnExpressionStatement ret) {
                    return ret;
                }
            }
        }
        return null;
    }

    /**
     * The synthetic lambda of 'bag::add' is 'lambda$m$0(Bag rec$, Object x$0) { Bag.access$000(rec$, x$0); }' (or 'rec$.add(x$0)' when the member can be called): it
     * captures the receiver in the parameter 'rec$', and its body calls with the parameters of the lambda, and only them, in the same order.
     */
    private static boolean capturesReceiverOfMethodReference(ClassFileMethodDeclaration cfmd) {
        BaseFormalParameter formalParameters = cfmd.getFormalParameters();
        Statement statement = RestoreMethodReferenceVisitor.singleStatement(cfmd.getStatements());

        if (formalParameters == null || !isReceiverOfSyntheticLambda(formalParameters.getFirst())
                || statement == null || !(statement.getExpression() instanceof ClassFileMethodInvocationExpression call)) {
            return false;
        }
        List<Expression> operands = new ArrayList<>();

        if (call.getExpression() instanceof ClassFileLocalVariableReferenceExpression) {
            operands.add(call.getExpression());
        }
        if (call.getParameters() != null) {
            call.getParameters().forEach(operands::add);
        }
        DefaultList<FormalParameter> parameters = formalParameters.getList();

        return operands.size() == parameters.size()
                && IntStream.range(0, operands.size()).allMatch(i -> operands.get(i) instanceof ClassFileLocalVariableReferenceExpression reference
                        && parameters.get(i) instanceof ClassFileFormalParameter parameter && reference.getLocalVariable() == parameter.getLocalVariable());
    }

    private static boolean isReceiverOfSyntheticLambda(FormalParameter formalParameter) {
        return "rec$".equals(formalParameter.getName());
    }

    /**
     * A variable of the source named 'rec$' is no evidence: only a method reference makes javac null-check its receiver before it captures it. The receiver is
     * either captured as it is, or stored first in a variable of javac ('TinyBag tinyBag1 = bag;') which is the one captured.
     */
    private boolean isReceiverNullChecked(Statements statements, BaseExpression indyParameters) {
        return indyParameters instanceof Expression receiver
                && (nullCheckedReceivers.contains(receiver) || nullCheckedReceivers.contains(receiverStoredInTemporary(statements, receiver)));
    }

    /** @return the value of 'tinyBag1 = bag;', the last statement, when 'tinyBag1' is the unnamed variable which the lambda captures; null otherwise */
    private static Expression receiverStoredInTemporary(Statements statements, Expression captured) {
        Expression last = statements.isEmpty() ? null : statements.getLast().getExpression();

        if (captured instanceof ClassFileLocalVariableReferenceExpression temporary && temporary.getName() == null
                && last instanceof BinaryOperatorExpression assignment && assignment.getLeftExpression() instanceof ClassFileLocalVariableReferenceExpression assigned
                && assigned.getLocalVariable() == temporary.getLocalVariable()) {
            return assignment.getRightExpression();
        }
        return null;
    }

    /**
     * javac stores the receiver of 'bag::add' in a variable it alone knows ('TinyBag tinyBag1 = bag;') before it captures it: it has no name yet, and it is
     * only used by the lambda, so the lambda captures the receiver itself, which is evaluated once whatever its form (the method reference is restored from the lambda).
     */
    private BaseExpression unwrapReceiverTemporary(Statements statements, BaseExpression indyParameters) {
        Expression stored = indyParameters instanceof Expression captured ? receiverStoredInTemporary(statements, captured) : null;

        if (!nullCheckedReceivers.contains(stored)) {
            return indyParameters;
        }
        statements.removeLast();
        return stored;
    }

    private BaseStatement prepareLambdaStatements(ClassFileMethodDeclaration cfmd, BaseExpression indyParameters, int lambdaParameterCount,
            boolean methodReferenceWithReceiver, Map<String, String> mapping) {
        BaseFormalParameter formalParameters = cfmd.getFormalParameters();
        BaseStatement baseStatement = cfmd.getStatements();
        // (the first value which the call site passes to the method of a lambda which uses 'this' is this: the method has no parameter for it)
        int thisCount = (cfmd.getFlags() & ACC_STATIC) == 0 ? 1 : 0;
        if (baseStatement != null && formalParameters != null && !Utils.isEmpty(indyParameters)
                && indyParameters.size() - thisCount <= formalParameters.size()) {
            Map<AbstractLocalVariable, Expression> unnamedCaptures = new HashMap<>();
            int capturedParameterCount = Math.max(0, formalParameters.size() - lambdaParameterCount);
            int mappingCount = Math.min(capturedParameterCount, indyParameters.size() - thisCount);
            DefaultList<FormalParameter> formalParameterList = formalParameters.getList();

            for (int i = 0; i < mappingCount; i++) {
                Expression expression = indyParameters.isList() ? indyParameters.getList().get(i + thisCount) : indyParameters.getFirst();
                ClassFileFormalParameter formalParameter = (ClassFileFormalParameter) formalParameterList.get(i);
                if (expression.isLocalVariableReferenceExpression()) {
                    mapCapturedVariable(formalParameter, expression, mapping, unnamedCaptures);
                } else if (methodReferenceWithReceiver) {
                    // 'Bag.make()::add': the receiver, which is evaluated once, is only known to the lambda as 'rec$'
                    unnamedCaptures.put(formalParameter.getLocalVariable(), expression);
                }
            }

            if (!unnamedCaptures.isEmpty()) {
                baseStatement.accept(new ReplaceLocalVariableVisitor(unnamedCaptures));
            }
        }

        return baseStatement;
    }

    /** The parameter of the method of the lambda which holds a captured variable takes the name of this variable */
    private void mapCapturedVariable(ClassFileFormalParameter formalParameter, Expression captured, Map<String, String> mapping,
            Map<AbstractLocalVariable, Expression> unnamedCaptures) {
        AbstractLocalVariable localVariable = formalParameter.getLocalVariable();
        if (!localVariable.isAssignableFrom(typeBounds, captured.getType())) {
            return;
        }
        String newName = captured.getName();
        if (newName == null) {
            // The captured variable is not named yet (a synthetic temporary of javac, as 'rec$' of 'bag::add'): refer to it by the variable
            unnamedCaptures.put(localVariable, captured);
        } else if (formalParameter.getName() != null && !newName.equals(formalParameter.getName())) {
            mapping.put(formalParameter.getName(), newName);
        }
    }

    private static boolean stackContainsFieldReference(DefaultStack<Expression> stack, FieldReferenceExpression fr) {
        if (!stack.isEmpty()) {
            Expression expression = stack.peek();

            if (expression.isFieldReferenceExpression()) {
                return expression.getName().equals(fr.getName()) && isSameFieldReceiver(expression.getExpression(), fr.getExpression());
            }
        }

        return false;
    }

    /**
     * Whether two field-access receivers are provably the same reference, so that a load/store pair on the
     * same field name really targets one location and may be folded into '++', '--' or a compound assignment.
     * Comparing receiver types is not enough: 'this.count = other.count + 1' has equal receiver types but
     * must not become 'other.count++', which increments the wrong object (and e.g. turns a redirect counter
     * into an infinite loop).
     */
    private static boolean isSameFieldReceiver(Expression e1, Expression e2) {
        if (e1 == null || e2 == null) {
            return e1 == e2;
        }
        if (e1.isThisExpression() && e2.isThisExpression()) {
            return true;
        }
        if (e1 instanceof ClassFileLocalVariableReferenceExpression lv1 && e2 instanceof ClassFileLocalVariableReferenceExpression lv2) {
            return lv1.getLocalVariable() == lv2.getLocalVariable();
        }
        if (e1.isObjectTypeReferenceExpression() && e2.isObjectTypeReferenceExpression()) {
            // Static field access: the receiver is the class itself
            return e1.getType().equals(e2.getType());
        }
        if (e1.isArrayExpression() && e2.isArrayExpression()) {
            return isSameFieldReceiver(e1.getExpression(), e2.getExpression())
                && e1.getIndex().isIntegerConstantExpression() && e2.getIndex().isIntegerConstantExpression()
                && e1.getIndex().getIntegerValue() == e2.getIndex().getIntegerValue();
        }
        if (e1.isFieldReferenceExpression() && e2.isFieldReferenceExpression()) {
            return e1.getName().equals(e2.getName()) && isSameFieldReceiver(e1.getExpression(), e2.getExpression());
        }
        return false;
    }

    private static Expression createAssignment(BinaryOperatorExpression boe, String operator) {
        boe.setOperator(operator);
        boe.setPriority(16);
        return boe;
    }

    private static boolean isPositiveOne(Expression expression) {
        return expression.isIntegerConstantExpression() && expression.getIntegerValue() == 1 || expression.isLongConstantExpression() && expression.getLongValue() == 1L || expression.isFloatConstantExpression() && Float.compare(expression.getFloatValue(), 1.0F) == 0 || expression.isDoubleConstantExpression() && Double.compare(expression.getDoubleValue(), 1.0D) == 0;
    }

    private static boolean isNegativeOne(Expression expression) {
        return expression.isIntegerConstantExpression() && expression.getIntegerValue() == -1 || expression.isLongConstantExpression() && expression.getLongValue() == -1L || expression.isFloatConstantExpression() && Float.compare(expression.getFloatValue(), -1.0F) == 0 || expression.isDoubleConstantExpression() && Double.compare(expression.getDoubleValue(), -1.0D) == 0;
    }

    private void parseASTORE(Statements statements, DefaultStack<Expression> stack, int lineNumber, int offset, AbstractLocalVariable localVariable, Expression valueRef) {
        typeParametersToTypeArgumentsBinder.bindParameterTypesWithArgumentTypes(localVariable.getType(), valueRef);
        if (!ObjectType.TYPE_OBJECT.equals(localVariable.getType())) {
            localVariable.typeOnRight(typeBounds, valueRef.getType());
        }
        ClassFileLocalVariableReferenceExpression vre = new ClassFileLocalVariableReferenceExpression(lineNumber, offset, localVariable);
        Expression oldValueRef = valueRef;

        if (valueRef.isNewArray()) {
            valueRef = NewArrayMaker.make(statements, valueRef);
        }

        if (oldValueRef != valueRef) {
            stack.replace(oldValueRef, valueRef);
        }

        createAssignment(statements, stack, lineNumber, vre, valueRef);
    }

    private void parseAASTORE(Statements statements, DefaultStack<Expression> stack, int lineNumber, Expression leftExpression, Expression valueRef) {
        Expression oldValueRef = valueRef;

        if (valueRef.isNewArray()) {
            valueRef = NewArrayMaker.make(statements, valueRef);
        }

        if (oldValueRef != valueRef) {
            stack.replace(oldValueRef, valueRef);
        }

        createAssignment(statements, stack, lineNumber, leftExpression, valueRef);
    }

    private void createAssignment(Statements statements, DefaultStack<Expression> stack, int lineNumber, Expression leftExpression, Expression rightExpression) {
        createAssignment(statements, stack, lineNumber, leftExpression, rightExpression, false);
    }

    /** The value which an array store leaves on the stack is duplicated again ('array[i++] |= x' goes on with a DUP2 for the element): it is not a value of the store */
    private static final Set<Integer> DUPLICATING_OPCODES = Set.of((int) DUP, (int) DUP_X1, (int) DUP_X2, (int) DUP2, (int) DUP2_X1, (int) DUP2_X2);

    private static boolean isDuplicate(byte[] code, int offset) {
        // (an array store is never the last instruction of a method)
        return DUPLICATING_OPCODES.contains(code[offset] & 255);
    }

    private void createAssignment(Statements statements, DefaultStack<Expression> stack, int lineNumber, Expression leftExpression, Expression rightExpression, boolean valueOfStoreIsUsedOnce) {
        leftExpression = rewriteArrayIndexPostOperator(statements, leftExpression);
        String assignmentOperator = "=";

        if (rightExpression.isBinaryOperatorExpression()) {
            BinaryOperatorExpression boe = (BinaryOperatorExpression) rightExpression;
            String compoundOperator = toCompoundAssignmentOperator(boe.getOperator());
            if (compoundOperator != null && sameExpression(stripArrayIndexPostOperator(leftExpression), boe.getLeftExpression())) {
                if (valueOfStoreIsUsedOnce && leftExpression instanceof ArrayExpression && pushValueOfCompoundAssignmentOfArrayElement(stack, lineNumber, leftExpression, boe, compoundOperator)) {
                    return;
                }
                assignmentOperator = compoundOperator;
                rightExpression = boe.getRightExpression();
            }
        }

        if ("=".equals(assignmentOperator) && !stack.isEmpty() && stack.peek() == rightExpression) {
            stack.push(new BinaryOperatorExpression(lineNumber, leftExpression.getType(), leftExpression, assignmentOperator, stack.pop(), 16));
            return;
        }

        if ("=".equals(assignmentOperator) && !statements.isEmpty()) {
            Statement lastStatement = statements.getLast();

            if (lastStatement.isExpressionStatement()) {
                ExpressionStatement lastES = (ExpressionStatement)lastStatement;
                Expression lastExpression = lastStatement.getExpression();

                if (lastExpression.isBinaryOperatorExpression()) {
                    if (getLastRightExpression(lastExpression) == rightExpression) {
                        // Multi assignment
                        lastES.setExpression(new BinaryOperatorExpression(lineNumber, leftExpression.getType(), leftExpression, "=", lastExpression, 16));
                        return;
                    }

                    if (lineNumber > 0 && lastExpression.getLineNumber() == lineNumber && lastExpression.getLeftExpression().getClass() == rightExpression.getClass()) {
                        if (rightExpression.isLocalVariableReferenceExpression()) {
                            ClassFileLocalVariableReferenceExpression lvr1 = (ClassFileLocalVariableReferenceExpression) lastExpression.getLeftExpression();
                            ClassFileLocalVariableReferenceExpression lvr2 = (ClassFileLocalVariableReferenceExpression) rightExpression;

                            if (lvr1.getLocalVariable() == lvr2.getLocalVariable()) {
                                // Multi assignment
                                lastES.setExpression(new BinaryOperatorExpression(lineNumber, leftExpression.getType(), leftExpression, "=", lastExpression, 16));
                                return;
                            }
                        } else if (rightExpression.isFieldReferenceExpression()) {
                            FieldReferenceExpression fr1 = (FieldReferenceExpression) lastExpression.getLeftExpression();
                            FieldReferenceExpression fr2 = (FieldReferenceExpression) rightExpression;

                            if (fr1.getName().equals(fr2.getName()) && fr1.getExpression().getType().equals(fr2.getExpression().getType())) {
                                // Multi assignment
                                lastES.setExpression(new BinaryOperatorExpression(lineNumber, leftExpression.getType(), leftExpression, "=", lastExpression, 16));
                                return;
                            }
                        }
                    }
                } else if (lastExpression.isPreOperatorExpression()) {
                    if (lastExpression.getExpression().getClass() == rightExpression.getClass()) {
                        if (rightExpression.isLocalVariableReferenceExpression()) {
                            ClassFileLocalVariableReferenceExpression lvr1 = (ClassFileLocalVariableReferenceExpression)lastExpression.getExpression();
                            ClassFileLocalVariableReferenceExpression lvr2 = (ClassFileLocalVariableReferenceExpression)rightExpression;

                            if (lvr1.getLocalVariable() == lvr2.getLocalVariable()) {
                                rightExpression = newPreArithmeticOperatorExpression(lastExpression.getLineNumber(), lastExpression.getOperator(), lastExpression.getExpression());
                                statements.removeLast();
                            }
                        } else if (rightExpression.isFieldReferenceExpression()) {
                            FieldReferenceExpression fr1 = (FieldReferenceExpression)lastExpression.getExpression();
                            FieldReferenceExpression fr2 = (FieldReferenceExpression)rightExpression;

                            if (fr1.getName().equals(fr2.getName()) && fr1.getExpression().getType().equals(fr2.getExpression().getType())) {
                                rightExpression = newPreArithmeticOperatorExpression(lastExpression.getLineNumber(), lastExpression.getOperator(), lastExpression.getExpression());
                                statements.removeLast();
                            }
                        }
                    }
                } else if (lastExpression.isPostOperatorExpression()) {
                    PostOperatorExpression poe = (PostOperatorExpression)lastExpression;

                    if (poe.getExpression() == rightExpression) {
                        rightExpression = poe;
                        statements.removeLast();
                    }
                }
            }
        }

        statements.add(new ExpressionStatement(new BinaryOperatorExpression(lineNumber, leftExpression.getType(), leftExpression, assignmentOperator, rightExpression, 16)));
    }

    private static String unaryOperatorOf(String compoundOperator) {
        if ("+=".equals(compoundOperator)) {
            return "++";
        }
        return "-=".equals(compoundOperator) ? "--" : null;
    }

    private boolean pushValueOfCompoundAssignmentOfArrayElement(DefaultStack<Expression> stack, int lineNumber, Expression arrayElement, BinaryOperatorExpression operation, String compoundOperator) {
        if (stack.isEmpty()) {
            return false;
        }
        Expression kept = stack.peek();
        String unaryOperator = null;

        if (isPositiveOne(operation.getRightExpression())) {
            unaryOperator = unaryOperatorOf(compoundOperator);
        }
        if (kept == operation.getLeftExpression() && unaryOperator != null) {
            stack.pop();
            stack.push(new PostOperatorExpression(lineNumber, arrayElement, unaryOperator));
            return true;
        }
        if (kept == operation) {
            stack.pop();
            stack.push(unaryOperator != null
                    ? new PreOperatorExpression(lineNumber, unaryOperator, arrayElement)
                    : new BinaryOperatorExpression(lineNumber, arrayElement.getType(), arrayElement, compoundOperator, operation.getRightExpression(), 16));
            return true;
        }
        return false;
    }

    private Expression rewriteArrayIndexPostOperator(Statements statements, Expression leftExpression) {
        if (!(leftExpression instanceof ArrayExpression leftArrayExpression) || statements.isEmpty()) {
            return leftExpression;
        }
        Statement lastStatement = statements.getLast();
        if (!lastStatement.isExpressionStatement()) {
            return leftExpression;
        }
        String postOperator = extractArrayIndexPostOperator(lastStatement.getExpression(), leftArrayExpression.getIndex());
        if (postOperator == null) {
            return leftExpression;
        }
        statements.removeLast();
        return new ArrayExpression(
                leftArrayExpression.getLineNumber(),
                leftArrayExpression.getExpression(),
                new PostOperatorExpression(leftArrayExpression.getIndex().getLineNumber(), leftArrayExpression.getIndex(), postOperator));
    }

    private static String extractArrayIndexPostOperator(Expression previousExpression, Expression indexExpression) {
        if (!previousExpression.isBinaryOperatorExpression()) {
            return null;
        }
        BinaryOperatorExpression assignment = (BinaryOperatorExpression) previousExpression;
        if (!sameExpression(assignment.getLeftExpression(), indexExpression)) {
            return null;
        }
        if ("+=".equals(assignment.getOperator())) {
            if (isPositiveOne(assignment.getRightExpression())) {
                return "++";
            }
            if (isNegativeOne(assignment.getRightExpression())) {
                return "--";
            }
        }
        return null;
    }

    private static String toCompoundAssignmentOperator(String operator) {
        return switch (operator) {
            case "*" -> "*=";
            case "/" -> "/=";
            case "%" -> "%=";
            case "+" -> "+=";
            case "-" -> "-=";
            case "<<" -> "<<=";
            case ">>" -> ">>=";
            case ">>>" -> ">>>=";
            case "&" -> "&=";
            case "^" -> "^=";
            case "|" -> "|=";
            default -> null;
        };
    }

    private static Expression stripArrayIndexPostOperator(Expression expression) {
        if (!(expression instanceof ArrayExpression arrayExpression)) {
            return expression;
        }
        Expression index = arrayExpression.getIndex();
        if (index == null || !index.isPostOperatorExpression()) {
            return expression;
        }
        PostOperatorExpression postOperatorExpression = (PostOperatorExpression) index;
        return new ArrayExpression(arrayExpression.getLineNumber(), arrayExpression.getExpression(), postOperatorExpression.getExpression());
    }

    private static boolean sameExpression(Expression first, Expression second) {
        if (first == second) {
            return true;
        }
        if (first == null || second == null || first.getClass() != second.getClass()) {
            return false;
        }
        if (first.isLocalVariableReferenceExpression()) {
            ClassFileLocalVariableReferenceExpression lvr1 = (ClassFileLocalVariableReferenceExpression) first;
            ClassFileLocalVariableReferenceExpression lvr2 = (ClassFileLocalVariableReferenceExpression) second;
            return lvr1.getLocalVariable() == lvr2.getLocalVariable();
        }
        if (first.isIntegerConstantExpression()) {
            return first.getIntegerValue() == second.getIntegerValue();
        }
        if (first.isArrayExpression()) {
            return sameExpression(first.getExpression(), second.getExpression())
                    && sameExpression(first.getIndex(), second.getIndex());
        }
        if (first.isFieldReferenceExpression()) {
            return first.getName().equals(second.getName())
                    && sameExpression(first.getExpression(), second.getExpression());
        }
        return false;
    }

    /** The instructions which follow the one being parsed: the code, the offset of the next instruction and the end of the block */
    private static final class FollowingCode {
        private final byte[] code;
        private final int offset;
        private final int end;

        private FollowingCode(byte[] code, int offset, int end) {
            this.code = code;
            this.offset = offset;
            this.end = end;
        }
    }

    /** @return the number of bytes of the following instructions which were consumed too */
    private int parseIINC(Statements statements, DefaultStack<Expression> stack, int lineNumber, int offset, AbstractLocalVariable localVariable, int count, FollowingCode following) {
        if (!stack.isEmpty()) {
            Expression expression = stack.peek();

            if ((count == 1 || count == -1) && expression.getLineNumber() == lineNumber && expression.isLocalVariableReferenceExpression()
                    && ((ClassFileLocalVariableReferenceExpression)expression).getLocalVariable() == localVariable) {
                // ILOAD found -> Create a post-incrementation
                stack.pop();
                stack.push(newPostArithmeticOperatorExpression(lineNumber, expression, count == 1 ? "++" : "--"));
                return 0;
            }

            // 'foo(bar(), ++i)' and 'foo(i, i += 4)': the value of the increment is loaded again by the instruction which follows. As
            // expressions are still waiting on the stack, a statement would be executed before them: it must stay an expression
            int loadLength = lengthOfILoad(following.code, following.offset, following.end, localVariable.getIndex());

            if (loadLength > 0) {
                stack.push(newIncrementExpression(lineNumber, offset, localVariable, count));
                return loadLength;
            }
        }

        statements.add(new ExpressionStatement(newIncrementExpression(lineNumber, offset, localVariable, count)));
        return 0;
    }

    /** @return the length of the 'iload' of a given local variable found at the offset, or 0 if there is no such instruction */
    private static int lengthOfILoad(byte[] code, int offset, int toOffset, int variableIndex) {
        if (offset >= toOffset) {
            return 0;
        }

        int opcode = code[offset] & 255;

        if (opcode == ILOAD) {
            return offset + 1 < toOffset && (code[offset + 1] & 255) == variableIndex ? 2 : 0;
        }
        if (opcode == WIDE) {
            // wide iload: the variable index takes two bytes
            return offset + 3 < toOffset && (code[offset + 1] & 255) == ILOAD
                    && ((code[offset + 2] & 255) << 8 | code[offset + 3] & 255) == variableIndex ? 4 : 0;
        }
        return opcode >= ILOAD_0 && opcode <= ILOAD_3 && opcode - ILOAD_0 == variableIndex ? 1 : 0;
    }

    private Expression newCompoundAssignmentExpression(int lineNumber, int offset, AbstractLocalVariable localVariable, int count) {
        Expression expression = new ClassFileLocalVariableReferenceExpression(lineNumber, offset, localVariable);
        String operator = count >= 0 ? "+=" : "-=";

        return new BinaryOperatorExpression(lineNumber, expression.getType(), expression, operator, new IntegerConstantExpression(lineNumber, expression.getType(), Math.abs(count)), 16);
    }

    private Expression newIncrementExpression(int lineNumber, int offset, AbstractLocalVariable localVariable, int count) {
        Expression expression = new ClassFileLocalVariableReferenceExpression(lineNumber, offset, localVariable);

        if (count == 1) {
            return newPreArithmeticOperatorExpression(lineNumber, "++", expression);
        }
        if (count == -1) {
            return newPreArithmeticOperatorExpression(lineNumber, "--", expression);
        }
        return newCompoundAssignmentExpression(lineNumber, offset, localVariable, count);
    }

    private void parseIF(DefaultStack<Expression> stack, int lineNumber, BasicBlock basicBlock, String operator1, String operator2, int priority) {
        Expression expression = stack.pop();

        if (expression instanceof ClassFileCmpExpression cmp) {
            typeParametersToTypeArgumentsBinder.bindParameterTypesWithArgumentTypes(cmp.getLeftExpression().getType(), cmp.getLeftExpression());
            typeParametersToTypeArgumentsBinder.bindParameterTypesWithArgumentTypes(cmp.getRightExpression().getType(), cmp.getRightExpression());

            boolean inverse = basicBlock.mustInverseCondition();
            String operator = inverse ? operator1 : operator2;
            boolean nanResult = cmp.getNanResult() != 0 && compare(cmp.getNanResult(), operator2);
            if (inverse && cmp.getNanResult() != 0) {
                nanResult = !nanResult;
            }

            if (nanResult && !"!=".equals(operator)) {
                String oppositeOperator = inverse ? operator2 : operator1;
                Expression comparison = new BinaryOperatorExpression(lineNumber, TYPE_BOOLEAN,
                        cmp.getLeftExpression(), oppositeOperator, cmp.getRightExpression(), priority);
                stack.push(new PreOperatorExpression(lineNumber, "!", comparison));
            } else {
                stack.push(new BinaryOperatorExpression(lineNumber, TYPE_BOOLEAN,
                        cmp.getLeftExpression(), operator, cmp.getRightExpression(), priority));
            }
        } else if (expression.getType().isPrimitiveType()) {
            PrimitiveType pt = (PrimitiveType)expression.getType();

            typeParametersToTypeArgumentsBinder.bindParameterTypesWithArgumentTypes(pt, expression, true);

            switch (pt.getJavaPrimitiveFlags()) {
                case FLAG_BOOLEAN:
                    if (expression instanceof ClassFileLocalVariableReferenceExpression reference) {
                        // A value emitted directly as an if-condition is definitively boolean. Constants 0/1
                        // initially create a MAYBE_BOOLEAN local; without this constraint it can survive as
                        // int (or be merged with an earlier char occupying the same JVM slot), yielding Java
                        // such as "int flag; if (flag)".
                        reference.getLocalVariable().typeOnRight(typeBounds, TYPE_BOOLEAN);
                    }
                    if (basicBlock.mustInverseCondition() ^ "==".equals(operator1)) {
                        stack.push(expression);
                    } else {
                        stack.push(new PreOperatorExpression(lineNumber, "!", expression));
                    }
                    break;
                case FLAG_FLOAT:
                    stack.push(new BinaryOperatorExpression(lineNumber, TYPE_BOOLEAN, expression, basicBlock.mustInverseCondition() ? operator1 : operator2, new FloatConstantExpression(lineNumber, 0), 9));
                    break;
                case FLAG_DOUBLE:
                    stack.push(new BinaryOperatorExpression(lineNumber, TYPE_BOOLEAN, expression, basicBlock.mustInverseCondition() ? operator1 : operator2, new DoubleConstantExpression(lineNumber, 0), 9));
                    break;
                case FLAG_LONG:
                    stack.push(new BinaryOperatorExpression(lineNumber, TYPE_BOOLEAN, expression, basicBlock.mustInverseCondition() ? operator1 : operator2, new LongConstantExpression(lineNumber, 0), 9));
                    break;
                default:
                    stack.push(new BinaryOperatorExpression(lineNumber, TYPE_BOOLEAN, expression, basicBlock.mustInverseCondition() ? operator1 : operator2, new IntegerConstantExpression(lineNumber, pt, 0), 9));
                    break;
            }
        } else {
            stack.push(new BinaryOperatorExpression(lineNumber, TYPE_BOOLEAN, expression, basicBlock.mustInverseCondition() ? operator1 : operator2, new NullExpression(lineNumber, expression.getType()), 9));
        }
    }

    private static boolean compare(int value, String operator) {
        return switch (operator) {
            case "==" -> value == 0;
            case "!=" -> value != 0;
            case "<" -> value < 0;
            case ">=" -> value >= 0;
            case ">" -> value > 0;
            case "<=" -> value <= 0;
            default -> false;
        };
    }

    private void parseXRETURN(Statements statements, DefaultStack<Expression> stack, int lineNumber) {
        Expression valueRef = stack.pop();

        if (valueRef.isNewArray()) {
            valueRef = NewArrayMaker.make(statements, valueRef);
        }

        typeParametersToTypeArgumentsBinder.bindParameterTypesWithArgumentTypes(returnedType, valueRef);

        if (lineNumber > valueRef.getLineNumber()) {
            lineNumber = valueRef.getLineNumber();
        }

        if (!statements.isEmpty() && valueRef.isLocalVariableReferenceExpression()) {
            Statement lastStatement = statements.getLast();

            if (lastStatement.isExpressionStatement()) {
                Expression expression = statements.getLast().getExpression();

                if (lineNumber <= expression.getLineNumber() && expression.isBinaryOperatorExpression() &&
                    "=".equals(expression.getOperator()) && expression.getLeftExpression().isLocalVariableReferenceExpression()) {
                    ClassFileLocalVariableReferenceExpression vre1 = (ClassFileLocalVariableReferenceExpression) expression.getLeftExpression();
                    ClassFileLocalVariableReferenceExpression vre2 = (ClassFileLocalVariableReferenceExpression) valueRef;

                    if (vre1.getLocalVariable() == vre2.getLocalVariable()) {
                        // Remove synthetic local variable
                        localVariableMaker.removeLocalVariable(vre1.getLocalVariable());
                        // Remove assignment statement
                        statements.removeLast();
                        statements.add(new ReturnExpressionStatement(lineNumber, expression.getRightExpression()));
                        return;
                    }
                }
            }
        }

        statements.add(new ReturnExpressionStatement(lineNumber, valueRef));
    }

    private void parseGetStatic(DefaultStack<Expression> stack, ConstantPool constants, int lineNumber, int index) {
        ConstantCP constantMemberRef = constants.getConstant(index);
        String typeName = constants.getConstantString(constantMemberRef.getClassIndex(), CONSTANT_Class);
        ConstantNameAndType constantNameAndType = constants.getConstant(constantMemberRef.getNameAndTypeIndex());
        String name = constants.getConstantString(constantNameAndType.getNameIndex(), CONSTANT_Utf8);

        if ("TYPE".equals(name) && typeName.startsWith("java/lang/")) {
            switch (typeName) {
                case StringConstants.JAVA_LANG_BOOLEAN:
                    stack.push(new TypeReferenceDotClassExpression(lineNumber, TYPE_BOOLEAN));
                    return;
                case StringConstants.JAVA_LANG_CHARACTER:
                    stack.push(new TypeReferenceDotClassExpression(lineNumber, TYPE_CHAR));
                    return;
                case StringConstants.JAVA_LANG_FLOAT:
                    stack.push(new TypeReferenceDotClassExpression(lineNumber, TYPE_FLOAT));
                    return;
                case StringConstants.JAVA_LANG_DOUBLE:
                    stack.push(new TypeReferenceDotClassExpression(lineNumber, TYPE_DOUBLE));
                    return;
                case StringConstants.JAVA_LANG_BYTE:
                    stack.push(new TypeReferenceDotClassExpression(lineNumber, TYPE_BYTE));
                    return;
                case StringConstants.JAVA_LANG_SHORT:
                    stack.push(new TypeReferenceDotClassExpression(lineNumber, TYPE_SHORT));
                    return;
                case StringConstants.JAVA_LANG_INTEGER:
                    stack.push(new TypeReferenceDotClassExpression(lineNumber, TYPE_INT));
                    return;
                case StringConstants.JAVA_LANG_LONG:
                    stack.push(new TypeReferenceDotClassExpression(lineNumber, TYPE_LONG));
                    return;
                case StringConstants.JAVA_LANG_VOID:
                    stack.push(new TypeReferenceDotClassExpression(lineNumber, TYPE_VOID));
                    return;
            }
        }

        ObjectType ot = typeMaker.makeFromInternalTypeName(typeName);
        String descriptor = constants.getConstantString(constantNameAndType.getSignatureIndex(), CONSTANT_Utf8);
        Type type = makeFieldType(ot.getInternalName(), name, descriptor);
        Expression objectRef = new ObjectTypeReferenceExpression(lineNumber, unshadowedType(ot), !internalTypeName.equals(typeName) || localVariableMaker.containsName(name));
        stack.push(typeParametersToTypeArgumentsBinder.newFieldReferenceExpression(lineNumber, type, objectRef, ot, name, descriptor));
    }

    private void parsePutStatic(Statements statements, DefaultStack<Expression> stack, ConstantPool constants, int lineNumber, int index) {
        ConstantCP constantMemberRef = constants.getConstant(index);
        String typeName = constants.getConstantString(constantMemberRef.getClassIndex(), CONSTANT_Class);
        ObjectType ot = typeMaker.makeFromInternalTypeName(typeName);
        ConstantNameAndType constantNameAndType = constants.getConstant(constantMemberRef.getNameAndTypeIndex());
        String name = constants.getConstantString(constantNameAndType.getNameIndex(), CONSTANT_Utf8);
        String descriptor = constants.getConstantString(constantNameAndType.getSignatureIndex(), CONSTANT_Utf8);
        Type type = makeFieldType(ot.getInternalName(), name, descriptor);
        Expression valueRef = stack.pop();
        Expression objectRef = new ObjectTypeReferenceExpression(lineNumber, unshadowedType(ot), !internalTypeName.equals(typeName) || localVariableMaker.containsName(name));
        FieldReferenceExpression fieldRef = typeParametersToTypeArgumentsBinder.newFieldReferenceExpression(lineNumber, type, objectRef, ot, name, descriptor);
        parsePUT(statements, stack, lineNumber, fieldRef, valueRef);
    }

    private void parseGetField(DefaultStack<Expression> stack, ConstantPool constants, int lineNumber, int index) {
        ConstantCP constantMemberRef = constants.getConstant(index);
        String typeName = constants.getConstantString(constantMemberRef.getClassIndex(), CONSTANT_Class);
        ObjectType ot = typeMaker.makeFromInternalTypeName(typeName);
        ConstantNameAndType constantNameAndType = constants.getConstant(constantMemberRef.getNameAndTypeIndex());
        String name = constants.getConstantString(constantNameAndType.getNameIndex(), CONSTANT_Utf8);
        String descriptor = constants.getConstantString(constantNameAndType.getSignatureIndex(), CONSTANT_Utf8);
        Type type = makeFieldType(ot.getInternalName(), name, descriptor);
        Expression objectRef = stack.pop();
        stack.push(typeParametersToTypeArgumentsBinder.newFieldReferenceExpression(lineNumber, type, getFieldInstanceReference(objectRef, ot,  name), ot, name, descriptor));
    }

    private void parsePutField(Statements statements, DefaultStack<Expression> stack, ConstantPool constants, int lineNumber, int index) {
        ConstantCP constantMemberRef = constants.getConstant(index);
        String typeName = constants.getConstantString(constantMemberRef.getClassIndex(), CONSTANT_Class);
        ObjectType ot = typeMaker.makeFromInternalTypeName(typeName);
        ConstantNameAndType constantNameAndType = constants.getConstant(constantMemberRef.getNameAndTypeIndex());
        String name = constants.getConstantString(constantNameAndType.getNameIndex(), CONSTANT_Utf8);
        String descriptor = constants.getConstantString(constantNameAndType.getSignatureIndex(), CONSTANT_Utf8);
        Type type = makeFieldType(ot.getInternalName(), name, descriptor);
        Expression valueRef = stack.pop();
        Expression objectRef = stack.pop();
        FieldReferenceExpression fieldRef = typeParametersToTypeArgumentsBinder.newFieldReferenceExpression(lineNumber, type, getFieldInstanceReference(objectRef, ot,  name), ot, name, descriptor);
        parsePUT(statements, stack, lineNumber, fieldRef, valueRef);
    }

    private static Expression getLastRightExpression(Expression boe) {
        do {
            if (! "=".equals(boe.getOperator())) {
                return boe;
            }

            if (! boe.getRightExpression().isBinaryOperatorExpression()) {
                return boe.getRightExpression();
            }

            boe = boe.getRightExpression();
        } while (true);
    }

    private Expression newNewExpression(int lineNumber, String internalTypeName) {
        ObjectType objectType = typeMaker.makeFromInternalTypeName(internalTypeName);

        if (objectType.getQualifiedName() == null && objectType.getName() == null) {
            ClassFileTypeDeclaration typeDeclaration = bodyDeclaration.getInnerTypeDeclaration(internalTypeName);

            if (typeDeclaration == null) {
                return new ClassFileNewExpression(lineNumber, TYPE_OBJECT, false, diamondSupported);
            }
            if (typeDeclaration.isClassDeclaration()) {
                ClassFileClassDeclaration declaration = (ClassFileClassDeclaration) typeDeclaration;
                BodyDeclaration localBodyDeclaration;

                if (this.internalTypeName.equals(internalTypeName)) {
                    localBodyDeclaration = null;
                } else {
                    localBodyDeclaration = declaration.getBodyDeclaration();
                }

                boolean diamondPossible = majorVersion > MAJOR_1_8 || localBodyDeclaration == null && majorVersion >= MAJOR_1_7;
                if (!Utils.isEmpty(declaration.getInterfaces())) {
                    return new ClassFileNewExpression(lineNumber, (ObjectType) declaration.getInterfaces(), localBodyDeclaration, true, false, diamondPossible);
                }
                if (declaration.getSuperType() != null) {
                    return new ClassFileNewExpression(lineNumber, declaration.getSuperType(), localBodyDeclaration, true, false, diamondPossible);
                }
                return new ClassFileNewExpression(lineNumber, TYPE_OBJECT, localBodyDeclaration, true, false, diamondPossible);
            }
        }

        return new ClassFileNewExpression(lineNumber, objectType, false, diamondSupported);
    }

    /**
     * Operators = { "+", "-", "*", "/", "%", "<<", ">>", ">>>" }
     * See "Additive Operators (+ and -) for Numeric Types": https://docs.oracle.com/javase/specs/jls/se7/html/jls-15.html#jls-15.18.2
     * See "Shift Operators":                                https://docs.oracle.com/javase/specs/jls/se7/html/jls-15.html#jls-15.19
     */
    private Expression newIntegerBinaryOperatorExpression(int lineNumber, Expression leftExpression, String operator, Expression rightExpression, int priority) {
        if (leftExpression.isLocalVariableReferenceExpression()) {
            AbstractLocalVariable leftVariable = ((ClassFileLocalVariableReferenceExpression)leftExpression).getLocalVariable();
            leftVariable.typeOnLeft(typeBounds, MAYBE_BYTE_TYPE);
        }

        if (rightExpression.isLocalVariableReferenceExpression()) {
            AbstractLocalVariable rightVariable = ((ClassFileLocalVariableReferenceExpression)rightExpression).getLocalVariable();
            rightVariable.typeOnLeft(typeBounds, MAYBE_BYTE_TYPE);
        }

        return new BinaryOperatorExpression(lineNumber, TYPE_INT, leftExpression, operator, rightExpression, priority);
    }

    /**
     * Operators = { "&", "|", "^" }
     * See "Binary Numeric Promotion": https://docs.oracle.com/javase/specs/jls/se7/html/jls-15.html#jls-15.22.1
     */
    private Expression newIntegerOrBooleanBinaryOperatorExpression(int lineNumber, Expression leftExpression, String operator, Expression rightExpression, int priority) {
        Type type = TYPE_INT;

        if (leftExpression.isLocalVariableReferenceExpression()) {
            AbstractLocalVariable leftVariable = ((ClassFileLocalVariableReferenceExpression)leftExpression).getLocalVariable();

            if (rightExpression.isLocalVariableReferenceExpression()) {
                AbstractLocalVariable rightVariable = ((ClassFileLocalVariableReferenceExpression)rightExpression).getLocalVariable();

                if (leftVariable.isAssignableFrom(typeBounds, TYPE_BOOLEAN) || rightVariable.isAssignableFrom(typeBounds, TYPE_BOOLEAN)) {
                    leftVariable.variableOnRight(typeBounds, rightVariable);
                    rightVariable.variableOnLeft(typeBounds, leftVariable);

                    if (leftVariable.getType() == TYPE_BOOLEAN || rightVariable.getType() == TYPE_BOOLEAN) {
                        type = TYPE_BOOLEAN;
                    }
                }
            } else if (rightExpression.getType() == TYPE_BOOLEAN) {
                type = TYPE_BOOLEAN;
                leftVariable.typeOnRight(typeBounds, type);
            }
        } else if (rightExpression.isLocalVariableReferenceExpression() && leftExpression.getType() == TYPE_BOOLEAN) {
            AbstractLocalVariable rightVariable = ((ClassFileLocalVariableReferenceExpression)rightExpression).getLocalVariable();
            type = TYPE_BOOLEAN;
            rightVariable.typeOnRight(typeBounds, type);
        }

        if (type == TYPE_INT && leftExpression.getType().isPrimitiveType() && rightExpression.getType().isPrimitiveType()) {
            int leftFlags = ((PrimitiveType)leftExpression.getType()).getFlags();
            int rightFlags = ((PrimitiveType)rightExpression.getType()).getFlags();
            boolean leftBoolean = (leftFlags & FLAG_BOOLEAN) != 0;
            boolean rightBoolean = (rightFlags & FLAG_BOOLEAN) != 0;
            int commonflags = leftFlags | rightFlags;

            if (!leftBoolean || !rightBoolean) {
                commonflags &= ~FLAG_BOOLEAN;
            }

            type = PrimitiveTypeUtil.getPrimitiveTypeFromFlags(commonflags);

            if (type == null) {
                type = TYPE_INT;
            }
        }

        typeParametersToTypeArgumentsBinder.bindParameterTypesWithArgumentTypes(leftExpression.getType(), rightExpression);
        typeParametersToTypeArgumentsBinder.bindParameterTypesWithArgumentTypes(rightExpression.getType(), leftExpression);

        return new BinaryOperatorExpression(lineNumber, type, leftExpression, operator, rightExpression, priority);
    }

    /**
     * Operators = { "==", "!=" }
     * See "Numerical Equality Operators == and !=": https://docs.oracle.com/javase/specs/jls/se7/html/jls-15.html#jls-15.21.1
     */
    private Expression newIntegerOrBooleanComparisonOperatorExpression(int lineNumber, Expression leftExpression, String operator, Expression rightExpression, int priority) {
        if (leftExpression.isLocalVariableReferenceExpression()) {
            AbstractLocalVariable leftVariable = ((ClassFileLocalVariableReferenceExpression)leftExpression).getLocalVariable();

            if (rightExpression.isLocalVariableReferenceExpression()) {
                AbstractLocalVariable rightVariable = ((ClassFileLocalVariableReferenceExpression)rightExpression).getLocalVariable();

                if (leftVariable.isAssignableFrom(typeBounds, TYPE_BOOLEAN) || rightVariable.isAssignableFrom(typeBounds, TYPE_BOOLEAN)) {
                    leftVariable.variableOnRight(typeBounds, rightVariable);
                    rightVariable.variableOnLeft(typeBounds, leftVariable);
                }
            } else if (rightExpression.getType() == TYPE_BOOLEAN) {
                leftVariable.typeOnRight(typeBounds, TYPE_BOOLEAN);
            }
        } else if (rightExpression.isLocalVariableReferenceExpression() && leftExpression.getType() == TYPE_BOOLEAN) {
            AbstractLocalVariable rightVariable = ((ClassFileLocalVariableReferenceExpression)rightExpression).getLocalVariable();
            rightVariable.typeOnRight(typeBounds, TYPE_BOOLEAN);
        }

        typeParametersToTypeArgumentsBinder.bindOperandTypeWithOtherOperandType(leftExpression.getType(), rightExpression);
        typeParametersToTypeArgumentsBinder.bindOperandTypeWithOtherOperandType(rightExpression.getType(), leftExpression);

        return new BinaryOperatorExpression(lineNumber, TYPE_BOOLEAN, leftExpression, operator, rightExpression, priority);
    }

    /**
     * Operators = { "==", "!=" }
     * See "Numerical Equality Operators == and !=": https://docs.oracle.com/javase/specs/jls/se7/html/jls-15.html#jls-15.21.1
     */
    private Expression newIntegerComparisonOperatorExpression(int lineNumber, Expression leftExpression, String operator, Expression rightExpression, int priority) {
        if (leftExpression.isLocalVariableReferenceExpression()) {
            AbstractLocalVariable leftVariable = ((ClassFileLocalVariableReferenceExpression)leftExpression).getLocalVariable();
            leftVariable.typeOnLeft(typeBounds, MAYBE_BYTE_TYPE);
        }

        if (rightExpression.isLocalVariableReferenceExpression()) {
            AbstractLocalVariable rightVariable = ((ClassFileLocalVariableReferenceExpression)rightExpression).getLocalVariable();
            rightVariable.typeOnLeft(typeBounds, MAYBE_BYTE_TYPE);
        }

        typeParametersToTypeArgumentsBinder.bindParameterTypesWithArgumentTypes(leftExpression.getType(), rightExpression);
        typeParametersToTypeArgumentsBinder.bindParameterTypesWithArgumentTypes(rightExpression.getType(), leftExpression);

        return new BinaryOperatorExpression(lineNumber, TYPE_BOOLEAN, leftExpression, operator, rightExpression, priority);
    }

    private Expression newPreArithmeticOperatorExpression(int lineNumber, String operator, Expression expression) {
        reduceIntegerLocalVariableType(expression);
        return new PreOperatorExpression(lineNumber, operator, expression);
    }

    private Expression newPostArithmeticOperatorExpression(int lineNumber, Expression expression, String operator) {
        reduceIntegerLocalVariableType(expression);
        return new PostOperatorExpression(lineNumber, expression, operator);
    }

    private void reduceIntegerLocalVariableType(Expression expression) {
        if (expression.isLocalVariableReferenceExpression()) {
            ClassFileLocalVariableReferenceExpression lvre = (ClassFileLocalVariableReferenceExpression)expression;

            if (lvre.getLocalVariable().isPrimitiveLocalVariable()) {
                AbstractLocalVariable plv = lvre.getLocalVariable();
                if (plv.isAssignableFrom(typeBounds, MAYBE_BOOLEAN_TYPE)) {
                    plv.typeOnRight(typeBounds, MAYBE_BYTE_TYPE);
                }
            }
        }
    }

    /**
     * @return expression, 'this' or 'super'
     */
    private Expression getFieldInstanceReference(Expression expression, ObjectType ot, String name) {
        if (!expression.isThisExpression() || ot.getInternalName().equals(expression.getType().getInternalName())) {
            return expression;
        }
        memberVisitor.init(name, null);
        for (ClassFileFieldDeclaration field : bodyDeclaration.getFieldDeclarations()) {
            field.getFieldDeclarators().accept(memberVisitor);
            if (memberVisitor.found()) {
                // this class declares a field of that name: 'super' reaches the one of the direct superclass, an owner higher up needs a cast
                return expression.getType() instanceof ObjectType thisType && typeMaker.isRawTypeAssignable(ot, thisType)
                        ? inheritedFieldReceiver(expression, thisType, ot)
                        : new SuperExpression(expression.getLineNumber(), expression.getType());
            }
        }
        if (expression.getType() instanceof ObjectType thisType && typeMaker.isRawTypeAssignable(ot, thisType)) {
            return inheritedFieldReceiver(expression, thisType, ot);
        }
        return expression;
    }

    /**
     * javac names the class of the receiver for an inherited field: the declaring class is only named by 'super.field' or by the
     * access to a private field of a superclass, which 'super.' reaches too when it is the direct superclass (otherwise an
     * intermediate class may hide the field: the cast names the owner).
     */
    private Expression inheritedFieldReceiver(Expression thisExpression, ObjectType thisType, ObjectType owner) {
        TypeMaker.TypeTypes typeTypes = typeMaker.makeTypeTypes(thisType.getInternalName());

        return typeTypes != null && typeTypes.getSuperType() != null && typeTypes.getSuperType().getInternalName().equals(owner.getInternalName())
            ? new SuperExpression(thisExpression.getLineNumber(), thisExpression.getType())
            : new CastExpression(thisExpression.getLineNumber(), parameterizedOwner(thisType, owner), thisExpression);
    }

    /** The owner as the class sees it, with its type arguments ('A&lt;K, V&gt;' for the 'A&lt;K, V&gt;' a 'B&lt;K, V&gt;' extends): a raw cast makes the field an Object */
    private ObjectType parameterizedOwner(ObjectType thisType, ObjectType owner) {
        if (owner.getTypeArguments() != null || thisType.getTypeArguments() == null) {
            return owner;
        }
        ObjectType parameterized = typeMaker.searchSuperParameterizedType(typeMaker.makeFromInternalTypeName(owner.getInternalName()), thisType);

        return parameterized != null && parameterized.getTypeArguments() != null ? parameterized : owner;
    }

    /**
     * @return expression, 'this' or 'super'
     */
    private Expression getMethodInstanceReference(Expression expression, ObjectType ot, String name, String descriptor, boolean specialInvocation) {
        if (bodyDeclaration.getMethodDeclarations() != null && expression.isThisExpression()) {
            String internalName = expression.getType().getInternalName();

            if (!ot.getInternalName().equals(internalName)) {
                if (specialInvocation) {
                    // invokespecial bypasses virtual dispatch even when this class does not override the method.
                    if (Arrays.asList(bodyDeclaration.getClassFile().getInterfaceTypeNames()).contains(ot.getInternalName())) {
                        return new QualifiedSuperExpression(expression.getLineNumber(), ot);
                    }
                    return new SuperExpression(expression.getLineNumber(), expression.getType());
                }
                memberVisitor.init(name, descriptor);

                for (ClassFileConstructorOrMethodDeclaration member : bodyDeclaration.getMethodDeclarations()) {
                    member.accept(memberVisitor);
                    if (memberVisitor.found()) {
                        String[] interfaceTypeNames = member.getClassFile().getInterfaceTypeNames();
                        if (Arrays.asList(interfaceTypeNames).contains(ot.getInternalName())) {
                            return new QualifiedSuperExpression(expression.getLineNumber(), ot);
                        }
                        return new SuperExpression(expression.getLineNumber(), expression.getType());
                    }
                }

                // An overload with the same name in this class can obscure the intended inherited call.
                // Object.toString() is the exception: it is virtual and frequently used deliberately so an
                // overriding implementation on the runtime type is dispatched (e.g. AbstractPartial).
                if (!TYPE_OBJECT.rawEquals(ot) || !"toString".equals(name) || !"()Ljava/lang/String;".equals(descriptor)) {
                    memberVisitor.init(name, null);

                    for (ClassFileConstructorOrMethodDeclaration member : bodyDeclaration.getMethodDeclarations()) {
                        member.accept(memberVisitor);
                        if (memberVisitor.found()) {
                            String[] interfaceTypeNames = member.getClassFile().getInterfaceTypeNames();
                            if (Arrays.asList(interfaceTypeNames).contains(ot.getInternalName())) {
                                return new QualifiedSuperExpression(expression.getLineNumber(), ot);
                            }
                            return new SuperExpression(expression.getLineNumber(), expression.getType());
                        }
                    }
                }

            }
        }

        return expression;
    }

    private static void checkStack(DefaultStack<Expression> stack, byte[] code, int offset) {
        if (stack.size() > 1 && offset < code.length) {
            int opcode = code[offset+1] & 255;

            if (opcode == ARETURN || opcode == POP) {
                // Duplicate last expression
                Expression condition = stack.pop();
                stack.push(stack.peek());
                stack.push(condition);
            }
        }
    }

    public static boolean isAssertCondition(String internalTypeName, BasicBlock basicBlock) {
        ControlFlowGraph cfg = basicBlock.getControlFlowGraph();
        int offset = basicBlock.getFromOffset();
        int toOffset = basicBlock.getToOffset();

        if (offset + 3 > toOffset) {
            return false;
        }

        Method method = cfg.getMethod();
        byte[] code = method.getCode().getCode();
        int opcode = code[offset] & 255;

        if (opcode != GETSTATIC) {
            return false;
        }

        ConstantPool constants = method.getConstantPool();
        ConstantCP constantMemberRef = constants.getConstant( (code[++offset] & 255) << 8 | code[++offset] & 255 );
        ConstantNameAndType constantNameAndType = constants.getConstant(constantMemberRef.getNameAndTypeIndex());
        String name = constants.getConstantString(constantNameAndType.getNameIndex(), CONSTANT_Utf8);

        if (! "$assertionsDisabled".equals(name)) {
            return false;
        }

        String descriptor = constants.getConstantString(constantNameAndType.getSignatureIndex(), CONSTANT_Utf8);

        if (! "Z".equals(descriptor)) {
            return false;
        }

        String typeName = constants.getConstantString(constantMemberRef.getClassIndex(), CONSTANT_Class);

        // The flag is the one of the class, or of the class which contains it: the body of a constant of an enum, an inner class
        return (internalTypeName + '$').startsWith(typeName + '$');
    }

    /** @return the length of the instruction which stores the exception at the beginning of a handler, or which pops it */
    public static int lengthOfExceptionStore(byte[] code, int offset) {
        int opcode = code[offset] & 255;

        if (opcode == WIDE) {
            return 4;
        }
        return opcode == ASTORE ? 2 : 1;
    }

    public static int getExceptionLocalVariableIndex(BasicBlock basicBlock) {
        ControlFlowGraph cfg = basicBlock.getControlFlowGraph();
        int offset = basicBlock.getFromOffset();
        int toOffset = basicBlock.getToOffset();

        if (offset + 1 > toOffset) {
            throw new IllegalStateException();
        }

        Method method = cfg.getMethod();
        byte[] code = method.getCode().getCode();
        int opcode = code[offset] & 255;

        return switch (opcode) {
            case ASTORE -> code[++offset] & 255;
            case WIDE -> code[offset + 1] == (byte)ASTORE ? (code[offset + 2] & 255) << 8 | code[offset + 3] & 255 : -1;
            case ASTORE_0, ASTORE_1, ASTORE_2, ASTORE_3 -> opcode - ASTORE_0;
            case POP, POP2 -> -1;
            default -> -1;
        };
    }

    private static class MemberVisitor extends AbstractJavaSyntaxVisitor {
        protected String name;
        protected String descriptor;
        protected boolean found;

        public void init(String name, String descriptor) {
            this.name = name;
            this.descriptor = descriptor;
            this.found = false;
        }

        public boolean found() {
            return found;
        }

        @Override
        public void visit(FieldDeclarator declaration) {
            found |= declaration.getName().equals(name);
        }

        @Override
        public void visit(MethodDeclaration declaration) {
            found |= declaration.getName().equals(name) && (descriptor == null || declaration.getDescriptor().equals(descriptor));
        }
    }

    private static class LambdaParameterNamesVisitor extends AbstractNopDeclarationVisitor {
        protected DefaultList<String> names;
        protected DefaultList<Type> types;

        public void init() {
            names = new DefaultList<>();
            types = new DefaultList<>();
        }

        public List<String> getNames() {
            return names;
        }

        public List<Type> getTypes() {
            return types;
        }

        @Override
        public void visit(FormalParameter declaration) {
            names.add(declaration.getName());
            types.add(declaration.getType());
        }

        @Override
        public void visit(FormalParameters declarations) {
            for (FormalParameter formalParameter : declarations) {
                formalParameter.accept(this);
            }
        }
    }

    private static class JsrReturnAddressExpression extends NullExpression {
        public JsrReturnAddressExpression() {
            super(TYPE_VOID);
        }

        @Override
        public String toString() {
            return "JsrReturnAddressExpression{}";
        }
    }

    private Type makeFieldType(String internalTypeName, String fieldName, String descriptor) {
        Type type = typeMaker.makeFieldType(internalTypeName, fieldName, descriptor);

        if (!genericTypesSupported) {
            eraseTypeArgumentVisitor.init();
            type.accept(eraseTypeArgumentVisitor);
            type = (Type)eraseTypeArgumentVisitor.getBaseType();
        }

        return type;
    }

    /**
     * A field in scope hides a type of the same simple name when the type is used as a qualifier (JLS 6.4.2),
     * e.g. 'UUID.fromString(s)' inside 'TypeAdapter<UUID> UUID = ...': print the qualified name instead.
     */
    private ObjectType unshadowedType(ObjectType ot) {
        if (ot.getClass() == ObjectType.class && ot.getDimension() == 0 && ot.getName() != null
                && !ot.getName().equals(ot.getQualifiedName()) && fieldNamesInScope.contains(ot.getName())) {
            return new ObjectType(ot.getInternalName(), ot.getQualifiedName(), ot.getQualifiedName());
        }
        return ot;
    }

    /** The types of the expressions a lambda captures, in the order of the leading parameters of its synthetic method */
    private static List<Type> capturedParameterTypes(BaseExpression indyParameters, boolean capturesThis) {
        if (indyParameters == null) {
            return Collections.emptyList();
        }
        return StreamSupport.stream(indyParameters.spliterator(), false).skip(capturesThis ? 1 : 0).map(Expression::getType).toList();
    }

    /** '(v = this.f) instanceof T', '(a + b) instanceof T': the operation is the operand of the test, between parentheses */
    private static Expression parenthesizedAssignment(Expression operand) {
        return operand.isBinaryOperatorExpression() ? new ParenthesesExpression(operand.getLineNumber(), operand) : operand;
    }

    /**
     * Before Java 16 'instanceof' only accepts reifiable types: an inner class of a generic class must then be spelled out
     * with its (raw) outer class, which is what the fully qualified name does ('TypeAdapter.NullSafeTypeAdapter').
     */
    private Type rawQualifiedInstanceOfType(Type type) {
        // (only where the outer class is the one being decompiled, or encloses it: the name of the outer class is then left out)
        if (type instanceof InnerObjectType innerObjectType && innerObjectType.getDimension() == 0 && innerObjectType.getOuterType() != null
                && enclosingTypeNames.contains(innerObjectType.getOuterType().getInternalName())
                && !isStaticNestedClass(innerObjectType.getInternalName())) {
            TypeMaker.TypeTypes outerTypeTypes = typeMaker.makeTypeTypes(innerObjectType.getOuterType().getInternalName());

            if (outerTypeTypes != null && outerTypeTypes.getTypeParameters() != null) {
                String qualifiedName = innerObjectType.getQualifiedName();
                int lastSlash = innerObjectType.getInternalName().lastIndexOf('/');
                String nameInPackage = lastSlash < 0 ? qualifiedName : qualifiedName.substring(lastSlash + 1);

                return new ObjectType(innerObjectType.getInternalName(), qualifiedName, nameInPackage);
            }
        }
        return type;
    }

    private boolean isStaticNestedClass(String internalTypeName) {
        for (ClassFile outer = classFile; outer != null; outer = outer.getOuterClassFile()) {
            for (ClassFile inner : outer.getInnerClassFiles() == null ? List.<ClassFile>of() : outer.getInnerClassFiles()) {
                if (internalTypeName.equals(inner.getInternalTypeName())) {
                    return inner.isStatic();
                }
            }
        }
        return false;
    }

    private TypeMaker.MethodTypes makeMethodTypes(String internalTypeName, String methodName, String descriptor) {
        TypeMaker.MethodTypes methodTypes = typeMaker.makeMethodTypes(internalTypeName, methodName, descriptor);

        if (!genericTypesSupported) {
            TypeMaker.MethodTypes mt = new TypeMaker.MethodTypes();

            if (methodTypes.getParameterTypes() != null) {
                eraseTypeArgumentVisitor.init();
                methodTypes.getParameterTypes().accept(eraseTypeArgumentVisitor);
                mt.setParameterTypes(eraseTypeArgumentVisitor.getBaseType());
            }

            eraseTypeArgumentVisitor.init();
            methodTypes.getReturnedType().accept(eraseTypeArgumentVisitor);
            mt.setReturnedType((Type)eraseTypeArgumentVisitor.getBaseType());

            if (methodTypes.getExceptionTypes() != null) {
                eraseTypeArgumentVisitor.init();
                methodTypes.getExceptionTypes().accept(eraseTypeArgumentVisitor);
                mt.setExceptionTypes(eraseTypeArgumentVisitor.getBaseType());
            }

            methodTypes = mt;
        }

        return methodTypes;
    }

    protected static Expression forceExplicitCastExpression(Expression expression) {
        // In case of downcasting, set all cast expression children as explicit to prevent missing castings
        Expression exp = expression;

        CastExpression ce;
        while (exp.isCastExpression()) {
            ce = (CastExpression)exp;
            ce.setExplicit(true);
            exp = ce.getExpression();
        }

        return expression;
    }
}
