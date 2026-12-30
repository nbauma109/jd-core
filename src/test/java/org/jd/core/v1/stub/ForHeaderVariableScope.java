/*
 * Copyright (c) 2026 Nicolas Baumann (@nbauma109).
 * This project is distributed under the GPLv3 license.
 * This is a Copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */

package org.jd.core.v1.stub;

public class ForHeaderVariableScope {
    public int reuseNameAfterLoop() {
        for (int value = 0; value < 1; value++) {
            // Empty loop.
        }
        int value = 2;
        value++;
        return value;
    }
}
