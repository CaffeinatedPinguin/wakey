package dev.wakey.spaces.web;

import dev.wakey.spaces.SpaceMembers;
import dev.wakey.spaces.SpaceReader;
import dev.wakey.spaces.SpaceWriter;
import dev.wakey.web.ApiProperties;
import dev.wakey.web.paging.CursorPage;
import dev.wakey.web.paging.PageQuery;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The HTTP adapter for every membership operation of a space. */
@RestController
@RequestMapping(path = SpacesHttp.MEMBERS_PATH)
@RequiredArgsConstructor
final class SpaceMembersController {

    private final SpaceMembers members;

    private final ApiProperties apiProperties;

    @ListSpaceMembersOperation
    CursorPage<SpaceMemberResponse> listSpaceMembers(@Valid PageQuery page, SpaceReader reader) {
        int pageSize = page.pageSize(apiProperties);
        var after = SpacesHttp.afterMember(page.cursor());
        var rows = members.listMembers(reader.space(), after, pageSize + 1);
        return CursorPage.of(rows, pageSize, SpacesHttp::memberSortKey, SpaceMemberResponse::from);
    }

    @AddSpaceMemberOperation
    ResponseEntity<SpaceMemberResponse> addSpaceMember(
            SpaceWriter writer, @Valid @RequestBody AddSpaceMemberRequest request) {
        var result = members.addMember(writer.space(), request.toMember(), writer.actor());
        var response = SpaceMemberResponse.from(result.member());
        if (result.created()) {
            return ResponseEntity.status(HttpStatus.CREATED).body(response);
        }
        return ResponseEntity.ok(response);
    }

    @ChangeSpaceMemberRoleOperation
    void changeSpaceMemberRole(
            SpaceWriter writer,
            @Valid @ParameterObject SpaceMemberQuery member,
            @Valid @RequestBody ChangeSpaceMemberRoleRequest request) {
        var memberId = member.toId();
        members.changeRole(writer.space(), request.toMember(memberId), writer.actor());
    }

    @RemoveSpaceMemberOperation
    void removeSpaceMember(SpaceWriter writer, @Valid @ParameterObject SpaceMemberQuery member) {
        members.removeMember(writer.space(), member.toId(), writer.actor());
    }
}
