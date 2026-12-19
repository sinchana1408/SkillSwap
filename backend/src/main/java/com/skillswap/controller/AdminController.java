package com.skillswap.controller;
import com.skillswap.dto.*;
import com.skillswap.dto.AdminDtos.*;
import com.skillswap.service.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/admin") @PreAuthorize("hasRole('ADMIN')")
@SecurityRequirement(name="bearerAuth")
public class AdminController {
    private final AdminQueryService queries; private final AdminCommandService commands;
    public AdminController(AdminQueryService q,AdminCommandService c){queries=q;commands=c;}
    private long actor(Jwt jwt){return Long.parseLong(jwt.getSubject());}
    @GetMapping("/dashboard") @Operation(summary="Current platform totals and activity in a UTC date window")
    public Dashboard dashboard(@RequestParam(required=false) String preset,@RequestParam(required=false) LocalDate from,
        @RequestParam(required=false) LocalDate until){return queries.dashboard(queries.window(preset,from,until));}
    @GetMapping("/analytics/{type}") @Operation(summary="Privacy-preserving aggregate analytics")
    public Analytics analytics(@PathVariable String type,@RequestParam(required=false) String preset,
        @RequestParam(required=false) LocalDate from,@RequestParam(required=false) LocalDate until){
        return queries.analytics(type,queries.window(preset,from,until));
    }
    @GetMapping({"/users","/categories","/skills","/exchanges","/sessions","/reviews","/reports","/announcements","/audit-logs"})
    @Operation(summary="List administrative records with validated filters and pagination")
    public PageResponse<Map<String,Object>> list(HttpServletRequest request,
        @RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size,
        @RequestParam(defaultValue="createdAt") String sort,@RequestParam(defaultValue="DESC") String direction,
        @RequestParam(required=false) String q,@RequestParam(required=false) String status,
        @RequestParam(required=false) String role,@RequestParam(required=false) Long category,
        @RequestParam(required=false) Long skill,@RequestParam(required=false) LocalDate from,
        @RequestParam(required=false) LocalDate until,@RequestParam(required=false) String targetType,
        @RequestParam(required=false) Long targetId,@RequestParam(required=false) String type,
        @RequestParam(required=false) String reason){
        String path=request.getRequestURI();
        String resource=path.substring(path.lastIndexOf('/')+1);
        return queries.list(resource,page,size,sort,direction,q,status,role,category,skill,from,until,targetType,targetId,type,reason);
    }
    @GetMapping("/users/{id}") public Map<String,Object> user(@PathVariable long id){return queries.account(id);}
    @PatchMapping("/users/{id}/suspend") public void suspend(@AuthenticationPrincipal Jwt jwt,@PathVariable long id,
        @Valid @RequestBody Reason reason){commands.accountStatus(actor(jwt),id,false,reason.reason());}
    @PatchMapping("/users/{id}/reactivate") public void reactivate(@AuthenticationPrincipal Jwt jwt,@PathVariable long id){
        commands.accountStatus(actor(jwt),id,true,null);
    }
    @PostMapping("/categories") public AdminCommandService.CatalogView category(@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody Catalog input){
        return commands.saveCategory(actor(jwt),null,input);
    }
    @PutMapping("/categories/{id}") public AdminCommandService.CatalogView category(@AuthenticationPrincipal Jwt jwt,
        @PathVariable long id,@Valid @RequestBody Catalog input){return commands.saveCategory(actor(jwt),id,input);}
    @PatchMapping("/categories/{id}/status") public AdminCommandService.CatalogView categoryStatus(@AuthenticationPrincipal Jwt jwt,
        @PathVariable long id,@Valid @RequestBody Status input){return commands.categoryStatus(actor(jwt),id,input.active());}
    @PostMapping("/skills") public AdminCommandService.CatalogView skill(@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody Catalog input){
        return commands.saveSkill(actor(jwt),null,input);
    }
    @PutMapping("/skills/{id}") public AdminCommandService.CatalogView skill(@AuthenticationPrincipal Jwt jwt,@PathVariable long id,
        @Valid @RequestBody Catalog input){return commands.saveSkill(actor(jwt),id,input);}
    @PatchMapping("/skills/{id}/status") public AdminCommandService.CatalogView skillStatus(@AuthenticationPrincipal Jwt jwt,
        @PathVariable long id,@Valid @RequestBody Status input){return commands.skillStatus(actor(jwt),id,input.active());}
    @GetMapping("/reports/{id}") public AdminCommandService.ReportView report(@AuthenticationPrincipal Jwt jwt,@PathVariable long id){
        return commands.reportDetails(actor(jwt),id);
    }
    @PatchMapping("/reports/{id}/assign") public AdminCommandService.ReportView assign(@AuthenticationPrincipal Jwt jwt,@PathVariable long id,
        @Valid @RequestBody Assignment input){return commands.assign(actor(jwt),id,input.adminId());}
    @PatchMapping("/reports/{id}/start-review") public AdminCommandService.ReportView start(@AuthenticationPrincipal Jwt jwt,@PathVariable long id){
        return commands.start(actor(jwt),id);
    }
    @PatchMapping("/reports/{id}/notes") public AdminCommandService.ReportView note(@AuthenticationPrincipal Jwt jwt,@PathVariable long id,
        @Valid @RequestBody Notes input){return commands.note(actor(jwt),id,input.notes());}
    @PatchMapping("/reports/{id}/resolve") public AdminCommandService.ReportView resolve(@AuthenticationPrincipal Jwt jwt,@PathVariable long id,
        @Valid @RequestBody Resolution input){return commands.resolve(actor(jwt),id,input,false);}
    @PatchMapping("/reports/{id}/dismiss") public AdminCommandService.ReportView dismiss(@AuthenticationPrincipal Jwt jwt,@PathVariable long id,
        @Valid @RequestBody Resolution input){return commands.resolve(actor(jwt),id,input,true);}
    @GetMapping("/reviews/{id}") public Map<String,Object> review(@AuthenticationPrincipal Jwt jwt,@PathVariable long id){
        return commands.reviewDetails(actor(jwt),id);
    }
    @PatchMapping({"/reviews/{id}/approve","/reviews/{id}/restore"}) public void restore(@AuthenticationPrincipal Jwt jwt,@PathVariable long id,
        @Valid @RequestBody Reason input){commands.moderateReview(actor(jwt),id,true,input.reason());}
    @PatchMapping("/reviews/{id}/hide") public void hide(@AuthenticationPrincipal Jwt jwt,@PathVariable long id,
        @Valid @RequestBody Reason input){commands.moderateReview(actor(jwt),id,false,input.reason());}
    @PatchMapping("/exchanges/{id}/cancel") public void cancelExchange(@AuthenticationPrincipal Jwt jwt,@PathVariable long id,
        @Valid @RequestBody Reason input){commands.cancelExchange(actor(jwt),id,input.reason());}
    @PatchMapping("/sessions/{id}/cancel") public void cancelSession(@AuthenticationPrincipal Jwt jwt,@PathVariable long id,
        @Valid @RequestBody Reason input){commands.cancelSession(actor(jwt),id,input.reason());}
}

