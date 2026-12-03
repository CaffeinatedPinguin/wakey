package dev.wakey.checks;

import dev.wakey.checks.limits.CheckDefaultsProperties;
import dev.wakey.settings.definition.SettingError;
import dev.wakey.web.error.ErrorCode;
import dev.wakey.web.error.ErrorCodeSet;
import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Binds the check instance defaults and publishes the plan and check codes to the API contract.
 * The codes stay in the modules that own them; this list only fixes their public order.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(CheckDefaultsProperties.class)
public class ChecksConfiguration {

    @Bean
    ErrorCodeSet checkErrorCodes() {
        List<ErrorCode> codes = new ArrayList<>();
        codes.add(SettingError.OUT_OF_PLAN);
        for (CheckError error : CheckError.values()) {
            if (error != CheckError.TIMEOUT_EXCEEDS_INTERVAL) {
                codes.add(error);
            }
        }
        codes.add(SettingError.UNKNOWN_PLAN);
        codes.add(SettingError.INVALID_KEY);
        codes.add(SettingError.INVALID_VALUE);
        codes.add(CheckError.TIMEOUT_EXCEEDS_INTERVAL);
        return new ErrorCodeSet(codes);
    }
}
