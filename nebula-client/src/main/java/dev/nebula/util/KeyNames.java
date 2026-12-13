package dev.nebula.util;

import org.lwjgl.glfw.GLFW;

public final class KeyNames {
    private KeyNames() {}

    public static String of(int k) {
        if (k < 0) return "None";
        switch (k) {
            case 32: return "Space";
            case 256: return "Esc";
            case 257: return "Enter";
            case 258: return "Tab";
            case 259: return "Backspace";
            case 260: return "Insert";
            case 261: return "Delete";
            case 262: return "Right";
            case 263: return "Left";
            case 264: return "Down";
            case 265: return "Up";
            case 266: return "PgUp";
            case 267: return "PgDn";
            case 268: return "Home";
            case 269: return "End";
            case 280: return "Caps";
            case 340: return "LShift";
            case 341: return "LCtrl";
            case 342: return "LAlt";
            case 344: return "RShift";
            case 345: return "RCtrl";
            case 346: return "RAlt";
            default: break;
        }
        if (k >= 290 && k <= 301) return "F" + (k - 289);
        if (k >= 320 && k <= 329) return "Num" + (k - 320);
        String n = GLFW.glfwGetKeyName(k, 0);
        return n != null ? n.toUpperCase() : "Key" + k;
    }
}
