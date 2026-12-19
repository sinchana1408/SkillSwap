package com.skillswap.controller;
import com.skillswap.dto.*;
import com.skillswap.service.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/admin/announcements") @SecurityRequirement(name="bearerAuth")
@PreAuthorize("hasRole('ADMIN')")
public class AnnouncementController {
    private final AnnouncementService legacy; private final AdminAnnouncementService service;
    public AnnouncementController(AnnouncementService l,AdminAnnouncementService s){legacy=l;service=s;}
    private long actor(Jwt jwt){return Long.parseLong(jwt.getSubject());}
    @PostMapping @Operation(summary="Create a draft or publish a predefined announcement")
    public Object create(@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody AnnouncementInput input){
        if(input.kind()!=null)return Map.of("id",legacy.publish(actor(jwt),new AnnouncementRequest(input.requestKey(),input.kind())));
        return service.create(actor(jwt),input.draft());
    }
    @PutMapping("/{id}") public AdminAnnouncementService.View edit(@AuthenticationPrincipal Jwt jwt,@PathVariable long id,
            @Valid @RequestBody AdminDtos.Announcement input){return service.edit(actor(jwt),id,input);}
    @PatchMapping("/{id}/publish") public AdminAnnouncementService.View publish(@AuthenticationPrincipal Jwt jwt,@PathVariable long id){
        return service.publish(actor(jwt),id);
    }
    @PatchMapping("/{id}/archive") public AdminAnnouncementService.View archive(@AuthenticationPrincipal Jwt jwt,@PathVariable long id){
        return service.archive(actor(jwt),id);
    }
}

