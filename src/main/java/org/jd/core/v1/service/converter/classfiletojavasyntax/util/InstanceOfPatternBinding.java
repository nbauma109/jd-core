/*
 * Copyright (c) 2026 Nicolas Baumann (@nbauma109), with Claude Sonnet 5.5.
 * This project is distributed under the GPLv3 license.
 * This is a Copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */
package org.jd.core.v1.service.converter.classfiletojavasyntax.util;

import org.apache.bcel.Const;
import org.apache.bcel.classfile.Code;
import org.apache.bcel.classfile.CodeException;
import org.apache.bcel.classfile.ConstantCP;
import org.apache.bcel.classfile.ConstantNameAndType;
import org.apache.bcel.classfile.ConstantPool;
import org.apache.bcel.classfile.LocalVariable;
import org.apache.bcel.classfile.LocalVariableTable;
import org.apache.bcel.classfile.Method;
import org.apache.bcel.generic.CHECKCAST;
import org.apache.bcel.generic.INSTANCEOF;
import org.apache.bcel.generic.CPInstruction;
import org.apache.bcel.generic.ClassGenException;
import org.apache.bcel.generic.AALOAD;
import org.apache.bcel.generic.ALOAD;
import org.apache.bcel.generic.ConstantPushInstruction;
import org.apache.bcel.generic.ILOAD;
import org.apache.bcel.generic.ASTORE;
import org.apache.bcel.generic.ATHROW;
import org.apache.bcel.generic.BranchInstruction;
import org.apache.bcel.generic.DUP;
import org.apache.bcel.generic.FieldInstruction;
import org.apache.bcel.generic.InvokeInstruction;
import org.apache.bcel.generic.GotoInstruction;
import org.apache.bcel.generic.Instruction;
import org.apache.bcel.generic.InstructionHandle;
import org.apache.bcel.generic.ReturnInstruction;
import org.apache.bcel.generic.Select;
import org.apache.bcel.generic.InstructionList;
import org.apache.bcel.generic.Type;
import org.jd.core.v1.api.loader.Loader;

import java.util.ArrayDeque;
import java.util.Objects;
import java.util.List;
import java.util.Optional;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashSet;
import java.util.Set;
import java.util.HashMap;
import java.util.Map;

import static org.apache.bcel.Const.ALOAD;
import static org.apache.bcel.Const.ALOAD_0;
import static org.apache.bcel.Const.ALOAD_3;
import static org.apache.bcel.Const.ASTORE;
import static org.apache.bcel.Const.ASTORE_0;
import static org.apache.bcel.Const.ASTORE_3;
import static org.apache.bcel.Const.CHECKCAST;
import static org.apache.bcel.Const.GETFIELD;
import static org.apache.bcel.Const.GETSTATIC;
import static org.apache.bcel.Const.IFEQ;
import static org.apache.bcel.Const.GOTO_W;
import static org.apache.bcel.Const.IFNONNULL;
import static org.apache.bcel.Const.IFNULL;
import static org.apache.bcel.Const.JSR;
import static org.apache.bcel.Const.JSR_W;
import static org.apache.bcel.Const.LOOKUPSWITCH;
import static org.apache.bcel.Const.TABLESWITCH;
import static org.apache.bcel.Const.INSTANCEOF;

/**
 * The binding of the variable of 'x instanceof T v': javac compiles it to
 * <pre>aload x; instanceof T; ifeq L; aload x; checkcast T; astore v</pre>
 * The three instructions which follow the test only bind the variable: they are no statement.
 *
 * @param storeIndex index of the local variable which is bound
 * @param storeOffset offset of the 'astore'
 * @param storeEndOffset offset which follows the 'astore'
 * @param firstSkippedOffset offset of the 'aload' which follows the test
 * @param skippedLength length in bytes of 'aload; checkcast; astore'
 */
public record InstanceOfPatternBinding(int storeIndex, int storeOffset, int storeEndOffset, int firstSkippedOffset, int skippedLength) {

    /** Java 16 */
    private static final int MIN_MAJOR_VERSION = 60;

    /** The configuration key which turns the patterns off, for output which has to be recompiled with a source level older than 16 */
    public static final String CONFIGURATION_KEY = "instanceOfPatterns";

    private static final ThreadLocal<Boolean> ENABLED = ThreadLocal.withInitial(() -> Boolean.TRUE);

    /** The classes which the bindings of generic types are checked against, for the current thread */
    private static final ThreadLocal<Loader> LOADER = new ThreadLocal<>();

    public static void setLoader(Loader loader) {
        LOADER.set(loader);
    }

    /** Java 21: an unconditional pattern ('String s instanceof String t') is legal from there only */
    private static final int UNCONDITIONAL_PATTERN_MAJOR_VERSION = 65;

    /** The major version of the class which is decompiled, for the current thread; the latest one when it is not known */
    private static final ThreadLocal<Integer> MAJOR_VERSION = ThreadLocal.withInitial(() -> Integer.MAX_VALUE);

    public static void setMajorVersion(int majorVersion) {
        MAJOR_VERSION.set(majorVersion);
    }

    /** @return the major version of the class file which is decompiled */
    public static int getMajorVersion() {
        return MAJOR_VERSION.get();
    }

    /** @return the loader of the classes which are decompiled, null when it is not known */
    public static Loader getLoader() {
        return LOADER.get();
    }

    /** Enables the patterns for the current thread, which decompiles one class at a time */
    public static void setEnabled(boolean enabled) {
        ENABLED.set(enabled);
    }

    /** An older class file cannot come from a pattern: its hand-written cast has to stay recompilable with its own source level */
    public static boolean isSupportedBy(int majorVersion) {
        return majorVersion >= MIN_MAJOR_VERSION && ENABLED.get();
    }

    /** @return the bindings of the method, by the offset of their 'instanceof' */
    public static Map<Integer, InstanceOfPatternBinding> find(Method method) {
        Code code = method.getCode();

        Map<Integer, InstanceOfPatternBinding> bindings = find(code.getCode(), parameterSlots(method), code.getLocalVariableTable(), method.getConstantPool(),
                code.getExceptionTable() == null ? new CodeException[0] : code.getExceptionTable());
        LocalVariable[] generics = code.getLocalVariableTypeTable() == null ? new LocalVariable[0] : code.getLocalVariableTypeTable().getLocalVariableTypeTable();

        bindings.entrySet().removeIf(entry -> isUncheckedGeneric(entry.getKey(), entry.getValue(), code.getCode(), generics, method.getConstantPool())
                || isUnconditional(entry.getKey(), entry.getValue(), method));
        return bindings;
    }

    /** Before Java 21 'value instanceof String text' is an error when 'value' is a 'String' already: the test and the cast stay */
    private static boolean isUnconditional(int instanceOfOffset, InstanceOfPatternBinding binding, Method method) {
        if (MAJOR_VERSION.get() >= UNCONDITIONAL_PATTERN_MAJOR_VERSION) {
            return false;
        }

        Code code = method.getCode();
        String tested = castDescriptor(code.getCode(), instanceOfOffset, method.getConstantPool());
        boolean field = isFieldOperand(code.getCode(), instanceOfOffset);
        int slot = field ? -1 : loadedIndex(code.getCode(), binding.firstSkippedOffset());
        String operand = field ? typeOfTheField(code.getCode(), instanceOfOffset, method.getConstantPool()) : operandDescriptor(method, slot, instanceOfOffset);
        Loader loader = LOADER.get();

        if (operand == null || !field && (isTypeVariable(code, slot, instanceOfOffset) || isGenericParameter(method, slot))) {
            // Without a local variable table the type of the operand is unknown ('this', a local), and the erasure of a type variable omits its other bounds: the test stays
            return true;
        }
        return tested != null && operand != null && (tested.equals(operand) || isArrayWhichIsATestedSuperType(operand, tested)
                || loader != null && !operand.startsWith("[") && (ClassMetadata.isSubtype(loader, erasure(operand), erasure(tested)) || !isKnown(loader, operand)));
    }

    /** @return true if the hierarchy of the operand is known: 'Object' is nobody's sub type, any other class has to be read to say whether it is the tested type or a sub type of it */
    private static boolean isKnown(Loader loader, String operandDescriptor) {
        String name = erasure(operandDescriptor);

        return "java/lang/Object".equals(name) || ClassMetadata.isKnown(loader, name);
    }

    /** 'String[]' is an 'Object[]', an 'Object', a 'Cloneable' and a 'Serializable': the test of such a type is unconditional */
    private static boolean isArrayWhichIsATestedSuperType(String operand, String tested) {
        if (!operand.startsWith("[")) {
            return false;
        }
        if (!tested.startsWith("[")) {
            return isObjectOrArrayInterface(tested);
        }

        int operandDimensions = operand.lastIndexOf('[') + 1;
        int testedDimensions = tested.lastIndexOf('[') + 1;
        String operandElement = operand.substring(operandDimensions);
        String testedElement = tested.substring(testedDimensions);
        Loader loader = LOADER.get();

        if (operandDimensions > testedDimensions) {
            // 'String[][]' is an 'Object[]': its elements are arrays
            return isObjectOrArrayInterface(testedElement);
        }
        return operandDimensions == testedDimensions && (operandElement.equals(testedElement)
                || loader != null && operandElement.startsWith("L") && testedElement.startsWith("L") && ClassMetadata.isSubtype(loader, erasure(operandElement), erasure(testedElement)));
    }

    /** @return true if the variable of the slot is typed by a type variable ('T extends A & B'), as the local variable type table says */
    private static boolean isTypeVariable(Code code, int slot, int offset) {
        if (code.getLocalVariableTypeTable() == null) {
            return false;
        }
        for (LocalVariable variable : code.getLocalVariableTypeTable().getLocalVariableTypeTable()) {
            if (variable.getIndex() == slot && variable.getStartPC() <= offset && offset < variable.getStartPC() + variable.getLength()) {
                return variable.getSignature().replace("[", "").startsWith("T");
            }
        }
        return false;
    }

    /** @return true if the slot holds a parameter typed by a type variable, as the generic signature of the method says: it exists without a local variable table */
    private static boolean isGenericParameter(Method method, int slot) {
        if (ClassMetadata.genericSignature(method) == null) {
            return false;
        }

        List<String> generic = ClassMetadata.parameterSignatures(method);
        Type[] erased = Type.getArgumentTypes(method.getSignature());
        int index = method.isStatic() ? 0 : 1;

        if (generic.size() != erased.length) {
            // The signature omits synthetic parameters: the correspondence is unknown, the test stays
            return true;
        }
        for (int i = 0; i < erased.length; i++) {
            if (index == slot) {
                return generic.get(i).replace("[", "").startsWith("T");
            }
            index += erased[i].getSize();
        }
        return false;
    }

    private static boolean isObjectOrArrayInterface(String descriptor) {
        return "Ljava/lang/Object;".equals(descriptor) || "Ljava/lang/Cloneable;".equals(descriptor) || "Ljava/io/Serializable;".equals(descriptor);
    }

    /** @return the descriptor of the type of the variable which the test reads: the one of the local variable table, of the parameter; null if it is unknown */
    private static String operandDescriptor(Method method, int slot, int offset) {
        Code code = method.getCode();

        // The variable of 'dup; astore' disappears with the assignment: the test is of the value which survives, whose type is the one of the field or of the call
        if (temporaryOperandIndex(code.getCode(), offset) >= 0) {
            return typeOfTheTemporary(method, offset);
        }

        if (code.getLocalVariableTable() != null) {
            for (LocalVariable variable : code.getLocalVariableTable().getLocalVariableTable()) {
                if (variable.getIndex() == slot && variable.getStartPC() <= offset && offset < variable.getStartPC() + variable.getLength()) {
                    return variable.getSignature();
                }
            }
        }

        int index = method.isStatic() ? 0 : 1;

        for (Type type : Type.getArgumentTypes(method.getSignature())) {
            if (index == slot) {
                return type.getSignature();
            }
            index += type.getSize();
        }
        return null;
    }

    /** @return the descriptor of the value which 'dup; astore v; instanceof' keeps and tests, null if it is unknown */
    private static String typeOfTheTemporary(Method method, int offset) {
        Code code = method.getCode();

        if (!method.isStatic() && isThisKeptBy(code.getCode(), offset)) {
            // The Eclipse compiler keeps 'this' in a temporary too: its type is the one of the class
            return Optional.ofNullable(code.getLocalVariableTable()).map(table -> table.getLocalVariable(0, offset)).map(LocalVariable::getSignature).orElse(null);
        }
        String kept = typeOfTheValueKeptBy(code.getCode(), offset, method.getConstantPool());

        return kept != null ? kept : typeOfTheArrayElementKeptBy(method, offset);
    }

    /** @return true if the value which 'dup; astore v; instanceof' keeps is the one of the first slot, 'this' in an instance method */
    private static boolean isThisKeptBy(byte[] code, int instanceOfOffset) {
        Instruction producer = decoded(code).list().findHandle(instanceOfOffset).getPrev().getPrev().getPrev().getInstruction();

        return producer.getOpcode() == ALOAD_0;
    }

    /**
     * @return the descriptor of the type of the element which 'aload array; index; aaload; dup; astore v; instanceof' tests: the one of the elements of the array, as the local
     *         variable table says. Null if it is another value.
     */
    private static String typeOfTheArrayElementKeptBy(Method method, int instanceOfOffset) {
        // 'aload array; index; aaload; dup; astore v; instanceof': the instruction of the index is the one which comes between the load of the array and the load of the element
        InstructionHandle element = decoded(method.getCode().getCode()).list().findHandle(instanceOfOffset).getPrev().getPrev().getPrev();

        if (!(element.getInstruction() instanceof AALOAD)) {
            return null;
        }

        // (the index is one instruction, the load of a variable or a constant: any other instruction is the end of the code which computes the index, which may read
        // another array)
        InstructionHandle index = element.getPrev();

        if (!(index.getInstruction() instanceof ILOAD) && !(index.getInstruction() instanceof ConstantPushInstruction)) {
            return null;
        }

        InstructionHandle array = index.getPrev();

        if (array.getInstruction() instanceof FieldInstruction field) {
            // 'getfield array; index; aaload': the elements are the ones of the field, if it is declared without generics
            // (a captured variable has no signature: the field of a 'T[]' of a type variable is an array of its erasure, which omits the other bounds)
            String ofField = Optional.ofNullable(typeOfTheValueProducedBy(field, method.getConstantPool())).map(descriptor -> descriptor.substring(1)).orElse(null);

            if (ofField != null && isCapturedVariable(field, method.getConstantPool())
                    && !isSurelyNarrower(castDescriptor(method.getCode().getCode(), instanceOfOffset, method.getConstantPool()), ofField)) {
                return null;
            }
            return ofField;
        }
        if (!(array.getInstruction() instanceof ALOAD load)) {
            return null;
        }

        int slot = load.getIndex();

        // The elements of an array of a type variable ('T[] values', 'T extends A & B') are of the erasure of the variable: the other bounds are not the ones of the descriptor
        if (isTypeVariable(method.getCode(), slot, array.getPosition()) || isGenericParameter(method, slot)) {
            return null;
        }

        return Optional.ofNullable(operandDescriptor(method, slot, array.getPosition())).map(descriptor -> descriptor.substring(1)).orElse(null);
    }

    /**
     * @return the descriptor of the type of the value which 'getfield f; dup; astore v; instanceof' tests: the one of the field, of the result of the call, of the object which a
     *         constructor initializes. Null if it is another value, or a value which is declared with generics, whose type for the source is not the one of its descriptor
     *         ('list.get(0)' is a String for the source, an Object for the byte code).
     */
    private static String typeOfTheValueKeptBy(byte[] code, int instanceOfOffset, ConstantPool constants) {
        // 'producer; dup; astore v; instanceof'
        Instruction producer = decoded(code).list().findHandle(instanceOfOffset).getPrev().getPrev().getPrev().getInstruction();

        return typeOfTheValueProducedBy(producer, constants);
    }

    /**
     * @return true if the test of an element for the type cannot be unconditional, whatever the interfaces which bound it: an array of a primitive type,
     *         or a class which is known to extend the one of the element. A class missing from the loader leaves the others in doubt.
     */
    private static boolean isSurelyNarrower(String tested, String element) {
        // the descriptor of a primitive type is the only one without ';'
        if (!tested.endsWith(";")) {
            return true;
        }
        Loader loader = LOADER.get();

        return tested.startsWith("L") && element.startsWith("L") && !tested.equals(element) && ClassMetadata.isClass(loader, erasure(tested))
                && ClassMetadata.isSubtype(loader, erasure(tested), erasure(element));
    }

    /** @return true if the field is the copy which an anonymous or a local class makes of a variable which it captures ('val$name') */
    private static boolean isCapturedVariable(FieldInstruction field, ConstantPool constants) {
        return field.getFieldName(new org.apache.bcel.generic.ConstantPoolGen(constants)).startsWith("val$");
    }

    /** @return the descriptor of the type of the value which a field, a call or a constructor produces; null for another instruction or a value which is declared with generics */
    private static String typeOfTheValueProducedBy(Instruction producer, ConstantPool constants) {
        if (!(producer instanceof FieldInstruction) && !(producer instanceof InvokeInstruction)) {
            return null;
        }

        ConstantCP member = (ConstantCP) constants.getConstant(((CPInstruction) producer).getIndex());
        ConstantNameAndType nameAndType = (ConstantNameAndType) constants.getConstant(member.getNameAndTypeIndex());
        String owner = member.getClass(constants).replace('.', '/');
        String name = nameAndType.getName(constants);
        String descriptor = nameAndType.getSignature(constants);

        if ("<init>".equals(name)) {
            // the object which 'new' allocated
            return "L" + owner + ";";
        }
        if (!ClassMetadata.isDeclaredWithoutGenerics(LOADER.get(), owner, name, descriptor)) {
            return null;
        }
        return producer instanceof FieldInstruction ? descriptor : Type.getReturnType(descriptor).getSignature();
    }

    /**
     * 'List&lt;String&gt; l = (List&lt;String&gt;) o;' is an unchecked cast which stays: 'o instanceof List&lt;String&gt; l' is legal only when the
     * type of 'o' has the same type arguments and is a super type of the one of the test which has them too, as 'Collection&lt;String&gt; o' is.
     *
     * @param generics the entries of the local variable type table: the variables whose type has type arguments
     */
    private static boolean isUncheckedGeneric(int instanceOfOffset, InstanceOfPatternBinding binding, byte[] code, LocalVariable[] generics, ConstantPool constants) {
        String variableArguments = null;
        boolean variableIsTypeVariable = false;
        String operandArguments = null;
        String operandType = null;
        boolean field = isFieldOperand(code, instanceOfOffset);
        int operandIndex = field ? -1 : loadedIndex(code, binding.firstSkippedOffset());

        for (LocalVariable generic : generics) {
            if (generic.getIndex() == binding.storeIndex() && generic.getStartPC() == binding.storeEndOffset()) {
                variableArguments = typeArguments(generic.getSignature());
                variableIsTypeVariable = generic.getSignature().replace("[", "").startsWith("T");
            }
            if (generic.getIndex() == operandIndex && generic.getStartPC() <= instanceOfOffset && instanceOfOffset < generic.getStartPC() + generic.getLength()) {
                operandArguments = typeArguments(generic.getSignature());
                operandType = generic.getSignature();
            }
        }
        // 'Collection<?>' cannot be tested against 'List<String>': the arguments have to be the ones of the operand, and its type a super type
        // '(T) o' is unchecked too: a pattern cannot declare a type variable
        return variableIsTypeVariable || variableArguments != null && (field || !variableArguments.equals(operandArguments)
                || !isSubtype(castDescriptor(code, instanceOfOffset, constants), operandType));
    }

    /** @param tested the descriptor of the class of the test; @param signature the generic signature of the operand */
    private static boolean isSubtype(String tested, String signature) {
        Loader loader = LOADER.get();

        return loader != null && tested != null && ClassMetadata.isSubtypeWithSameTypeArguments(loader, erasure(tested), erasure(signature));
    }

    /** @return the internal name of the class of a descriptor or a generic signature of a class, of an array or not: 'Ljava/util/List&lt;TT;&gt;;' gives 'java/util/List' */
    private static String erasure(String signature) {
        // Only the leading '[' are dimensions: 'Ljava/util/Collection<[Ljava/lang/String;>;' has an array as type argument
        int dimensions = 0;

        while (signature.charAt(dimensions) == '[') {
            dimensions++;
        }

        if (dimensions == signature.length() - 1) {
            // a primitive type, or an array of it
            return signature.substring(dimensions);
        }

        int start = dimensions + 1;
        int end = signature.indexOf('<');

        return signature.substring(start, end < 0 ? signature.length() - 1 : end);
    }

    /** @return the type arguments of a generic signature, 'Ljava/util/List&lt;Ljava/lang/String;&gt;;' gives '&lt;Ljava/lang/String;&gt;' */
    private static String typeArguments(String signature) {
        int start = signature.indexOf('<');

        return start < 0 ? null : signature.substring(start, signature.lastIndexOf('>') + 1);
    }

    /**
     * @param parameterSlots number of slots of 'this' and of the parameters: they are no variable which a pattern declares
     * @param variables the local variable table, null when the class has no debug information: a pattern declares a variable whose scope starts at its 'astore'
     * @param constants the constants of the class, null to ignore the type of the variable: the variable is declared with the type of the pattern
     * @return the bindings, by the offset of their 'instanceof'
     */
    public static Map<Integer, InstanceOfPatternBinding> find(byte[] code, int parameterSlots, LocalVariableTable variables, ConstantPool constants) {
        return find(code, parameterSlots, variables, constants, new CodeException[0]);
    }

    /** @param handlers the exception table of the code: a handler which reads the variable declares it before the test */
    public static Map<Integer, InstanceOfPatternBinding> find(byte[] code, int parameterSlots, LocalVariableTable variables, ConstantPool constants, CodeException[] handlers) {
        Map<Integer, InstanceOfPatternBinding> bindings = new HashMap<>();
        boolean[] starts = instructionStarts(code);

        for (int p = 1; p + 6 < code.length; p++) {
            if (starts[p] && (code[p] & 255) == INSTANCEOF && starts[p + 3] && (code[p + 3] & 255) == IFEQ) {
                InstanceOfPatternBinding binding = match(code, starts, p);

                if (binding != null && !hasAlternateEntry(code, starts, p + 3, binding.firstSkippedOffset()) && declaresNewVariable(binding, parameterSlots, variables, castDescriptor(code, p, constants))
                        && (temporaryOperandIndex(code, p) < 0 || isKeptOnlyForThePattern(code, p, binding, parameterSlots, handlers))) {
                    bindings.put(p, binding);
                }
            }
        }
        // The variable which the failed test reads is declared before it
        bindings.entrySet().removeIf(entry -> isReadAfterTheFailedTest(entry.getKey(), entry.getValue(), code, starts, handlers));

        // The variable of a pattern is declared by the test: a variable which the code assigns elsewhere is declared before it
        Map<Integer, InstanceOfPatternBinding> candidates = new HashMap<>(bindings);

        if (variables != null) {
            bindings.values().removeIf(binding -> isAssignedElsewhere(binding, candidates.values(), code, starts, variables));
        } else {
            // Without the table, the slot of the variable is the only evidence
            bindings.entrySet().removeIf(entry -> isStoredInTheOtherBranch(entry.getKey(), entry.getValue(), code, starts));

            // The stores which follow the failed branch are none of the pattern: a variable which the code assigns after the test is one variable
            Map<Integer, InstanceOfPatternBinding> patternStores = new HashMap<>(bindings);

            bindings.entrySet().removeIf(entry -> isAssignedAfterTheFailedBranch(entry.getKey(), entry.getValue(), patternStores.values(), code, starts));

            // The store of a rejected candidate is the assignment of the variable now: the candidates which remain are the only stores of patterns
            Map<Integer, InstanceOfPatternBinding> remaining = new HashMap<>(bindings);

            bindings.entrySet().removeIf(entry -> isUsedBeforeTheTest(entry.getKey(), entry.getValue(), remaining.values(), code, starts));
        }
        return bindings;
    }

    /**
     * 'String s; if (o instanceof String) { s = (String) o; } else { s = "fallback"; } return s;': the range of 's' starts after the store of
     * the first branch, as the one of a pattern does, and another range of the same name starts after a store which is none of a pattern.
     */
    private static boolean isAssignedElsewhere(InstanceOfPatternBinding binding, Iterable<InstanceOfPatternBinding> candidates, byte[] code, boolean[] starts,
            LocalVariableTable variables) {
        LocalVariable declared = null;

        for (LocalVariable variable : variables.getLocalVariableTable()) {
            if (variable.getIndex() == binding.storeIndex() && variable.getStartPC() == binding.storeEndOffset()) {
                declared = variable;
            }
        }
        if (declared == null) {
            return false;
        }
        for (LocalVariable other : variables.getLocalVariableTable()) {
            if (other != declared && other.getIndex() == declared.getIndex() && other.getName().equals(declared.getName())
                    && (isEndOfAnotherStore(other.getStartPC(), declared.getIndex(), candidates, code, starts)
                    || !isEndOfPatternStore(other.getStartPC(), declared.getIndex(), candidates) && isLoaded(code, starts, other)
                    && isDeclaredByAnotherPattern(binding, declared, candidates, variables))) {
                return true;
            }
        }
        for (int p = 0; p < code.length; p++) {
            if (starts[p] && p != binding.storeOffset() && storedIndex(code, p) == binding.storeIndex()
                    && declared.getStartPC() <= p && p < declared.getStartPC() + declared.getLength()) {
                return true;
            }
        }
        return false;
    }

    /** The variable of 'if (a instanceof T) { s = (T) a; } else if (b instanceof T) { s = (T) b; }' is declared by two tests, no one of which declares it */
    private static boolean isDeclaredByAnotherPattern(InstanceOfPatternBinding binding, LocalVariable declared, Iterable<InstanceOfPatternBinding> candidates,
            LocalVariableTable variables) {
        for (InstanceOfPatternBinding candidate : candidates) {
            if (candidate != binding && candidate.storeIndex() == declared.getIndex()) {
                for (LocalVariable variable : variables.getLocalVariableTable()) {
                    if (variable.getIndex() == declared.getIndex() && variable.getStartPC() == candidate.storeEndOffset() && variable.getName().equals(declared.getName())) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * 'String s = "fallback"; if (o instanceof String) { s = (String) o; } return s;': a way which the failed test can follow reads the slot before it
     * stores it: the variable has a value on the way where the test failed, so the test does not declare it.
     */
    private static boolean isReadAfterTheFailedTest(int instanceOfOffset, InstanceOfPatternBinding binding, byte[] code, boolean[] starts, CodeException[] handlers) {
        if (!starts[instanceOfOffset + 3]) {
            return false;
        }

        InstructionList list = new InstructionList(code);
        int ifOffset = instanceOfOffset + 3;
        InstructionHandle start = list.findHandle(ifOffset + (short) ((code[ifOffset + 1] & 255) << 8 | code[ifOffset + 2] & 255));
        Deque<InstructionHandle> todo = new ArrayDeque<>();
        Set<Integer> visited = new HashSet<>();

        todo.add(start == null ? list.getEnd() : start);
        // A handler of the exceptions of the code which contains the test reads the variable too
        todo.addAll(handlersAt(list, handlers, instanceOfOffset));
        while (!todo.isEmpty()) {
            InstructionHandle handle = todo.remove();

            if (visited.add(handle.getPosition())) {
                if (handle.getInstruction() instanceof ALOAD load && load.getIndex() == binding.storeIndex()) {
                    return true;
                }
                todo.addAll(successorsUntilStore(handle, binding.storeIndex(), list, handlers));
            }
        }
        return false;
    }

    private static List<InstructionHandle> handlersAt(InstructionList list, CodeException[] handlers, int offset) {
        List<InstructionHandle> found = new ArrayList<>();

        for (CodeException exception : handlers) {
            if (exception.getStartPC() <= offset && offset < exception.getEndPC()) {
                found.add(list.findHandle(exception.getHandlerPC()));
            }
        }
        return found;
    }

    /** @return the instructions which can follow the one, none when it stores the slot (the variable has another value from there) or ends the way */
    private static List<InstructionHandle> successorsUntilStore(InstructionHandle handle, int slot, InstructionList list, CodeException[] handlers) {
        Instruction instruction = handle.getInstruction();
        List<InstructionHandle> successors = new ArrayList<>();

        if (instruction instanceof ASTORE store && store.getIndex() == slot) {
            return successors;
        }
        if (instruction instanceof BranchInstruction branch) {
            successors.add(branch.getTarget());
            if (branch instanceof Select select) {
                successors.addAll(Arrays.asList(select.getTargets()));
            }
        }
        if ((!(instruction instanceof GotoInstruction) && !(instruction instanceof ReturnInstruction) && !(instruction instanceof ATHROW)
                && !(instruction instanceof Select))) {
            successors.add(handle.getNext());
        }
        successors.addAll(handlersAt(list, handlers, handle.getPosition()));
        successors.removeIf(Objects::isNull);
        return successors;
    }

    /**
     * 'String s = sideEffect(); if (o instanceof String) { s = (String) o; ... }': without the local variable table the stores to the slot are the ones of one
     * variable, which is declared by the first of them: a store which is no binding and comes before the test declares it, read or not (a pattern would
     * leave its initializer before its own scope).
     */
    private static boolean isUsedBeforeTheTest(int instanceOfOffset, InstanceOfPatternBinding binding, Iterable<InstanceOfPatternBinding> candidates, byte[] code,
            boolean[] starts) {
        for (int p = 0; p < instanceOfOffset; p++) {
            if (starts[p] && storedIndex(code, p) == binding.storeIndex() && !isStoreOfBinding(p, candidates)) {
                return true;
            }
        }
        return false;
    }

    /** @return true if a store of the slot, which is none of a pattern, follows the target of the failed test: the variable of the pattern cannot be told from the one which the code assigns there */
    private static boolean isAssignedAfterTheFailedBranch(int instanceOfOffset, InstanceOfPatternBinding binding, Iterable<InstanceOfPatternBinding> candidates, byte[] code,
            boolean[] starts) {
        int ifOffset = instanceOfOffset + 3;
        int elseOffset = ifOffset + (short) ((code[ifOffset + 1] & 255) << 8 | code[ifOffset + 2] & 255);

        for (int p = Math.max(elseOffset, binding.storeEndOffset()); p < code.length; p++) {
            if (starts[p] && storedIndex(code, p) == binding.storeIndex() && !isStoreOfBinding(p, candidates)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isStoreOfBinding(int offset, Iterable<InstanceOfPatternBinding> candidates) {
        for (InstanceOfPatternBinding candidate : candidates) {
            if (candidate.storeOffset() == offset) {
                return true;
            }
        }
        return false;
    }

    /**
     * 'if (o instanceof String) { s = (String) o; ... } else { s = "fallback"; } return s;': the failed test goes to the other branch, which the
     * successful branch ends by a jump over, and the other branch stores the slot too. A store after the join is the one of another variable
     * which reuses the slot.
     */
    private static boolean isStoredInTheOtherBranch(int instanceOfOffset, InstanceOfPatternBinding binding, byte[] code, boolean[] starts) {
        int ifOffset = instanceOfOffset + 3;
        int elseOffset = ifOffset + (short) ((code[ifOffset + 1] & 255) << 8 | code[ifOffset + 2] & 255);
        int jump = elseOffset - 3;

        if (jump < binding.storeEndOffset() || jump + 2 >= code.length || !starts[jump] || (code[jump] & 255) != Const.GOTO) {
            return false;
        }

        int joinOffset = jump + (short) ((code[jump + 1] & 255) << 8 | code[jump + 2] & 255);

        for (int p = elseOffset; p < joinOffset && p < code.length; p++) {
            if (starts[p] && storedIndex(code, p) == binding.storeIndex()) {
                return true;
            }
        }
        return false;
    }

    private static boolean isEndOfPatternStore(int offset, int index, Iterable<InstanceOfPatternBinding> candidates) {
        for (InstanceOfPatternBinding candidate : candidates) {
            if (candidate.storeIndex() == index && candidate.storeEndOffset() == offset) {
                return true;
            }
        }
        return false;
    }

    /** @return true if the variable is read in its range: a range which no pattern starts is the one of a variable which the code declares elsewhere */
    private static boolean isLoaded(byte[] code, boolean[] starts, LocalVariable variable) {
        for (int p = variable.getStartPC(); p < variable.getStartPC() + variable.getLength() && p < code.length; p++) {
            if (starts[p] && loadedIndex(code, p) == variable.getIndex()) {
                return true;
            }
        }
        return false;
    }

    /** @return true if an 'astore' of the variable ends at the offset and is no store of a pattern */
    private static boolean isEndOfAnotherStore(int offset, int index, Iterable<InstanceOfPatternBinding> candidates, byte[] code, boolean[] starts) {
        if (isEndOfPatternStore(offset, index, candidates)) {
            return false;
        }
        for (int length = 1; length <= 2; length++) {
            int store = offset - length;

            if (store >= 0 && starts[store] && storedIndex(code, store) == index && (code[store] & 255) == ASTORE == (length == 2)) {
                return true;
            }
        }
        return false;
    }

    /** @return the index of the local variable which is stored by the instruction at 'offset', -1 if it is no 'astore' */
    private static int storedIndex(byte[] code, int offset) {
        int opcode = code[offset] & 255;

        if (opcode >= ASTORE_0 && opcode <= ASTORE_3) {
            return opcode - ASTORE_0;
        }
        return opcode == ASTORE && offset + 1 < code.length ? code[offset + 1] & 255 : -1;
    }

    /** @return the descriptor of the class of the 'instanceof' at 'p', null when the constants are not known */
    private static String castDescriptor(byte[] code, int p, ConstantPool constants) {
        if (constants == null) {
            return null;
        }

        String name = constants.getConstantString((code[p + 1] & 255) << 8 | code[p + 2] & 255, Const.CONSTANT_Class);

        return name.startsWith("[") ? name : "L" + name + ";";
    }

    private static int parameterSlots(Method method) {
        int slots = method.isStatic() ? 0 : 1;

        for (Type type : Type.getArgumentTypes(method.getSignature())) {
            slots += type.getSize();
        }
        return slots;
    }

    /** The offsets where an instruction starts: a byte which looks like an opcode may be the operand of another instruction */
    private static boolean[] instructionStarts(byte[] code) {
        boolean[] starts = new boolean[code.length + 1];

        try {
            for (int position : new InstructionList(code).getInstructionPositions()) {
                starts[position] = true;
            }
        } catch (ClassGenException e) {
            // The byte code cannot be decoded: no instruction is trusted
            return new boolean[code.length + 1];
        }
        return starts;
    }

    /** An assignment to a parameter or to a variable which exists already ('if (o instanceof String) s = (String) o;') is no pattern */
    private static boolean declaresNewVariable(InstanceOfPatternBinding binding, int parameterSlots, LocalVariableTable variables, String patternDescriptor) {
        if (binding.storeIndex() < parameterSlots) {
            return false;
        }
        if (variables == null) {
            return true;
        }
        for (LocalVariable variable : variables.getLocalVariableTable()) {
            if (variable.getIndex() == binding.storeIndex()) {
                if (variable.getStartPC() == binding.storeEndOffset()) {
                    // 'Object s = (String) o;' declares a variable which is not the one of the pattern 'o instanceof String s'
                    return patternDescriptor == null || patternDescriptor.equals(variable.getSignature());
                }
                if (variable.getStartPC() <= binding.storeOffset() && binding.storeOffset() < variable.getStartPC() + variable.getLength()) {
                    // The variable exists before the store: it is assigned, not declared
                    return false;
                }
            }
        }
        // No variable is named by the store: the compiler's own temporary, for example the one of a record pattern
        return true;
    }

    /** @return the offsets of the instructions which only bind the variable, with their lengths */
    public Map<Integer, Integer> skippedInstructions(byte[] code) {
        Map<Integer, Integer> lengths = new HashMap<>();
        int offset = firstSkippedOffset;
        int end = offset + skippedLength;

        while (offset < end) {
            int opcode = code[offset] & 255;
            int length = instructionLength(opcode);
            lengths.put(offset, length);
            offset += length;
        }
        return lengths;
    }

    private static int instructionLength(int opcode) {
        if (opcode == CHECKCAST || opcode == GETFIELD || opcode == GETSTATIC) {
            return 3;
        }
        return opcode == ALOAD || opcode == ASTORE ? 2 : 1;
    }

    /**
     * 'if (a instanceof String || b instanceof String) { String s = (String) b; ... }': the success of the first test jumps to the cast too, so the binding is no consequence
     * of the second test. A binding is entered by its own test only: no other branch has the cast as target.
     *
     * @param testJump the offset of the branch of the test, which skips the binding
     * @param target the offset of the first instruction of the cast
     */
    private static boolean hasAlternateEntry(byte[] code, boolean[] starts, int testJump, int target) {
        for (int p = 0; p < code.length; p++) {
            if (starts[p] && p != testJump && branchTargets(code, p).anyMatch(destination -> destination == target)) {
                return true;
            }
        }
        return false;
    }

    /** @return the offsets which the instruction at p may jump to: none for an instruction which does not branch */
    private static java.util.stream.IntStream branchTargets(byte[] code, int p) {
        int opcode = code[p] & 255;

        if (opcode >= IFEQ && opcode <= JSR || opcode == IFNULL || opcode == IFNONNULL) {
            return java.util.stream.IntStream.of(p + (short) ((code[p + 1] & 255) << 8 | code[p + 2] & 255));
        }
        if (opcode == GOTO_W || opcode == JSR_W) {
            return java.util.stream.IntStream.of(p + readInt(code, p + 1));
        }
        if (opcode == TABLESWITCH) {
            int operands = (p + 4) & ~3;
            int count = readInt(code, operands + 8) - readInt(code, operands + 4) + 1;

            return java.util.stream.IntStream.concat(java.util.stream.IntStream.of(p + readInt(code, operands)),
                    java.util.stream.IntStream.range(0, count).map(i -> p + readInt(code, operands + 12 + 4 * i)));
        }
        if (opcode == LOOKUPSWITCH) {
            int operands = (p + 4) & ~3;
            int pairs = readInt(code, operands + 4);

            return java.util.stream.IntStream.concat(java.util.stream.IntStream.of(p + readInt(code, operands)),
                    java.util.stream.IntStream.range(0, pairs).map(i -> p + readInt(code, operands + 12 + 8 * i)));
        }
        return java.util.stream.IntStream.empty();
    }

    private static int readInt(byte[] code, int offset) {
        return (code[offset] & 255) << 24 | (code[offset + 1] & 255) << 16 | (code[offset + 2] & 255) << 8 | code[offset + 3] & 255;
    }

    private static InstanceOfPatternBinding match(byte[] code, boolean[] starts, int instanceOfOffset) {
        // The operand of 'instanceof' is a local variable
        int operandIndex = operandIndex(code, starts, instanceOfOffset);
        int offset = instanceOfOffset + 6;
        int loadLength;

        if (operandIndex < 0) {
            // or a field, which the binding reads again
            loadLength = fieldOperandLength(code, starts, instanceOfOffset);
            if (loadLength < 0 || offset + loadLength + 3 >= code.length || !isSameCode(code, instanceOfOffset - loadLength, offset, loadLength)) {
                return null;
            }
        } else {
            loadLength = (code[offset] & 255) == ALOAD ? 2 : 1;
            if (loadedIndex(code, offset) != operandIndex || offset + loadLength + 3 >= code.length) {
                return null;
            }
        }

        int checkcastOffset = offset + loadLength;
        if ((code[checkcastOffset] & 255) != CHECKCAST
                || code[checkcastOffset + 1] != code[instanceOfOffset + 1] || code[checkcastOffset + 2] != code[instanceOfOffset + 2]) {
            return null;
        }

        int storeOffset = checkcastOffset + 3;
        int opcode = code[storeOffset] & 255;
        int storeIndex;
        int storeLength;
        if (opcode == ASTORE) {
            storeIndex = code[storeOffset + 1] & 255;
            storeLength = 2;
        } else if (opcode >= ASTORE_0 && opcode <= ASTORE_3) {
            storeIndex = opcode - ASTORE_0;
            storeLength = 1;
        } else {
            return null;
        }
        // The failed test jumps over the binding: otherwise the cast and the store are no part of the test
        int target = instanceOfOffset + 3 + (short) ((code[instanceOfOffset + 4] & 255) << 8 | code[instanceOfOffset + 5] & 255);

        if (target < storeOffset + storeLength) {
            return null;
        }
        return new InstanceOfPatternBinding(storeIndex, storeOffset, storeOffset + storeLength, offset, loadLength + 3 + storeLength);
    }

    /**
     * @return the length of the instructions which read a field before 'instanceof' ('aload v; getfield f' or 'getstatic f'): the Eclipse compiler reads it again to bind the
     *         variable of the pattern, instead of keeping the value; -1 if the operand is not a field
     */
    private static int fieldOperandLength(byte[] code, boolean[] starts, int instanceOfOffset) {
        int field = instanceOfOffset - 3;

        if (field < 1 || !starts[field]) {
            return -1;
        }
        if ((code[field] & 255) == GETSTATIC) {
            return 3;
        }
        if ((code[field] & 255) != GETFIELD) {
            return -1;
        }
        return starts[field - 1] && loadedIndex(code, field - 1) >= 0 && (code[field - 1] & 255) != ALOAD ? 4
                : field >= 2 && starts[field - 2] && (code[field - 2] & 255) == ALOAD ? 5 : -1;
    }

    private static boolean isSameCode(byte[] code, int first, int second, int length) {
        for (int i = 0; i < length; i++) {
            if (code[first + i] != code[second + i]) {
                return false;
            }
        }
        return true;
    }

    /** @return the descriptor of the field which the instruction before 'instanceof' reads, null if it is declared with generics */
    private static String typeOfTheField(byte[] code, int instanceOfOffset, ConstantPool constants) {
        return typeOfTheValueProducedBy(decoded(code).list().findHandle(instanceOfOffset).getPrev().getInstruction(), constants);
    }

    /** @return true if the operand of the 'instanceof' is a field which is read by the instruction before it, and no temporary of the compiler */
    private static boolean isFieldOperand(byte[] code, int instanceOfOffset) {
        int field = instanceOfOffset - 3;

        return field >= 0 && ((code[field] & 255) == GETFIELD || (code[field] & 255) == GETSTATIC) && operandIndexIsNone(code, instanceOfOffset);
    }

    private static boolean operandIndexIsNone(byte[] code, int instanceOfOffset) {
        int previous = instanceOfOffset - 1;
        int opcode = code[previous] & 255;

        return !(opcode >= ALOAD_0 && opcode <= ALOAD_3) && !(previous >= 1 && (code[previous - 1] & 255) == ALOAD) && temporaryOperandIndex(code, instanceOfOffset) < 0;
    }

    /** @return the index of the local variable which is loaded by the instruction which precedes 'instanceof', -1 if it is no load */
    private static int operandIndex(byte[] code, boolean[] starts, int instanceOfOffset) {
        int previous = instanceOfOffset - 1;
        int opcode = code[previous] & 255;

        if (starts[previous] && opcode >= ALOAD_0 && opcode <= ALOAD_3) {
            return opcode - ALOAD_0;
        }
        int index = previous >= 1 && starts[previous - 1] && (code[previous - 1] & 255) == ALOAD ? opcode : -1;

        return index >= 0 ? index : temporaryOperandIndex(code, instanceOfOffset);
    }

    /**
     * @return the index of the variable which the Eclipse compiler keeps the tested value in: 'this.f instanceof T t' is 'getfield f; dup; astore v; instanceof T; ifeq L;
     *         aload v; checkcast T; astore t'; -1 if the instructions which precede 'instanceof' do not store a duplicate
     */
    private static int temporaryOperandIndex(byte[] code, int instanceOfOffset) {
        InstructionHandle store = decoded(code).list().findHandle(instanceOfOffset).getPrev();

        return store != null && store.getInstruction() instanceof ASTORE astore && store.getPrev() != null && store.getPrev().getInstruction() instanceof DUP ? astore.getIndex() : -1;
    }

    /**
     * 'dup; astore v' keeps the tested value in a variable of the source too ('(x = field) instanceof String s' with a use of 'x' before or after): the variable is a
     * temporary of the compiler only when it is no parameter, nothing else than the temporaries of the compiler uses its slot before the test, and no way which
     * the test can follow reads it, until it is stored again, but the load which binds the pattern.
     */
    private static boolean isKeptOnlyForThePattern(byte[] code, int instanceOfOffset, InstanceOfPatternBinding binding, int parameterSlots, CodeException[] handlers) {
        int slot = temporaryOperandIndex(code, instanceOfOffset);

        if (slot < parameterSlots) {
            return false;
        }
        for (InstructionHandle use : decoded(code).usesBySlot().get(slot)) {
            if (use.getPosition() < instanceOfOffset && !isUseOfATemporary(use)) {
                return false;
            }
        }

        InstructionList list = decoded(code).list();
        Deque<InstructionHandle> todo = new ArrayDeque<>();
        Set<Integer> visited = new HashSet<>();

        todo.add(list.findHandle(instanceOfOffset));
        while (!todo.isEmpty()) {
            InstructionHandle handle = todo.remove();

            if (visited.add(handle.getPosition())) {
                if (handle.getInstruction() instanceof ALOAD load && load.getIndex() == slot && handle.getPosition() != binding.firstSkippedOffset()) {
                    return false;
                }
                todo.addAll(successorsUntilStore(handle, slot, list, handlers));
            }
        }
        return true;
    }

    /** The store 'dup; astore v; instanceof' and the load 'aload v; checkcast' are the ones of the pattern of a temporary of the compiler */
    private static boolean isUseOfATemporary(InstructionHandle use) {
        if (use.getInstruction() instanceof ASTORE) {
            return use.getPrev() != null && use.getPrev().getInstruction() instanceof DUP && use.getNext().getInstruction() instanceof INSTANCEOF;
        }
        return use.getNext().getInstruction() instanceof CHECKCAST;
    }

    /** The instructions of a method, and its loads and stores of the references by slot: the tests of the method share them */
    private static final class Decoded {
        private final byte[] code;
        private final InstructionList list;
        private final Map<Integer, List<InstructionHandle>> usesBySlot;

        private Decoded(byte[] code, InstructionList list, Map<Integer, List<InstructionHandle>> usesBySlot) {
            this.code = code;
            this.list = list;
            this.usesBySlot = usesBySlot;
        }

        private InstructionList list() {
            return list;
        }

        private Map<Integer, List<InstructionHandle>> usesBySlot() {
            return usesBySlot;
        }
    }

    private static final ThreadLocal<Decoded> DECODED = new ThreadLocal<>();

    private static Decoded decoded(byte[] code) {
        Decoded decoded = DECODED.get();

        if (decoded == null || decoded.code != code) {
            InstructionList list = new InstructionList(code);
            Map<Integer, List<InstructionHandle>> usesBySlot = new HashMap<>();

            for (InstructionHandle handle : list.getInstructionHandles()) {
                if (handle.getInstruction() instanceof ALOAD load) {
                    usesBySlot.computeIfAbsent(load.getIndex(), slot -> new ArrayList<>()).add(handle);
                } else if (handle.getInstruction() instanceof ASTORE store) {
                    usesBySlot.computeIfAbsent(store.getIndex(), slot -> new ArrayList<>()).add(handle);
                }
            }
            decoded = new Decoded(code, list, usesBySlot);
            DECODED.set(decoded);
        }
        return decoded;
    }

    /** @return the index of the local variable which is loaded by the instruction at 'offset', -1 if it is no load */
    private static int loadedIndex(byte[] code, int offset) {
        int opcode = code[offset] & 255;

        if (opcode >= ALOAD_0 && opcode <= ALOAD_3) {
            return opcode - ALOAD_0;
        }
        return opcode == ALOAD && offset + 1 < code.length ? code[offset + 1] & 255 : -1;
    }
}
