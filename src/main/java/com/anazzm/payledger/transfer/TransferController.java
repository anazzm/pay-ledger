package com.anazzm.payledger.transfer;

import com.anazzm.payledger.security.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/transfers")
public class TransferController {

    private final TransferService transfers;

    TransferController(TransferService transfers) {
        this.transfers = transfers;
    }

    @PostMapping
    ResponseEntity<TransferResponse> pay(@AuthenticationPrincipal Jwt jwt,
            @RequestHeader(IdempotencyKey.HEADER) @IdempotencyKey String idempotencyKey,
            @Valid @RequestBody TransferRequest request) {
        return respond(transfers.pay(CurrentUser.id(jwt), idempotencyKey, request));
    }

    @GetMapping("/{reference}")
    TransferResponse find(@AuthenticationPrincipal Jwt jwt, @PathVariable String reference) {
        return transfers.find(CurrentUser.id(jwt), CurrentUser.isStaff(jwt), reference);
    }

    /** 201 when money moved, 200 when an earlier result is being repeated. */
    public static ResponseEntity<TransferResponse> respond(TransferResult result) {
        return ResponseEntity.status(result.replayed() ? HttpStatus.OK : HttpStatus.CREATED)
                .header(IdempotencyKey.REPLAYED_HEADER, Boolean.toString(result.replayed()))
                .body(result.transfer());
    }
}
