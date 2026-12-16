/*
 * Copyright (c) 2026 Nicolas Baumann (@nbauma109), with Claude Sonnet 5.5.
 * This project is distributed under the GPLv3 license.
 * This is a copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */
package org.jd.core.v1.service.converter.classfiletojavasyntax.util;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** The operand of an 'instanceof' which is a field which the binding of the pattern reads again, byte by byte */
public class InstanceOfFieldOperandBytesTest {

    private static final byte ALOAD = 0x19;
    private static final byte ALOAD_1 = 0x2b;
    private static final byte ASTORE_2 = 0x4d;
    private static final byte IFEQ = (byte) 0x99;
    private static final byte GETFIELD = (byte) 0xb4;
    private static final byte INVOKEVIRTUAL = (byte) 0xb6;
    private static final byte CHECKCAST = (byte) 0xc0;
    private static final byte INSTANCEOF = (byte) 0xc1;
    private static final byte RETURN = (byte) 0xb1;

    /** 'aload_1; getfield; instanceof; ifeq; aload_1; getfield; checkcast; astore_2; return': the test is at 4 */
    private static final byte[] LOCAL_OWNER = {ALOAD_1, GETFIELD, 0, 2, INSTANCEOF, 0, 3, IFEQ, 0, 11, ALOAD_1, GETFIELD, 0, 2, CHECKCAST, 0, 3, ASTORE_2, RETURN};

    /** 'aload 5; getfield; instanceof; ifeq; aload 5; getfield; checkcast; astore_2; return': the test is at 5 */
    private static final byte[] INDEXED_OWNER = {ALOAD, 5, GETFIELD, 0, 2, INSTANCEOF, 0, 3, IFEQ, 0, 12, ALOAD, 5, GETFIELD, 0, 2, CHECKCAST, 0, 3, ASTORE_2, RETURN};

    @Test
    public void testOwnerLoadedByAOneByteInstruction() {
        boolean[] starts = InstanceOfPatternBinding.instructionStarts(LOCAL_OWNER);

        assertEquals(4, InstanceOfPatternBinding.fieldOperandLength(LOCAL_OWNER, starts, 4));
        assertEquals(4, InstanceOfPatternBinding.reloadLength(LOCAL_OWNER, starts, 4));
        assertTrue(InstanceOfPatternBinding.isFieldOperand(LOCAL_OWNER, 4));
    }

    @Test
    public void testOwnerLoadedByATwoBytesInstruction() {
        boolean[] starts = InstanceOfPatternBinding.instructionStarts(INDEXED_OWNER);

        assertEquals(5, InstanceOfPatternBinding.fieldOperandLength(INDEXED_OWNER, starts, 5));
        assertEquals(5, InstanceOfPatternBinding.reloadLength(INDEXED_OWNER, starts, 5));
    }

    @Test
    public void testFieldWithoutAnOwnerLoad() {
        byte[] code = {RETURN, RETURN, GETFIELD, 0, 2, INSTANCEOF, 0, 3, IFEQ, 0, 11, ALOAD_1, GETFIELD, 0, 2, CHECKCAST, 0, 3, ASTORE_2, RETURN};

        assertEquals(-1, InstanceOfPatternBinding.fieldOperandLength(code, InstanceOfPatternBinding.instructionStarts(code), 5));
    }

    @Test
    public void testOperandWhichIsNoField() {
        byte[] code = {ALOAD_1, INVOKEVIRTUAL, 0, 2, INSTANCEOF, 0, 3, IFEQ, 0, 11, ALOAD_1, GETFIELD, 0, 2, CHECKCAST, 0, 3, ASTORE_2, RETURN};

        assertEquals(-1, InstanceOfPatternBinding.fieldOperandLength(code, InstanceOfPatternBinding.instructionStarts(code), 4));
    }

    @Test
    public void testTestTooCloseToTheStart() {
        assertEquals(-1, InstanceOfPatternBinding.fieldOperandLength(LOCAL_OWNER, InstanceOfPatternBinding.instructionStarts(LOCAL_OWNER), 1));
    }

    @Test
    public void testOperandWhichIsNoInstructionStart() {
        // the byte before 'instanceof' is an operand of the 'getfield': the byte at 2 is an operand of the 'getfield' at 1
        assertEquals(-1, InstanceOfPatternBinding.fieldOperandLength(LOCAL_OWNER, InstanceOfPatternBinding.instructionStarts(LOCAL_OWNER), 5));
    }

    @Test
    public void testBindingWhichReadsAnotherField() {
        byte[] code = LOCAL_OWNER.clone();

        code[13] = 9;
        assertEquals(-1, InstanceOfPatternBinding.reloadLength(code, InstanceOfPatternBinding.instructionStarts(code), 4));
    }

    @Test
    public void testBindingWhichIsCutShort() {
        byte[] code = {ALOAD_1, GETFIELD, 0, 2, INSTANCEOF, 0, 3, IFEQ, 0, 3, ALOAD_1, GETFIELD, 0, 2};

        assertEquals(-1, InstanceOfPatternBinding.reloadLength(code, InstanceOfPatternBinding.instructionStarts(code), 4));
    }

    @Test
    public void testSkippedInstructionsOfTheBinding() {
        // 'aload_1; getfield; checkcast; astore_2' from 10: 1, 3, 3 and 1 bytes
        java.util.Map<Integer, Integer> lengths = new InstanceOfPatternBinding(2, 17, 18, 10, 8).skippedInstructions(LOCAL_OWNER);

        assertEquals(java.util.Map.of(10, 1, 11, 3, 14, 3, 17, 1), lengths);
        assertFalse(lengths.containsKey(12));
    }

    @Test
    public void testFieldRightAfterTheStart() {
        byte[] code = {RETURN, GETFIELD, 0, 2, INSTANCEOF, 0, 3, IFEQ, 0, 11, ALOAD_1, GETFIELD, 0, 2, CHECKCAST, 0, 3, ASTORE_2, RETURN};

        assertEquals(-1, InstanceOfPatternBinding.fieldOperandLength(code, InstanceOfPatternBinding.instructionStarts(code), 4));
    }

    @Test
    public void testFieldOfAValueWhichIsNoLocalVariable() {
        byte bipush = 0x10;
        byte[] code = {bipush, 5, GETFIELD, 0, 2, INSTANCEOF, 0, 3, IFEQ, 0, 11, ALOAD_1, GETFIELD, 0, 2, CHECKCAST, 0, 3, ASTORE_2, RETURN};

        assertEquals(-1, InstanceOfPatternBinding.fieldOperandLength(code, InstanceOfPatternBinding.instructionStarts(code), 5));
    }

    @Test
    public void testCastOfAnotherType() {
        byte[] code = LOCAL_OWNER.clone();

        code[16] = 9;
        assertEquals(-1, InstanceOfPatternBinding.find(code, 1, null, null).isEmpty() ? -1 : 0);
    }
}
