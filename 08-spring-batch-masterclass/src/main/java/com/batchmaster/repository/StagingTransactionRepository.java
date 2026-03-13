package com.batchmaster.repository;

import com.batchmaster.domain.StagingTransaction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface StagingTransactionRepository extends JpaRepository<StagingTransaction, Long> {

    Optional<StagingTransaction> findByReferenceNumber(String referenceNumber);

    List<StagingTransaction> findByProcessedFalse();

    Page<StagingTransaction> findByProcessedFalse(Pageable pageable);

    List<StagingTransaction> findByProcessedTrue();

    long countByProcessed(boolean processed);

    @Modifying
    @Query("UPDATE StagingTransaction s SET s.processed = true WHERE s.id = :id")
    int markProcessed(@Param("id") Long id);

    @Modifying
    @Query("UPDATE StagingTransaction s SET s.processed = true, s.errorMessage = :error WHERE s.id = :id")
    int markFailed(@Param("id") Long id, @Param("error") String error);

    @Modifying
    @Query("DELETE FROM StagingTransaction s WHERE s.processed = true")
    int deleteProcessed();
}
