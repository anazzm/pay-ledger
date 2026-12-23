package com.anazzm.payledger.wallet;

import com.anazzm.payledger.common.ApiException;
import com.anazzm.payledger.common.ErrorCode;
import com.anazzm.payledger.common.Times;
import com.anazzm.payledger.user.User;
import java.security.SecureRandom;
import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WalletService {

    private static final long NUMBER_SPACE = 10_000_000_000L;

    private final WalletRepository wallets;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    WalletService(WalletRepository wallets, Clock clock) {
        this.wallets = wallets;
        this.clock = clock;
    }

    @Transactional
    public Wallet open(User owner) {
        String number;
        do {
            number = "PL%010d".formatted(random.nextLong(NUMBER_SPACE));
        } while (wallets.findIdByNumber(number).isPresent());
        return wallets.save(new Wallet(number, owner, Times.now(clock)));
    }

    @Transactional(readOnly = true)
    public WalletResponse summary(long ownerId) {
        return wallets.findSummaryByOwnerId(ownerId).orElseThrow(WalletService::noWallet);
    }

    /** Lets a sender check who they are paying without exposing the full name. */
    @Transactional(readOnly = true)
    public RecipientResponse recipient(String walletNumber) {
        return wallets.findOwnerName(walletNumber)
                .map(name -> new RecipientResponse(walletNumber, shorten(name)))
                .orElseThrow(() -> new ApiException(ErrorCode.RECIPIENT_NOT_FOUND, "No wallet has this number."));
    }

    public static ApiException noWallet() {
        return new ApiException(ErrorCode.WALLET_NOT_FOUND, "This account has no wallet.");
    }

    /** "Bina Kumari Nair" becomes "Bina N." */
    static String shorten(String fullName) {
        String[] parts = fullName.strip().split("\\s+");
        return parts.length == 1 ? parts[0] : parts[0] + " " + parts[parts.length - 1].charAt(0) + ".";
    }
}
