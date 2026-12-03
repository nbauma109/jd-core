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
