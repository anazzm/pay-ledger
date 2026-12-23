package com.anazzm.payledger.config;

import com.anazzm.payledger.auth.AuthService;
import com.anazzm.payledger.auth.RegisterRequest;
import com.anazzm.payledger.common.Times;
import com.anazzm.payledger.transfer.TransferRequest;
import com.anazzm.payledger.transfer.TransferService;
import com.anazzm.payledger.user.Role;
import com.anazzm.payledger.user.User;
import com.anazzm.payledger.user.UserRepository;
import com.anazzm.payledger.wallet.WalletService;
import java.math.BigDecimal;
import java.time.Clock;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.util.Assert;

/** Fills an empty database with accounts to try out. Active only with the "demo" profile. */
@Component
@Profile("demo")
class DemoDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

    private final UserRepository users;
    private final AuthService auth;
    private final WalletService wallets;
    private final TransferService transfers;
    private final PasswordEncoder passwords;
    private final Clock clock;
    private final String userPassword;
    private final String staffPassword;

    DemoDataSeeder(UserRepository users, AuthService auth, WalletService wallets,
            TransferService transfers, PasswordEncoder passwords, Clock clock,
            @Value("${app.demo.user-password}") String userPassword,
            @Value("${app.demo.staff-password}") String staffPassword) {
        this.users = users;
        this.auth = auth;
        this.wallets = wallets;
        this.transfers = transfers;
        this.passwords = passwords;
        this.clock = clock;
        this.userPassword = userPassword;
        this.staffPassword = staffPassword;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (users.existsByEmail("admin@payledger.test")) {
            return;
        }
        Assert.hasText(userPassword, "Set DEMO_USER_PASSWORD to use the demo profile");
        Assert.hasText(staffPassword, "Set DEMO_STAFF_PASSWORD to use the demo profile");

        long asha = customer("Asha Menon", "asha@payledger.test");
        long ravi = customer("Ravi Iyer", "ravi@payledger.test");
        long adminId = staff("Demo Admin", "admin@payledger.test", Role.ADMIN);
        staff("Demo Support", "support@payledger.test", Role.SUPPORT);

        deposit(adminId, asha, "25000.00", "Opening deposit");
        deposit(adminId, ravi, "8000.00", "Opening deposit");
        pay(asha, ravi, "1250.00", "Rent share");
        pay(ravi, asha, "340.50", "Dinner");
        pay(asha, ravi, "499.00", "Broadband bill");
        pay(asha, ravi, "75.00", "Auto fare");
        pay(ravi, asha, "2100.00", "Train tickets");
        log.info("demo.seeded users=4");
    }

    private long customer(String name, String email) {
        return auth.register(new RegisterRequest(name, email, userPassword)).response().user().id();
    }

    private long staff(String name, String email, Role role) {
        return users.save(new User(email, passwords.encode(staffPassword), name, role, Times.now(clock))).getId();
    }

    private void deposit(long adminId, long userId, String amount, String note) {
        transfers.deposit(adminId, UUID.randomUUID().toString(), request(userId, amount, note));
    }

    private void pay(long fromUserId, long toUserId, String amount, String note) {
        transfers.pay(fromUserId, UUID.randomUUID().toString(), request(toUserId, amount, note));
    }

    private TransferRequest request(long toUserId, String amount, String note) {
        return new TransferRequest(wallets.summary(toUserId).walletNumber(), new BigDecimal(amount), note);
    }
}
