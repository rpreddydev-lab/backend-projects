package com.eventsourcing.web;

import com.eventsourcing.dto.*;
import com.eventsourcing.service.AccountService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/accounts")
@RequiredArgsConstructor
public class AccountController {

    private final AccountService accountService;

    /** Open a new bank account — emits ACCOUNT_OPENED event. */
    @PostMapping
    public ResponseEntity<AccountResponse> openAccount(@Valid @RequestBody OpenAccountRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(accountService.openAccount(request));
    }

    /** Deposit money — emits MONEY_DEPOSITED event. */
    @PostMapping("/{id}/deposit")
    public ResponseEntity<AccountResponse> deposit(
            @PathVariable String id,
            @Valid @RequestBody MoneyRequest request) {
        return ResponseEntity.ok(accountService.deposit(id, request));
    }

    /** Withdraw money — emits MONEY_WITHDRAWN event. */
    @PostMapping("/{id}/withdraw")
    public ResponseEntity<AccountResponse> withdraw(
            @PathVariable String id,
            @Valid @RequestBody MoneyRequest request) {
        return ResponseEntity.ok(accountService.withdraw(id, request));
    }

    /** Close account — emits ACCOUNT_CLOSED event. */
    @PostMapping("/{id}/close")
    public ResponseEntity<AccountResponse> close(
            @PathVariable String id,
            @RequestParam(defaultValue = "Requested by customer") String reason) {
        return ResponseEntity.ok(accountService.closeAccount(id, reason));
    }

    /** Get current account state from projection (fast read). */
    @GetMapping("/{id}")
    public ResponseEntity<AccountResponse> getAccount(@PathVariable String id) {
        return ResponseEntity.ok(accountService.getAccount(id));
    }

    /**
     * Replay all events for an account — returns the full event history.
     * This is the core Event Sourcing feature: full audit trail.
     */
    @GetMapping("/{id}/events")
    public ResponseEntity<List<EventResponse>> getEventHistory(@PathVariable String id) {
        return ResponseEntity.ok(accountService.getEventHistory(id));
    }
}
