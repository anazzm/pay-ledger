package com.anazzm.payledger.admin;

import com.anazzm.payledger.audit.AuditEntryResponse;
import com.anazzm.payledger.audit.AuditService;
import com.anazzm.payledger.common.PageResponse;
import com.anazzm.payledger.ledger.LedgerIntegrity;
import com.anazzm.payledger.ledger.LedgerService;
import com.anazzm.payledger.security.CurrentUser;
import com.anazzm.payledger.transfer.IdempotencyKey;
import com.anazzm.payledger.transfer.TransferController;
import com.anazzm.payledger.transfer.TransferRequest;
import com.anazzm.payledger.transfer.TransferResponse;
import com.anazzm.payledger.transfer.TransferService;
import com.anazzm.payledger.transfer.TransferStatus;
import com.anazzm.payledger.transfer.TransferType;
import com.anazzm.payledger.user.UserResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** SUPPORT may call the GET endpoints; everything else needs ADMIN. SecurityConfig enforces it. */
@RestController
@RequestMapping("/api/v1/admin")
class AdminController {

    private static final String PAGE_MESSAGE = "Must be 0 or more.";
    private static final String SIZE_MESSAGE = "Must be between 1 and 100.";

    private final AdminService admin;
    private final TransferService transfers;
    private final LedgerService ledger;
    private final AuditService audit;

    AdminController(AdminService admin, TransferService transfers, LedgerService ledger, AuditService audit) {
        this.admin = admin;
        this.transfers = transfers;
        this.ledger = ledger;
        this.audit = audit;
    }

    @GetMapping("/users")
    PageResponse<AdminUserResponse> users(@RequestParam(defaultValue = "") String query,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = PAGE_MESSAGE) int page,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = SIZE_MESSAGE)
            @Max(value = 100, message = SIZE_MESSAGE) int size) {
        return admin.searchUsers(query, page, size);
    }

    @GetMapping("/transfers")
    PageResponse<TransferResponse> transfers(@RequestParam(required = false) TransferType type,
            @RequestParam(required = false) TransferStatus status,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = PAGE_MESSAGE) int page,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = SIZE_MESSAGE)
            @Max(value = 100, message = SIZE_MESSAGE) int size) {
        return transfers.search(type, status, page, size);
    }

    @GetMapping("/audit-log")
    PageResponse<AuditEntryResponse> auditLog(
            @RequestParam(defaultValue = "0") @Min(value = 0, message = PAGE_MESSAGE) int page,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = SIZE_MESSAGE)
            @Max(value = 100, message = SIZE_MESSAGE) int size) {
        return audit.latest(page, size);
    }

    @GetMapping("/ledger/integrity")
    LedgerIntegrity integrity() {
        return ledger.checkIntegrity();
    }

    @PostMapping("/deposits")
    ResponseEntity<TransferResponse> deposit(@AuthenticationPrincipal Jwt jwt,
            @RequestHeader(IdempotencyKey.HEADER) @IdempotencyKey String idempotencyKey,
            @Valid @RequestBody TransferRequest request) {
        return TransferController.respond(transfers.deposit(CurrentUser.id(jwt), idempotencyKey, request));
    }

    @PostMapping("/transfers/{reference}/reversal")
    @ResponseStatus(HttpStatus.CREATED)
    TransferResponse reverse(@AuthenticationPrincipal Jwt jwt, @PathVariable String reference,
            @Valid @RequestBody ReversalRequest request) {
        return transfers.reverse(CurrentUser.id(jwt), reference, request.reason());
    }

    @PatchMapping("/wallets/{walletNumber}/status")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void changeWalletStatus(@AuthenticationPrincipal Jwt jwt, @PathVariable String walletNumber,
            @Valid @RequestBody WalletStatusRequest request) {
        admin.changeWalletStatus(CurrentUser.id(jwt), walletNumber, request.status(), request.reason());
    }

    @PatchMapping("/users/{userId}/role")
    UserResponse changeRole(@AuthenticationPrincipal Jwt jwt, @PathVariable long userId,
            @Valid @RequestBody RoleRequest request) {
        return admin.changeRole(CurrentUser.id(jwt), userId, request.role());
    }
}
