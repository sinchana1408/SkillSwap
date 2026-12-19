package com.skillswap.dto;
import java.time.LocalDateTime;
public record CatalogSkill(Long id,String name,CatalogCategory category,String description,boolean active,LocalDateTime createdAt) {}
