/*
 * Copyright (c) 2026 Nicolas Baumann (@nbauma109), with Claude Sonnet 5.5.
 * This project is distributed under the GPLv3 license.
 * This is a copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */

package org.jd.core.v1.stub;

/**
 * The test of a 'for' of the Eclipse compiler is at the end of the loop: the variable which the code after the loop reads is not declared by the 'for'
 */
public class EcjForVariableUsedAfterTheLoop {
    static int returned(int n) {
        int i;
        for (i = 0; i < n; i++) {
            System.out.println(i);
        }
        return i;
    }

    static void testedAfterwards() {
        int i;
        for (i = 0; i < 20; i++) {
            System.out.println(i);
        }
        do {
            System.out.println("again");
        } while (i < 10);
    }

    /** no code after the loop reads the variable: the 'for' declares it */
    static void declaredByTheLoop(int n) {
        for (int j = 0; j < n; j++) {
            System.out.println(j);
        }
        System.out.println("end");
    }

    /** the second loop initializes the variable again: it does not read the one of the first loop */
    static void initializedAgain(int n) {
        int i;
        for (i = 0; i < n; i++) {
            System.out.println(i);
        }
        for (i = 0; i < n; i++) {
            System.out.println(-i);
        }
    }

    /** the second loop has no initializer: it reads the variable of the first one */
    static void readByTheNextLoop(int n) {
        int i;
        for (i = 0; i < n; i++) {
            System.out.println(i);
        }
        for (; i < 20; i++) {
            System.out.println(i);
        }
    }
}
