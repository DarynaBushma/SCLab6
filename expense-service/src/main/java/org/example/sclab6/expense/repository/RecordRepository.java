package org.example.sclab6.expense.repository;

import java.util.List;
import org.example.sclab6.expense.entity.RecordEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RecordRepository extends JpaRepository<RecordEntity, Long> {

    @Query("""
            SELECT r FROM RecordEntity r
            WHERE (:userId IS NULL OR r.userId = :userId)
              AND (:categoryId IS NULL OR r.category.id = :categoryId)
            ORDER BY r.id ASC
            """)
    List<RecordEntity> filterRecords(
            @Param("userId") Long userId,
            @Param("categoryId") Long categoryId
    );
}
