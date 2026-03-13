package com.reportmaster.repository;

import com.reportmaster.domain.SalesRecord;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface SalesRecordRepository extends JpaRepository<SalesRecord, Long> {

    Page<SalesRecord> findByCategory(String category, Pageable pageable);

    Page<SalesRecord> findByRegion(String region, Pageable pageable);

    @Query("SELECT s FROM SalesRecord s WHERE " +
           "(:category IS NULL OR s.category = :category) AND " +
           "(:region IS NULL OR s.region = :region) AND " +
           "(:channel IS NULL OR s.channel = :channel) AND " +
           "(:from IS NULL OR s.saleDate >= :from) AND " +
           "(:to IS NULL OR s.saleDate <= :to)")
    Page<SalesRecord> findWithFilters(@Param("category") String category,
                                      @Param("region") String region,
                                      @Param("channel") String channel,
                                      @Param("from") LocalDate from,
                                      @Param("to") LocalDate to,
                                      Pageable pageable);

    @Query("SELECT DISTINCT s.category FROM SalesRecord s ORDER BY s.category")
    List<String> findAllCategories();
}
