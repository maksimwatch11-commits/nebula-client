package dev.nebula.util;

public final class KeyNames {
    private KeyNames() {}
    public static String of(int k) {
        if (k <= 0) return "None";
        if (k >= 48 && k <= 57) return String.valueOf((char) k);
        if (k >= 65 && k <= 90) return String.valueOf((char) k);
        if (k >= 290 && k <= 314) return "F" + (k - 289);
        return switch (k) {
            case 32 -> "Space"; case 256 -> "Esc"; case 257 -> "Enter"; case 258 -> "Tab";
            case 259 -> "Bksp"; case 261 -> "Del"; case 262 -> "Right"; case 263 -> "Left";
            case 264 -> "Down"; case 265 -> "Up"; case 280 -> "Caps";
            case 340 -> "LShift"; case 341 -> "LCtrl"; case 342 -> "LAlt";
            case 344 -> "RShift"; case 345 -> "RCtrl"; case 346 -> "RAlt";
            case 96 -> "`"; case 45 -> "-"; case 61 -> "="; case 91 -> "["; case 93 -> "]";
            case 59 -> ";"; case 39 -> "'"; case 44 -> ","; case 46 -> "."; case 47 -> "/"; case 92 -> "\\";
            default -> "Key" + k;
        };
    }
}
