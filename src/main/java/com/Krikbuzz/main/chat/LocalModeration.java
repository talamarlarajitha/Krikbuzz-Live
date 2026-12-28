package com.Krikbuzz.main.chat;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** Simple backup filter used only when Gemini moderation is unavailable. */
final class LocalModeration {

    private static final List<Pattern> BLOCKED = List.of(
            Pattern.compile("\\b(kill|murder|rape)\\s+(you|u|him|her|them)\\b"),
            Pattern.compile("\\b(i will|i'll|gonna)\\s+(hurt|kill|beat)\\b"),
            Pattern.compile("\\bkill\\s+yourself\\b|\\bkys\\b"),
            Pattern.compile("\\b(fuck|bitch|bastard|motherfucker|asshole|slut|whore)\\b"),
            Pattern.compile("\\b(madarchod|behenchod|bhenchod|chutiya|randi|bhosdike|gandu)\\b")
    );

    private LocalModeration() {
    }

    static boolean isAllowed(String message) {
        if (message == null || message.isBlank()) {
            return false;
        }
        String text = message.toLowerCase(Locale.ROOT);
        for (Pattern p : BLOCKED) {
            if (p.matcher(text).find()) {
                return false;
            }
        }
        return true;
    }
}
