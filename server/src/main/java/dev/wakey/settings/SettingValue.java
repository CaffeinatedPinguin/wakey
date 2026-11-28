package dev.wakey.settings;

/** The key and the raw value of one requested setting change. */
public record SettingValue(String key, String value) {

    /** The storage limit of one setting value, shared by the request contract and the table. */
    public static final int MAX_LENGTH = 255;
}
