/*
 * Copyright (c) 2026 Nicolas Baumann (@nbauma109), with Claude Sonnet 5.5.
 * This project is distributed under the GPLv3 license.
 * This is a copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */

package org.jd.core.v1.stub;

import java.io.IOException;

/**
 * The Eclipse compiler protects a 'try' inside a 'synchronized' block with the same handler of the monitor: the 'catch' clauses are the ones of the body
 */
public class EcjSynchronizedCatch {
    private final Object lock = new Object();

    int read() throws IOException {
        return 1;
    }

    int returned() {
        synchronized (lock) {
            try {
                return read();
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    int followed() {
        int value = 0;
        synchronized (lock) {
            try {
                value = read();
            } catch (IOException e) {
                value = -1;
            }
        }
        return value;
    }
}
