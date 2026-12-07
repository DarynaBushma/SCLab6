package org.example.sclab6.expense.repository;

import java.util.List;
import org.example.sclab6.expense.entity.CategoryEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CategoryRepository extends JpaRepository<CategoryEntity, Long> {

    @Query("""
            SELECT c FROM CategoryEntity c
            WHERE c.global = true OR c.userId = :userId
            ORDER BY c.id ASC
            """)
    List<CategoryEntity> findVisibleForUser(@Param("userId") Long userId);
}
