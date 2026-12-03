package dev.wakey.settings.definition;

import java.time.DateTimeException;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/** The settings owned by the settings module itself: the time zone and the language. */
@Slf4j
@Component
@RequiredArgsConstructor
public class GeneralSettingDefinitions implements SettingDefinitionProvider {

    private static final SettingKey TIMEZONE = new SettingKey("timezone");

    private static final SettingKey LANGUAGE = new SettingKey("language");

    private static final List<String> LANGUAGE_CODES =
            Arrays.stream(Language.values()).map(Language::code).toList();

    private final InstanceDefaultsProperties defaults;

    @Override
    public List<SettingDefinition> definitions() {
        return List.of(timezoneDefinition(), languageDefinition());
    }

    private SettingDefinition timezoneDefinition() {
        return SettingDefinition.text(TIMEZONE, SettingGroup.GENERAL, GeneralSettingDefinitions::isTimeZone)
                .instanceValue(defaults::timezone)
                .build();
    }

    private SettingDefinition languageDefinition() {
        return SettingDefinition.choice(LANGUAGE, SettingGroup.GENERAL, LANGUAGE_CODES, Language::isSupported)
                .instanceValue(this::languageValue)
                .build();
    }

    private static boolean isTimeZone(String value) {
        try {
            ZoneId.of(value);
            return true;
        } catch (DateTimeException exception) {
            log.debug("{} is not a valid time zone", value, exception);
            return false;
        }
    }

    private String languageValue() {
        return defaults.language().code();
    }
}
