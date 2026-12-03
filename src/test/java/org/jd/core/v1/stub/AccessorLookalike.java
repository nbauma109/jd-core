/*
 * Copyright (c) 2026 Nicolas Baumann (@nbauma109), with Claude Sonnet 5.5.
 * This project is distributed under the GPLv3 license.
 * This is a copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */

package org.jd.core.v1.stub;

/** A method which is named like an accessor of a compiler, but which reads further than its argument */
public class AccessorLookalike {
    AccessorLookalike next;
    int value;

    static int access$000(AccessorLookalike x0) { // NOSONAR : the name of the accessors of the compilers is what the test is about
        return x0.next.value;
    }

    static class Reader {
        int read(AccessorLookalike lookalike) {
            return access$000(lookalike);
        }
    }
}
