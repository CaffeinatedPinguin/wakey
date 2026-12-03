package dev.wakey.settings.web;

import dev.wakey.settings.SettingValue;
import dev.wakey.settings.SpaceSettings;
import dev.wakey.settings.plan.PlanAssignment;
import dev.wakey.spaces.access.SpaceReader;
import dev.wakey.spaces.access.SpaceWriter;
import dev.wakey.web.paging.CursorPage;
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

    private final SpaceSettings settings;

    private final PlanAssignment assignments;

    @GetSpaceSettingsOperation
    CursorPage<SpaceSettingResponse> getSpaceSettings(@PathVariable String slug, SpaceReader reader) {
        var effective = settings.effectiveAll(reader.space());
        return new CursorPage<>(SpaceSettingResponse.from(effective), null);
    }

    @PutSpaceSettingOperation
    ResponseEntity<Void> putSpaceSetting(
            @PathVariable String slug,
            @PathVariable String key,
            SpaceWriter writer,
            @Valid @RequestBody SetSpaceSettingRequest request) {
        SettingValue value = new SettingValue(key, request.value());
        settings.set(writer.space(), value, writer.actor());
        return ResponseEntity.noContent().build();
    }

    @ResetSpaceSettingsOperation
    ResponseEntity<Void> resetSpaceSettings(@PathVariable String slug, SpaceWriter writer) {
        settings.resetAll(writer.space(), writer.actor());
        return ResponseEntity.noContent().build();
    }

    @DeleteSpaceSettingOperation
    ResponseEntity<Void> deleteSpaceSetting(@PathVariable String slug, @PathVariable String key, SpaceWriter writer) {
        settings.reset(writer.space(), key, writer.actor());
        return ResponseEntity.noContent().build();
    }

    @PutSpacePlanOperation
    ResponseEntity<Void> putSpacePlan(
            @PathVariable String slug, SpaceWriter writer, @Valid @RequestBody PutSpacePlanRequest request) {
        assignments.assign(writer.space(), request.plan(), writer.actor());
        return ResponseEntity.noContent().build();
    }
}
