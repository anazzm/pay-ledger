package com.anazzm.payledger.wallet;

import com.anazzm.payledger.common.PageResponse;
import com.anazzm.payledger.ledger.EntryDirection;
import com.anazzm.payledger.ledger.LedgerService;
import com.anazzm.payledger.ledger.StatementEntry;
import com.anazzm.payledger.security.CurrentUser;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.LocalDate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/wallets")
class WalletController {

    private final WalletService wallets;
    private final LedgerService ledger;

    WalletController(WalletService wallets, LedgerService ledger) {
        this.wallets = wallets;
        this.ledger = ledger;
    }

    @GetMapping("/me")
    WalletResponse mine(@AuthenticationPrincipal Jwt jwt) {
        return wallets.summary(CurrentUser.id(jwt));
    }

    /** Dates are whole days in India (IST) and both ends are included. */
    @GetMapping("/me/entries")
    PageResponse<StatementEntry> entries(@AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) EntryDirection direction,
            @RequestParam(required = false) LocalDate from,
            @RequestParam(required = false) LocalDate to,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "Must be 0 or more.") int page,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = "Must be 1 or more.")
            @Max(value = 100, message = "Must be 100 or less.") int size) {
        return ledger.statement(CurrentUser.id(jwt), direction, from, to, page, size);
    }

    @GetMapping("/{walletNumber}/recipient")
    RecipientResponse recipient(@PathVariable String walletNumber) {
        return wallets.recipient(walletNumber);
    }
}
