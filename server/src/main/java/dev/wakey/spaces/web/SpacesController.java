package dev.wakey.spaces.web;

import dev.wakey.spaces.SpaceService;
import dev.wakey.spaces.access.SpaceCaller;
import dev.wakey.spaces.access.SpaceReader;
import dev.wakey.spaces.web.model.CreateSpaceRequest;
import dev.wakey.spaces.web.model.PutSpaceRequest;
import dev.wakey.spaces.web.model.SpaceResponse;
import dev.wakey.spaces.web.operation.CreateSpaceOperation;
import dev.wakey.spaces.web.operation.GetSpaceOperation;
import dev.wakey.spaces.web.operation.ListSpacesOperation;
import dev.wakey.spaces.web.operation.PutSpaceOperation;
import dev.wakey.web.ApiProperties;
import dev.wakey.web.paging.CursorPage;
import dev.wakey.web.paging.PageQuery;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * The HTTP adapter for every operation of a space; all access rules live in the spaces module. Each
 * operation annotation carries the OpenAPI tag, so the class does not repeat it.
 */
@RestController
@RequiredArgsConstructor
final class SpacesController {

    private final SpaceService spaces;

    private final ApiProperties apiProperties;

    @ListSpacesOperation
    CursorPage<SpaceResponse> listSpaces(@Valid PageQuery page, SpaceCaller caller) {
        var actor = caller.user();
        String tokenSpaceSlug = caller.slug();
        if (!tokenSpaceSlug.isEmpty()) {
            var view = spaces.view(actor, tokenSpaceSlug);
            var response = SpaceResponse.from(view);
            return CursorPage.single(response);
        }
        int pageSize = page.pageSize(apiProperties);
        String afterSlug = SpaceResponse.afterSlug(page.cursor());
        var rows = spaces.listVisible(actor, afterSlug, pageSize + 1);
        return CursorPage.of(rows, pageSize, view -> view.slug(), SpaceResponse::from);
    }

    @GetSpaceOperation
    SpaceResponse getSpace(@PathVariable String slug, SpaceReader reader) {
        return SpaceResponse.from(reader.space());
    }

    @CreateSpaceOperation
    ResponseEntity<SpaceResponse> createSpace(SpaceCaller caller, @Valid @RequestBody CreateSpaceRequest request) {
        var actor = caller.user();
        var result = spaces.create(actor, request.slug(), request.name());
        String storedSlug = result.space().slug();
        var view = spaces.view(actor, storedSlug);
        return ResponseEntity.created(SpaceResponse.location(storedSlug)).body(SpaceResponse.from(view));
    }

    @PutSpaceOperation
    ResponseEntity<SpaceResponse> putSpace(
            @PathVariable String slug, SpaceUpsert upsert, @Valid @RequestBody PutSpaceRequest request) {
        var actor = upsert.user();
        var result = spaces.put(actor, slug, request.name(), request.version());
        String storedSlug = result.space().slug();
        var view = spaces.view(actor, storedSlug);
        if (result.created()) {
            return ResponseEntity.created(SpaceResponse.location(storedSlug)).body(SpaceResponse.from(view));
        }
        return ResponseEntity.ok(SpaceResponse.from(view));
    }
}
