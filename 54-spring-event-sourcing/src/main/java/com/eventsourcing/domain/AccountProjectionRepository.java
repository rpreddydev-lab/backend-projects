package com.eventsourcing.domain;

import org.springframework.data.jpa.repository.JpaRepository;

public interface AccountProjectionRepository extends JpaRepository<AccountProjection, String> {}
