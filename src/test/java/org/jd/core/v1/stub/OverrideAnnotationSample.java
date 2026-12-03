/*
 * Copyright (c) 2026 Nicolas Baumann (@nbauma109).
 * Generated with OpenAI GPT-6.2.
 * This project is distributed under the GPLv3 license.
 * This is a Copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */

package org.jd.core.v1.stub;

public class OverrideAnnotationSample implements Runnable {
    @Override
    public void run() {
        System.out.println("run");
    }

    @Override
    public String toString() {
        return "sample";
    }

    public void unrelated() {
        System.out.println("unrelated");
    }

    public static void staticMethod() {
        System.out.println("static");
    }
}
