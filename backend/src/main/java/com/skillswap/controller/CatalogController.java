package com.skillswap.controller;
import com.skillswap.dto.*;
import com.skillswap.service.SkillManagementService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.constraints.*;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController @Validated @SecurityRequirement(name="bearerAuth")
public class CatalogController {
    private final SkillManagementService service;
    public CatalogController(SkillManagementService service) { this.service=service; }
    @GetMapping("/api/categories") @Operation(summary="Browse active skill categories")
    public List<CatalogCategory> categories() { return service.categories(); }
    @GetMapping("/api/categories/{id}") @Operation(summary="Read an active category")
    public CatalogCategory category(@PathVariable @Positive long id) { return service.category(id); }
    @GetMapping("/api/skills") @Operation(summary="Search active catalog skills by name and category")
    public PageResponse<CatalogSkill> skills(@RequestParam(defaultValue="") @Size(max=100) String q,
        @RequestParam(required=false) @Positive Long categoryId,@RequestParam(defaultValue="0") @Min(0) int page,
        @RequestParam(defaultValue="20") @Min(1) @Max(100) int size,@RequestParam(defaultValue="name") String sort,
        @RequestParam(defaultValue="ASC") Sort.Direction direction) {
        return service.catalog(q,categoryId,new PageParameters(page,size,sort,direction));
    }
    @GetMapping("/api/skills/{id}") @Operation(summary="Read an active catalog skill")
    public CatalogSkill skill(@PathVariable @Positive long id) { return service.catalogSkill(id); }
}
