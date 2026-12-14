package pl.lumogo.backend.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pl.lumogo.backend.dto.ActivityLogDto;
import pl.lumogo.backend.service.ActivityLogService;

import java.util.List;

@RestController
@RequestMapping("/api/activities")
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Activities", description = "Dziennik wykonanych aktywności")
public class ActivityController {

    private final ActivityLogService activityLogService;

    public ActivityController(ActivityLogService activityLogService) {
        this.activityLogService = activityLogService;
    }

    @GetMapping
    @Operation(summary = "Lista wykonanych aktywności użytkownika")
    public List<ActivityLogDto> list(@Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt) {
        return activityLogService.list(jwt.getSubject());
    }

    @PostMapping
    @Operation(summary = "Zaloguj wykonaną aktywność z przycisku plus")
    @ApiResponse(responseCode = "201", description = "Aktywność zapisana")
    @ApiResponse(responseCode = "400", description = "Nieprawidłowe dane")
    public ResponseEntity<ActivityLogDto> create(@Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt,
                                                 @RequestBody ActivityLogDto.Create request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(activityLogService.create(jwt.getSubject(), request));
    }
}
