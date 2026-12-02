/*
 * Copyright (c) 2026 Nicolas Baumann (@nbauma109), with Claude Sonnet 5.5.
 * This project is distributed under the GPLv3 license.
 * This is a copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */

package org.jd.core.v1.stub;

/**
 * The Eclipse compiler for Java 8 starts a concatenation with 'new StringBuilder()' and appends all the operands: the first one is not a string
 */
public class EcjConcatenationWithoutSeed {
    String character(char c) {
        return "" + c;
    }

    String characterThenNumber(char c, int i) {
        return "" + c + i;
    }

    String object(Object o) {
        return "" + o;
    }
}
