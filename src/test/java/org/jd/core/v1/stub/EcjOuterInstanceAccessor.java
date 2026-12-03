/*
 * Copyright (c) 2026 Nicolas Baumann (@nbauma109), with Claude Sonnet 5.5.
 * This project is distributed under the GPLv3 license.
 * This is a copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */

package org.jd.core.v1.stub;

import java.util.Iterator;

/**
 * A class declared in an anonymous class reads a field of the outer class: the Eclipse compiler gives the anonymous class a static accessor which
 * returns its outer instance
 */
public class EcjOuterInstanceAccessor {
    int modCount;

    public Iterator<String> iterator() {
        return new Iterator<String>() {
            int expectedModCount = modCount;

            class Entry {
                String setValue(String value) {
                    expectedModCount = modCount;
                    return value;
                }
            }

            @Override
            public boolean hasNext() {
                return new Entry().setValue("a") != null;
            }

            @Override
            public String next() {
                return "a";
            }
        };
    }
}
