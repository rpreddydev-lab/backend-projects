package com.eventsourcing.service;

import com.eventsourcing.domain.*;
import com.eventsourcing.dto.*;
import com.eventsourcing.exception.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Account command service — handles all write operations.
 *
 * <p>Core Event Sourcing pattern:</p>
 * <ol>
 *   <li>Load aggregate by replaying events from the store</li>
 *   <li>Validate business rules against current aggregate state</li>
 *   <li>Append new event to the store</li>
 *   <li>Update the read-model projection</li>
 * </ol>
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class AccountService {

    private final AccountEventRepository eventRepository;
    private final AccountProjectionRepository projectionRepository;

    // ──────────────────────────────────────────────
    // Commands
    // ──────────────────────────────────────────────

    public AccountResponse openAccount(OpenAccountRequest request) {
        String accountId = UUID.randomUUID().toString();
        AccountOpenedPayload payload = new AccountOpenedPayload(
                request.getOwnerName(), request.getInitialDeposit());

        AccountEvent event = AccountEvent.builder()
                .aggregateId(accountId)
                .eventType("ACCOUNT_OPENED")
                .payload(AccountEvent.toJson(payload))
                .sequenceNo(1L)
                .build();
        eventRepository.save(event);

        Account account = rehydrate(accountId);
        updateProjection(account);
        log.info("Account {} opened for {}", accountId, request.getOwnerName());
        return toResponse(account);
    }

    public AccountResponse deposit(String accountId, MoneyRequest request) {
        Account account = rehydrate(accountId);
        if (!account.isActive()) throw new AccountClosedException(accountId);

        long nextSeq = eventRepository.findMaxSequenceNo(accountId) + 1;
        MoneyDepositedPayload payload = new MoneyDepositedPayload(
                request.getAmount(), request.getDescription());

        AccountEvent event = AccountEvent.builder()
                .aggregateId(accountId)
                .eventType("MONEY_DEPOSITED")
                .payload(AccountEvent.toJson(payload))
                .sequenceNo(nextSeq)
                .build();
        eventRepository.save(event);

        account.apply(event);
        updateProjection(account);
        log.info("Deposited {} to account {}", request.getAmount(), accountId);
        return toResponse(account);
    }

    public AccountResponse withdraw(String accountId, MoneyRequest request) {
        Account account = rehydrate(accountId);
        if (!account.isActive()) throw new AccountClosedException(accountId);
        if (account.getBalance().compareTo(request.getAmount()) < 0) {
            throw new InsufficientFundsException(accountId);
        }

        long nextSeq = eventRepository.findMaxSequenceNo(accountId) + 1;
        MoneyWithdrawnPayload payload = new MoneyWithdrawnPayload(
                request.getAmount(), request.getDescription());

        AccountEvent event = AccountEvent.builder()
                .aggregateId(accountId)
                .eventType("MONEY_WITHDRAWN")
                .payload(AccountEvent.toJson(payload))
                .sequenceNo(nextSeq)
                .build();
        eventRepository.save(event);

        account.apply(event);
        updateProjection(account);
        log.info("Withdrew {} from account {}", request.getAmount(), accountId);
        return toResponse(account);
    }

    public AccountResponse closeAccount(String accountId, String reason) {
        Account account = rehydrate(accountId);
        if (!account.isActive()) throw new AccountClosedException(accountId);

        long nextSeq = eventRepository.findMaxSequenceNo(accountId) + 1;
        AccountClosedPayload payload = new AccountClosedPayload(reason);

        AccountEvent event = AccountEvent.builder()
                .aggregateId(accountId)
                .eventType("ACCOUNT_CLOSED")
                .payload(AccountEvent.toJson(payload))
                .sequenceNo(nextSeq)
                .build();
        eventRepository.save(event);

        account.apply(event);
        updateProjection(account);
        log.info("Account {} closed. Reason: {}", accountId, reason);
        return toResponse(account);
    }

    // ──────────────────────────────────────────────
    // Queries
    // ──────────────────────────────────────────────

    @Transactional(readOnly = true)
    public AccountResponse getAccount(String accountId) {
        AccountProjection projection = projectionRepository.findById(accountId)
                .orElseThrow(() -> new AccountNotFoundException(accountId));
        return AccountResponse.builder()
                .id(projection.getId())
                .ownerName(projection.getOwnerName())
                .balance(projection.getBalance())
                .status(projection.getStatus())
                .version(projection.getVersion())
                .build();
    }

    @Transactional(readOnly = true)
    public List<EventResponse> getEventHistory(String accountId) {
        if (!eventRepository.existsByAggregateId(accountId)) {
            throw new AccountNotFoundException(accountId);
        }
        return eventRepository.findByAggregateIdOrderBySequenceNoAsc(accountId)
                .stream()
                .map(e -> EventResponse.builder()
                        .id(e.getId())
                        .aggregateId(e.getAggregateId())
                        .eventType(e.getEventType())
                        .payload(e.getPayload())
                        .sequenceNo(e.getSequenceNo())
                        .occurredAt(e.getOccurredAt())
                        .build())
                .toList();
    }

    /**
     * Rebuild (rehydrate) an Account aggregate from scratch by replaying all events.
     * This is the core Event Sourcing mechanism.
     */
    @Transactional(readOnly = true)
    public Account rehydrate(String accountId) {
        List<AccountEvent> events = eventRepository
                .findByAggregateIdOrderBySequenceNoAsc(accountId);
        if (events.isEmpty()) {
            throw new AccountNotFoundException(accountId);
        }
        Account account = new Account();
        events.forEach(account::apply);
        return account;
    }

    // ──────────────────────────────────────────────
    // Helpers
    // ──────────────────────────────────────────────

    private void updateProjection(Account account) {
        AccountProjection projection = AccountProjection.builder()
                .id(account.getId())
                .ownerName(account.getOwnerName())
                .balance(account.getBalance())
                .status(account.getStatus())
                .version(account.getVersion())
                .build();
        projectionRepository.save(projection);
    }

    private AccountResponse toResponse(Account account) {
        return AccountResponse.builder()
                .id(account.getId())
                .ownerName(account.getOwnerName())
                .balance(account.getBalance())
                .status(account.getStatus())
                .version(account.getVersion())
                .build();
    }
}
