package com.skillswap.repository;
import com.skillswap.entity.Category;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;
public interface CategoryRepository extends JpaRepository<Category,Long> {
    List<Category> findByActiveTrueOrderByNameAsc();
    Optional<Category> findByIdAndActiveTrue(Long id);
    Optional<Category> findByNormalizedName(String name);
}
