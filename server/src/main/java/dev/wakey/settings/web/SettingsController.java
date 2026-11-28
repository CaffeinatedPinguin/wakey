package dev.wakey.settings.web;

import dev.wakey.settings.SettingValue;
import dev.wakey.spaces.web.SpaceReader;
import dev.wakey.spaces.web.SpaceWriter;
import dev.wakey.web.CursorPage;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * The HTTP adapter for the space settings and the assigned plan. Access rules and the plan of a
 * space live in the spaces and settings modules; the settings module resolves the plan of the space.
 */
@RestController
@Tag(name = "settings")
@RequiredArgsConstructor
final class SettingsController {

    private final SettingsResources resources;

    @GetSpaceSettingsOperation
    CursorPage<SpaceSettingResponse> getSpaceSettings(@PathVariable String slug, SpaceReader reader) {
        return resources.list(reader.space());
    }

    @PutSpaceSettingOperation
    ResponseEntity<Void> putSpaceSetting(
            @PathVariable String slug,
            @PathVariable String key,
            SpaceWriter writer,
            @Valid @RequestBody SetSpaceSettingRequest request) {
        SettingValue value = new SettingValue(key, request.value());
        resources.set(writer.user(), writer.space(), value, writer.viaToken());
        return ResponseEntity.noContent().build();
    }

    @ResetSpaceSettingsOperation
    ResponseEntity<Void> resetSpaceSettings(@PathVariable String slug, SpaceWriter writer) {
        resources.resetAll(writer.user(), writer.space(), writer.viaToken());
        return ResponseEntity.noContent().build();
    }

    @DeleteSpaceSettingOperation
    ResponseEntity<Void> deleteSpaceSetting(@PathVariable String slug, @PathVariable String key, SpaceWriter writer) {
        resources.reset(writer.user(), writer.space(), key, writer.viaToken());
        return ResponseEntity.noContent().build();
    }

    @PutSpacePlanOperation
    ResponseEntity<Void> putSpacePlan(
            @PathVariable String slug, SpaceWriter writer, @Valid @RequestBody PutSpacePlanRequest request) {
        resources.assign(writer.user(), slug, request.plan(), writer.viaToken());
        return ResponseEntity.noContent().build();
    }
}
