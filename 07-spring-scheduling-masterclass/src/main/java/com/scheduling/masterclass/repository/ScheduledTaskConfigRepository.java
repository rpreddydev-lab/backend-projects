package com.scheduling.masterclass.repository;

import com.scheduling.masterclass.domain.ScheduledTaskConfig;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ScheduledTaskConfigRepository extends JpaRepository<ScheduledTaskConfig, Long> {

    Optional<ScheduledTaskConfig> findByTaskName(String taskName);

    List<ScheduledTaskConfig> findByEnabled(boolean enabled);

    boolean existsByTaskName(String taskName);
}
