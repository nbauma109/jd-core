/*
 * Copyright (c) 2008, 2019 Emmanuel Dupuy.
 * This project is distributed under the GPLv3 license.
 * This is a Copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */

package org.jd.core.v1.service.converter.classfiletojavasyntax.util;

import org.apache.bcel.Const;
import org.apache.bcel.classfile.Code;
import org.apache.bcel.classfile.ConstantCP;
import org.apache.bcel.classfile.ConstantNameAndType;
import org.apache.bcel.classfile.ConstantPool;
import org.apache.bcel.classfile.Method;
import org.apache.bcel.generic.BranchInstruction;
import org.apache.bcel.generic.GotoInstruction;
import org.apache.bcel.generic.IfInstruction;
import org.apache.bcel.generic.IndexedInstruction;
import org.apache.bcel.generic.Instruction;
import org.apache.bcel.generic.InstructionFactory;
import org.apache.bcel.generic.MULTIANEWARRAY;
import org.apache.bcel.generic.Type;
import org.apache.bcel.util.ByteSequence;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock;

import java.io.IOException;
import java.io.UncheckedIOException;

import static org.apache.bcel.Const.*;

public final class ByteCodeUtil {

    private ByteCodeUtil() {
    }

    /** @return the instruction which starts at the offset, decoded by BCEL: a 'wide' one is the instruction which it widens */
    public static Instruction readInstruction(final byte[] code, final int offset) {
        try (ByteSequence sequence = new ByteSequence(code)) {
            // The padding of a switch depends on the offset in the method: the sequence starts with the first byte of the code
            sequence.skipBytes(offset);
            return Instruction.readInstruction(sequence);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** @return the index of the local variable or of the constant which is the operand of the instruction at the offset */
    public static int operandIndex(final byte[] code, final int offset) {
        return operandIndex(readInstruction(code, offset));
    }

    /** @return the index of the local variable or of the constant which is the operand of the instruction */
    static int operandIndex(final Instruction instruction) {
        return ((IndexedInstruction) instruction).getIndex();
    }

    /** @return the offset where the branch at the offset jumps to, the default one for a switch */
    public static int jumpTarget(final byte[] code, final int offset) {
        return offset + ((BranchInstruction) readInstruction(code, offset)).getIndex();
    }

    public static boolean isStoreOpcode(int opcode) {
        return switch (opcode) {
            case Const.ISTORE, Const.ISTORE_0, Const.ISTORE_1, Const.ISTORE_2, Const.ISTORE_3, Const.LSTORE,
                    Const.LSTORE_0, Const.LSTORE_1, Const.LSTORE_2, Const.LSTORE_3, Const.FSTORE,
                    Const.FSTORE_0, Const.FSTORE_1, Const.FSTORE_2, Const.FSTORE_3, Const.DSTORE,
                    Const.DSTORE_0, Const.DSTORE_1, Const.DSTORE_2, Const.DSTORE_3, Const.ASTORE,
                    Const.ASTORE_0, Const.ASTORE_1, Const.ASTORE_2, Const.ASTORE_3 ->
                true;
            default -> false;
        };
    }

    public static boolean isReturnOpcode(int opcode) {
        return switch (opcode) {
            case Const.IRETURN, Const.LRETURN, Const.FRETURN, Const.DRETURN, Const.ARETURN -> true;
            default -> false;
        };
    }

    public static boolean isSwitchExpressionJoinOpcode(int opcode) {
        return isStoreOpcode(opcode) || isReturnOpcode(opcode);
    }

    public static boolean isSwitchExpressionJoin(BasicBlock basicBlock) {
        if (basicBlock == null || basicBlock == BasicBlock.END || basicBlock == BasicBlock.SWITCH_BREAK) {
            return false;
        }
        if (basicBlock.getControlFlowGraph() == null) {
            return false;
        }
        // A 'try' and a loop start with an empty operand stack: they follow a 'switch' statement (the instructions of their handlers, which take the
        // exception off the stack, are no consumers of the value of a 'switch')
        if (basicBlock.matchType(BasicBlock.TYPE_LOOP | BasicBlock.TYPE_TRY | BasicBlock.TYPE_TRY_JSR | BasicBlock.TYPE_TRY_ECLIPSE | BasicBlock.TYPE_TRY_DECLARATION)) {
            return false;
        }

        final byte[] code = basicBlock.getControlFlowGraph().getMethod().getCode().getCode();
        final int fromOffset = basicBlock.getFromOffset();

        if (fromOffset < 0 || fromOffset >= code.length) {
            return false;
        }

        // A 'wide' instruction is decoded as the instruction which it widens
        final int opcode = readInstruction(code, fromOffset).getOpcode();

        // The value of the switch is consumed by the join, for example it is the argument of a call
        return isSwitchExpressionJoinOpcode(opcode) || getMinDepth(basicBlock) < 0;
    }

    public static int searchNextOpcode(final BasicBlock basicBlock, final int maxOffset) {
        final byte[] code = basicBlock.getControlFlowGraph().getMethod().getCode().getCode();
        int offset = basicBlock.getFromOffset();
        int toOffset = basicBlock.getToOffset();

        if (toOffset > maxOffset) {
            toOffset = maxOffset;
        }

        for (; offset<toOffset; offset++) {
            offset = computeNextOffset(code, offset);
        }

        if (offset <= maxOffset) {
            return code[offset] & 255;
        }
        return 0;
    }

    public static int getLastOpcode(final BasicBlock basicBlock) {
        final int lastOffset = getLastInstructionOffset(basicBlock);

        if (lastOffset < 0) {
            return 0;
        }

        return basicBlock.getControlFlowGraph().getMethod().getCode().getCode()[lastOffset] & 255;
    }

    public static int getLastInstructionOffset(final BasicBlock basicBlock) {
        final byte[] code = basicBlock.getControlFlowGraph().getMethod().getCode().getCode();
        int offset = basicBlock.getFromOffset();
        final int toOffset = basicBlock.getToOffset();

        if (offset >= toOffset) {
            return -1;
        }

        int lastOffset = offset;

        for (; offset<toOffset; offset++) {
            lastOffset = offset;

            offset = computeNextOffset(code, offset);
        }

        return lastOffset;
    }

    public static void invertLastOpCode(final BasicBlock basicBlock) {
        final byte[] code = basicBlock.getControlFlowGraph().getMethod().getCode().getCode();
        int offset = basicBlock.getFromOffset();
        final int toOffset = basicBlock.getToOffset();

        if (offset >= toOffset) {
            return;
        }

        int lastOffset = offset;

        for (; offset<toOffset; offset++) {
            lastOffset = offset;

            offset = computeNextOffset(code, offset);
        }

        code[lastOffset] = (byte) getOppositeOpCode(code[lastOffset] & 255);
        final int delta = basicBlock.getBranch().getFromOffset() - lastOffset;
        // Big Endian
        code[lastOffset+1] = (byte) ((delta >> 8) & 0xFF);
        code[lastOffset+2] = (byte) (delta & 0xFF);
    }

    static int getOppositeOpCode(final int opCode) {
        if (InstructionFactory.createBranchInstruction((short) opCode, null) instanceof IfInstruction condition) {
            return condition.negate().getOpcode();
        }
        throw new IllegalArgumentException("Unexpected opCode " + Const.getOpcodeName(opCode));
    }

    /** @return the offset of the last byte of the instruction, or of the byte before its target for a forward 'goto' or condition */
    static int computeNextOffset(final byte[] code, final int offset) {
        final Instruction instruction = readInstruction(code, offset);

        if (instruction instanceof GotoInstruction || instruction instanceof IfInstruction) {
            final int delta = ((BranchInstruction) instruction).getIndex();

            if (delta > 0) {
                // The instructions which the branch jumps over are not read
                return offset + delta - 1;
            }
        }
        return offset + instruction.getLength() - 1;
    }

    public static int evalStackDepth(final BasicBlock bb) {
        final Method method = bb.getControlFlowGraph().getMethod();
        final ConstantPool constants = method.getConstantPool();
        final Code attributeCode = method.getCode();
        final byte[] code = attributeCode.getCode();
        return evalStackDepth(constants, code, bb);
    }

    public static int evalStackDepth(final ConstantPool constants, final byte[] code, final BasicBlock bb) {
        ConstantCP constantMemberRef;
        ConstantNameAndType constantNameAndType;
        String descriptor;
        int depth = 0;
        boolean previousWide = false;

        for (int offset=bb.getFromOffset(), toOffset=bb.getToOffset(); offset<toOffset; offset++) {
            final Instruction instruction = readInstruction(code, offset);
            // A 'wide' instruction is decoded as the instruction which it widens
            final int opcode = instruction.getOpcode();
            boolean wide = isWideResult(opcode);

            switch (opcode) {
                case ACONST_NULL,
                     ICONST_M1, ICONST_0, ICONST_1, ICONST_2, ICONST_3, ICONST_4, ICONST_5,
                     LCONST_0, LCONST_1, FCONST_0, FCONST_1, FCONST_2, DCONST_0, DCONST_1,
                     ILOAD_0, ILOAD_1, ILOAD_2, ILOAD_3,
                     LLOAD_0, LLOAD_1, LLOAD_2, LLOAD_3,
                     FLOAD_0, FLOAD_1, FLOAD_2, FLOAD_3,
                     DLOAD_0, DLOAD_1, DLOAD_2, DLOAD_3,
                     ALOAD_0, ALOAD_1, ALOAD_2, ALOAD_3,
                     DUP, DUP_X1, DUP_X2,
                     BIPUSH, LDC,
                     ILOAD, LLOAD, FLOAD, DLOAD, ALOAD,
                     SIPUSH,
                     LDC_W, LDC2_W,
                     JSR,
                     GETSTATIC,
                     NEW,
                     JSR_W:
                    depth++;
                    break;
                case IALOAD, LALOAD, FALOAD, DALOAD, AALOAD, BALOAD, CALOAD, SALOAD,
                     ISTORE_0, ISTORE_1, ISTORE_2, ISTORE_3,
                     LSTORE_0, LSTORE_1, LSTORE_2, LSTORE_3,
                     FSTORE_0, FSTORE_1, FSTORE_2, FSTORE_3,
                     DSTORE_0, DSTORE_1, DSTORE_2, DSTORE_3,
                     ASTORE_0, ASTORE_1, ASTORE_2, ASTORE_3,
                     POP,
                     IADD, LADD, FADD, DADD,
                     ISUB, LSUB, FSUB, DSUB,
                     IMUL, LMUL, FMUL, DMUL,
                     IDIV, LDIV, FDIV, DDIV,
                     IREM, LREM, FREM, DREM,
                     ISHL, LSHL,
                     ISHR, LSHR,
                     IUSHR, LUSHR,
                     IAND, LAND,
                     IOR, LOR,
                     IXOR, LXOR,
                     LCMP, FCMPL, FCMPG, DCMPL, DCMPG,
                     IRETURN, LRETURN, FRETURN, DRETURN, ARETURN,
                     MONITORENTER, MONITOREXIT,
                     IFEQ, IFNE, IFLT, IFGE, IFGT, IFLE,
                     PUTSTATIC,
                     IFNULL, IFNONNULL,
                     ISTORE, LSTORE, FSTORE, DSTORE, ASTORE,
                     TABLESWITCH, LOOKUPSWITCH:
                    depth--;
                    break;
                case IASTORE, LASTORE, FASTORE, DASTORE, AASTORE, BASTORE, CASTORE, SASTORE:
                    depth -= 3;
                    break;
                case DUP2, DUP2_X1, DUP2_X2:
                    depth += 2;
                    break;
                case IF_ICMPEQ, IF_ICMPNE, IF_ICMPLT, IF_ICMPGE, IF_ICMPGT, IF_ICMPLE, IF_ACMPEQ, IF_ACMPNE,
                     PUTFIELD:
                    depth -= 2;
                    break;
                case POP2:
                    depth -= previousWide ? 1 : 2;
                    break;
                case INVOKEVIRTUAL, INVOKESPECIAL,
                     INVOKEINTERFACE:
                    constantMemberRef = constants.getConstant(((IndexedInstruction) instruction).getIndex());
                    constantNameAndType = constants.getConstant(constantMemberRef.getNameAndTypeIndex());
                    descriptor = constants.getConstantString(constantNameAndType.getSignatureIndex(), CONSTANT_Utf8);
                    depth -= 1 + countMethodParameters(descriptor);

                    if (descriptor.charAt(descriptor.length()-1) != 'V') {
                        depth++;
                        wide = returnsWide(descriptor);
                    }
                    break;
                case INVOKESTATIC,
                     INVOKEDYNAMIC:
                    constantMemberRef = constants.getConstant(((IndexedInstruction) instruction).getIndex());
                    constantNameAndType = constants.getConstant(constantMemberRef.getNameAndTypeIndex());
                    descriptor = constants.getConstantString(constantNameAndType.getSignatureIndex(), CONSTANT_Utf8);
                    depth -= countMethodParameters(descriptor);

                    if (descriptor.charAt(descriptor.length()-1) != 'V') {
                        depth++;
                        wide = returnsWide(descriptor);
                    }
                    break;
                case MULTIANEWARRAY:
                    depth += 1 - ((MULTIANEWARRAY) instruction).getDimensions();
                    break;
            }
            previousWide = wide;
            offset += instruction.getLength() - 1;
        }

        return depth;
    }

    /** The instructions which push a long or a double: one value for the decompiler, which a POP2 pops alone */
    private static boolean isWideResult(int opcode) {
        return switch (opcode) {
            case LCONST_0, LCONST_1, DCONST_0, DCONST_1, LDC2_W,
                 LLOAD, DLOAD, LLOAD_0, LLOAD_1, LLOAD_2, LLOAD_3, DLOAD_0, DLOAD_1, DLOAD_2, DLOAD_3,
                 LALOAD, DALOAD,
                 LADD, DADD, LSUB, DSUB, LMUL, DMUL, LDIV, DDIV, LREM, DREM, LNEG, DNEG,
                 LSHL, LSHR, LUSHR, LAND, LOR, LXOR,
                 I2L, I2D, F2L, F2D, L2D, D2L -> true;
            default -> false;
        };
    }

    private static boolean returnsWide(String descriptor) {
        return Type.getReturnType(descriptor).getSize() == 2;
    }

    public static int getMinDepth(final BasicBlock bb) {
        final Method method = bb.getControlFlowGraph().getMethod();
        final ConstantPool constants = method.getConstantPool();
        final Code attributeCode = method.getCode();
        final byte[] code = attributeCode.getCode();
        return getMinDepth(constants, code, bb);
    }

    private static int getMinDepth(final ConstantPool constants, final byte[] code, final BasicBlock bb) {
        ConstantCP constantMemberRef;
        ConstantNameAndType constantNameAndType;
        String descriptor;
        int depth = 0;
        int minDepth = 0;
        boolean previousWide = false;

        for (int offset=bb.getFromOffset(), toOffset=bb.getToOffset(); offset<toOffset; offset++) {
            final Instruction instruction = readInstruction(code, offset);
            // A 'wide' instruction is decoded as the instruction which it widens
            final int opcode = instruction.getOpcode();
            boolean wide = isWideResult(opcode);

            switch (opcode) {
                case ACONST_NULL,
                     ICONST_M1, ICONST_0, ICONST_1, ICONST_2, ICONST_3, ICONST_4, ICONST_5,
                     LCONST_0, LCONST_1, FCONST_0, FCONST_1, FCONST_2, DCONST_0, DCONST_1,
                     ILOAD_0, ILOAD_1, ILOAD_2, ILOAD_3,
                     LLOAD_0, LLOAD_1, LLOAD_2, LLOAD_3,
                     FLOAD_0, FLOAD_1, FLOAD_2, FLOAD_3,
                     DLOAD_0, DLOAD_1, DLOAD_2, DLOAD_3,
                     ALOAD_0, ALOAD_1, ALOAD_2, ALOAD_3,
                     BIPUSH, LDC,
                     ILOAD, LLOAD, FLOAD, DLOAD, ALOAD,
                     SIPUSH,
                     LDC_W, LDC2_W,
                     JSR,
                     GETSTATIC,
                     NEW,
                     JSR_W:
                    depth++;
                    break;
                case DUP:
                    depth--;
                    if (minDepth > depth) {
                        minDepth = depth;
                    }
                    depth += 2;
                    break;
                case DUP_X1:
                    depth -= 2;
                    if (minDepth > depth) {
                        minDepth = depth;
                    }
                    depth += 3;
                    break;
                case DUP_X2:
                    depth -= 3;
                    if (minDepth > depth) {
                        minDepth = depth;
                    }
                    depth += 4;
                    break;
                case IALOAD, LALOAD, FALOAD, DALOAD, AALOAD, BALOAD, CALOAD, SALOAD,
                     IADD, LADD, FADD, DADD,
                     ISUB, LSUB, FSUB, DSUB,
                     IMUL, LMUL, FMUL, DMUL,
                     IDIV, LDIV, FDIV, DDIV,
                     IREM, LREM, FREM, DREM,
                     ISHL, LSHL,
                     ISHR, LSHR,
                     IUSHR, LUSHR,
                     IAND, LAND,
                     IOR, LOR,
                     IXOR, LXOR,
                     LCMP, FCMPL, FCMPG, DCMPL, DCMPG:
                    depth -= 2;
                    if (minDepth > depth) {
                        minDepth = depth;
                    }
                    depth++;
                    break;
                case ISTORE_0, ISTORE_1, ISTORE_2, ISTORE_3,
                     LSTORE_0, LSTORE_1, LSTORE_2, LSTORE_3,
                     FSTORE_0, FSTORE_1, FSTORE_2, FSTORE_3,
                     DSTORE_0, DSTORE_1, DSTORE_2, DSTORE_3,
                     ASTORE_0, ASTORE_1, ASTORE_2, ASTORE_3,
                     POP,
                     IRETURN, LRETURN, FRETURN, DRETURN, ARETURN,
                     MONITORENTER, MONITOREXIT,
                     IFEQ, IFNE, IFLT, IFGE, IFGT, IFLE,
                     PUTSTATIC,
                     IFNULL, IFNONNULL,
                     ISTORE, LSTORE, FSTORE, DSTORE, ASTORE,
                     TABLESWITCH, LOOKUPSWITCH:
                    depth--;
                    if (minDepth > depth) {
                        minDepth = depth;
                    }
                    break;
                case IASTORE, LASTORE, FASTORE, DASTORE, AASTORE, BASTORE, CASTORE, SASTORE:
                    depth -= 3;
                    if (minDepth > depth) {
                        minDepth = depth;
                    }
                    break;
                case DUP2:
                    depth -= 2;
                    if (minDepth > depth) {
                        minDepth = depth;
                    }
                    depth += 4;
                    break;
                case DUP2_X1:
                    depth -= 3;
                    if (minDepth > depth) {
                        minDepth = depth;
                    }
                    depth += 5;
                    break;
                case DUP2_X2:
                    depth -= 4;
                    if (minDepth > depth) {
                        minDepth = depth;
                    }
                    depth += 6;
                    break;
                case GETFIELD,
                     ANEWARRAY,
                     CHECKCAST,
                     INSTANCEOF,
                     NEWARRAY:
                    depth--;
                    if (minDepth > depth) {
                        minDepth = depth;
                    }
                    depth++;
                    break;
                case IF_ICMPEQ, IF_ICMPNE, IF_ICMPLT, IF_ICMPGE, IF_ICMPGT, IF_ICMPLE, IF_ACMPEQ, IF_ACMPNE,
                     PUTFIELD:
                    depth -= 2;
                    if (minDepth > depth) {
                        minDepth = depth;
                    }
                    break;
                case POP2:
                    depth -= previousWide ? 1 : 2;
                    if (minDepth > depth) {
                        minDepth = depth;
                    }
                    break;
                case INVOKEVIRTUAL, INVOKESPECIAL,
                     INVOKEINTERFACE:
                    constantMemberRef = constants.getConstant(((IndexedInstruction) instruction).getIndex());
                    constantNameAndType = constants.getConstant(constantMemberRef.getNameAndTypeIndex());
                    descriptor = constants.getConstantString(constantNameAndType.getSignatureIndex(), CONSTANT_Utf8);
                    depth -= 1 + countMethodParameters(descriptor);
                    if (minDepth > depth) {
                        minDepth = depth;
                    }

                    if (descriptor.charAt(descriptor.length()-1) != 'V') {
                        depth++;
                        wide = returnsWide(descriptor);
                    }
                    break;
                case INVOKESTATIC,
                     INVOKEDYNAMIC:
                    constantMemberRef = constants.getConstant(((IndexedInstruction) instruction).getIndex());
                    constantNameAndType = constants.getConstant(constantMemberRef.getNameAndTypeIndex());
                    descriptor = constants.getConstantString(constantNameAndType.getSignatureIndex(), CONSTANT_Utf8);
                    depth -= countMethodParameters(descriptor);
                    if (minDepth > depth) {
                        minDepth = depth;
                    }

                    if (descriptor.charAt(descriptor.length()-1) != 'V') {
                        depth++;
                        wide = returnsWide(descriptor);
                    }
                    break;
                case MULTIANEWARRAY:
                    depth -= ((MULTIANEWARRAY) instruction).getDimensions();
                    if (minDepth > depth) {
                        minDepth = depth;
                    }
                    depth++;
                    break;
            }
            previousWide = wide;
            offset += instruction.getLength() - 1;
        }

        return minDepth;
    }

    private static int countMethodParameters(final String descriptor) {
        return Type.getArgumentTypes(descriptor).length;
    }

    public static boolean isStaticAccess(final byte[] code, final int offset) {
        final int opCode = code[offset] & 255;
        return opCode == GETSTATIC
            || opCode == INVOKESTATIC
            || opCode == LDC
            || opCode == LDC_W
            || opCode == LDC2_W;
    }

    public static boolean isLoad(final byte[] code, final int offset) {
        final int opCode = code[offset] & 255;
        return opCode >= 18 && opCode <= 53;
    }
}
