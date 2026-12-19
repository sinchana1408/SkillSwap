package com.skillswap.util;

import java.util.regex.Pattern;

/** Screens common contact and location patterns in exchange and session text. */
public final class CoordinationText {
    private CoordinationText() {}

    private static final Pattern CONTACT = Pattern.compile(
        "(?iu)(?:https?://|www\\.|[\\p{L}\\d._%+-]+@[\\p{L}\\d.-]+\\.[\\p{L}]{2,}"
        + "|\\b(?:[\\p{L}\\d-]+\\.)+(?:com|org|net|edu|gov)(?:[/?:#]|\\b)"
        + "|\\b(?:zoom\\.us|discord\\.gg|t\\.me)\\b"
        + "|\\+?\\d[\\d ()-]{7,}\\d"
        + "|\\b\\d{1,6}\\s+[\\p{L}][\\p{L} .'-]{0,60}\\s+(?:street|st|road|rd|avenue|ave|lane|ln|drive|dr|boulevard|blvd)\\b"
        + "|\\b(?:meet|meeting|meetup|rendezvous)\\s+(?:at|near|in)\\s+(?!(?:least|most)\\b)"
        + "|\\b(?:meeting\\s+)?location\\s*[:=])");

    public static boolean containsContactOrLocation(String text) {
        return text != null && CONTACT.matcher(text).find();
    }

    public static String safeForDisplay(String text) {
        return containsContactOrLocation(text) ? null : text;
    }
}
