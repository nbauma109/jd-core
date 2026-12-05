/*
 * Copyright (c) 2026 Nicolas Baumann (@nbauma109), with Claude Sonnet 5.5.
 * This project is distributed under the GPLv3 license.
 * This is a copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */

package org.jd.core.v1.stub;

/**
 * Conditions which leave a labeled block: the code which follows the block is reached by several of them, as in 'resolve' of the
 * switch statement of the Eclipse compiler
 */
public class EcjSharedTail {
    int out;

    void two(boolean a, boolean b, boolean c) {
        checkType: {
            if (a) {
                if (b) {
                    break checkType;
                }
                out = 3;
            }
            if (c) {
                break checkType;
            }
            out = 2;
        }
        out += 10;
    }

    void three(boolean a, boolean b, boolean c, boolean d) {
        checkType: {
            if (a) {
                if (b) {
                    break checkType;
                }
                if (c) {
                    out = 4;
                }
            }
            if (d) {
                break checkType;
            }
            out = 5;
        }
        out += 20;
    }

    void inTry(boolean a, boolean b, boolean c) {
        try {
            checkType: {
                if (a) {
                    if (b) {
                        break checkType;
                    }
                    out = 6;
                }
                if (c) {
                    break checkType;
                }
                out = 7;
            }
            out += 30;
        } finally {
            out++;
        }
    }
}
