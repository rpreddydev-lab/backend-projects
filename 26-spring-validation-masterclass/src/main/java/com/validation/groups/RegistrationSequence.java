package com.validation.groups;

import jakarta.validation.GroupSequence;
import jakarta.validation.groups.Default;

/**
 * @GroupSequence — defines the order in which validation groups are applied.
 *
 * First validate Default (built-in constraints), then OnCreate-specific rules.
 * If Default fails, OnCreate is NOT executed (fail-fast phase ordering).
 *
 * Usage:
 *   @Validated(RegistrationSequence.class)
 */
@GroupSequence({Default.class, OnCreate.class})
public interface RegistrationSequence {}
