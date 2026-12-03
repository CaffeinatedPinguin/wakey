package dev.wakey.settings.definition;

import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Arrays;
import lombok.RequiredArgsConstructor;

/** The supported languages; the code is the stored and reported setting value. */
@RequiredArgsConstructor
public enum Language {
    PL("pl"),
    EN("en");

    private final String code;

    /** The stored code; it is also the JSON form of the enum, so the contract lists {@code pl}/{@code en}. */
    @JsonValue
    public String code() {
        return code;
    }

    /** Whether the given stored value names a supported language. */
    public static boolean isSupported(String value) {
        return Arrays.stream(values()).anyMatch(language -> language.code.equals(value));
    }
}
