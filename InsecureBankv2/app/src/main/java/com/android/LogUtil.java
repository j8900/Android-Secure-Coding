package com.android.insecurebankv2;

public class LogUtil {
    private static boolean isDebug = false;

    public static void logOut(String str) {
        if (isDebug)
            System.out.println(str);
    }
}