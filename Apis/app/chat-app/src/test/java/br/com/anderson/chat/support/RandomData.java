package br.com.anderson.chat.support;

import java.util.concurrent.ThreadLocalRandom;

public final class RandomData {

    private static final String LETTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz";
    private static final String LOWER_ALNUM = "abcdefghijklmnopqrstuvwxyz0123456789";
    private static final String DIGITS = "0123456789";

    private RandomData() {
    }

    public static String letters(int length) {
        return from(LETTERS, length);
    }

    public static String lowerAlnum(int length) {
        return from(LOWER_ALNUM, length);
    }

    public static String digits(int length) {
        return from(DIGITS, length);
    }

    public static String phone() {
        return "+55" + "86" + "9" + digits(8);
    }

    public static String email() {
        return "user_" + lowerAlnum(12) + "@test.local";
    }

    public static String username() {
        return "u_" + lowerAlnum(12);
    }

    public static String displayName() {
        return "User " + letters(8);
    }

    public static byte[] bytes(int length) {
        byte[] bytes = new byte[length];
        ThreadLocalRandom.current().nextBytes(bytes);
        return bytes;
    }

    private static String from(String alphabet, int length) {
        StringBuilder builder = new StringBuilder(length);
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int i = 0; i < length; i++) {
            builder.append(alphabet.charAt(random.nextInt(alphabet.length())));
        }
        return builder.toString();
    }
}