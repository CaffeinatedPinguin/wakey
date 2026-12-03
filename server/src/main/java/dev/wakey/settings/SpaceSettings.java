package dev.wakey.settings;

import dev.wakey.audit.AuditActor;
import dev.wakey.settings.definition.SettingCatalog;
import dev.wakey.settings.definition.SettingDefinition;
import dev.wakey.settings.definition.SettingKey;
import dev.wakey.settings.internal.PlanCatalog;
import dev.wakey.settings.internal.SettingStore;
import dev.wakey.settings.plan.SpacePlan;
import dev.wakey.spaces.SpaceService;
import dev.wakey.spaces.SpaceView;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The settings use cases: the effective value of a resolved space setting inside its plan and the
 * space overrides accepted only within that plan. The resolved view already carries the plan of the
 * space, so a request never reads it twice.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SpaceSettings {

    private final SettingStore store;

    private final SpaceService spaceService;

    private final SettingCatalog catalog;

    private final PlanCatalog plans;

    private final SettingAudit audit;

    /** The plan of a resolved space, resolving the instance default when none is assigned. */
    public SpacePlan planOf(SpaceView space) {
        return plans.planOf(space.planName());
    }

    /** The plan of a space by id; used by modules that only carry the id. */
    public SpacePlan planOf(UUID spaceId) {
        @Nullable String assignedPlan = spaceService.planNameOf(spaceId).orElse(null);
        return plans.planOf(assignedPlan);
    }

    /** Reads one effective value: a space override, a plan bound or the instance default. */
    public EffectiveSetting effective(SpaceView space, String key) {
        SettingDefinition definition = catalog.require(key);
        String override = store.findValue(space.id(), key).orElse(null);
        var properties = planOf(space).properties();
        return EffectiveSetting.resolve(definition, properties, override);
    }

    /** Reads every catalog setting of a resolved space, each with its source and its definition. */
    public EffectiveSettings effectiveAll(SpaceView space) {
        SpacePlan plan = planOf(space);
        Map<String, String> overrides = store.findAll(space.id());
        EffectiveSettings settings = EffectiveSettings.of(plan, catalog.all(), overrides);
        int count = settings.settings().size();
        log.debug("Read {} effective settings in space {}", count, space.id());
        return settings;
    }

    /** Stores a space override; a value outside the plan bound or a bad format is rejected. */
    @Transactional
    public void set(SpaceView space, SettingValue value, AuditActor actor) {
        SpacePlan spacePlan = planOf(space);
        var plan = spacePlan.properties();
        SettingDefinition definition = catalog.require(value.key());
        String canonical = definition.type().parse(value.value());
        definition.validate(canonical);
        definition.requireWithinBound(plan, spacePlan.name(), canonical);
        spaceService.lock(space.id());
        Map<String, String> overrides = store.findAll(space.id());
        String oldValue = overrides.get(value.key());
        Map<SettingKey, String> draft = effectiveValues(overrides, spacePlan, definition.key(), canonical);
        definition.crossCheck(draft);
        store.save(space.id(), value.key(), canonical);
        audit.settingSet(space.id(), value, oldValue, actor);
        log.info(
                "Set setting {} in space {} to {} by {} {}",
                value.key(),
                space.id(),
                canonical,
                actor.kind(),
                actor.subject());
    }

    /** Removes a space override, falling back to the plan bound or the instance default. */
    @Transactional
    public void reset(SpaceView space, String key, AuditActor actor) {
        SpacePlan spacePlan = planOf(space);
        SettingDefinition definition = catalog.require(key);
        spaceService.lock(space.id());
        Map<String, String> overrides = store.findAll(space.id());
        String oldValue = overrides.get(key);
        store.delete(space.id(), key);
        Map<SettingKey, String> draft = effectiveValues(overrides, spacePlan, definition.key(), null);
        definition.crossCheck(draft);
        audit.settingReset(space.id(), key, oldValue, actor);
        log.info("Reset setting {} in space {} by {} {}", key, space.id(), actor.kind(), actor.subject());
    }

    /**
     * Removes every space override in one transaction, so the space falls back to its plan and the
     * instance defaults. A space without overrides is a no-op.
     */
    @Transactional
    public void resetAll(SpaceView space, AuditActor actor) {
        spaceService.lock(space.id());
        Map<String, String> overrides = store.findAll(space.id());
        for (Map.Entry<String, String> override : overrides.entrySet()) {
            String key = override.getKey();
            store.delete(space.id(), key);
            audit.settingReset(space.id(), key, override.getValue(), actor);
        }
        log.info(
                "Reset all {} settings in space {} by {} {}",
                overrides.size(),
                space.id(),
                actor.kind(),
                actor.subject());
    }

    private Map<SettingKey, String> effectiveValues(
            Map<String, String> overrides, SpacePlan spacePlan, SettingKey changed, @Nullable String draft) {
        var plan = spacePlan.properties();
        Map<SettingKey, String> values = new LinkedHashMap<>();
        for (SettingDefinition definition : catalog.all()) {
            SettingKey key = definition.key();
            String candidate = key.equals(changed) ? draft : overrides.get(key.key());
            EffectiveSetting effective = EffectiveSetting.resolve(definition, plan, candidate);
            values.put(key, effective.value());
        }
        return values;
    }
}
