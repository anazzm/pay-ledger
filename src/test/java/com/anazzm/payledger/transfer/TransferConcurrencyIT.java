package com.anazzm.payledger.transfer;

import static org.assertj.core.api.Assertions.assertThat;

import com.anazzm.payledger.common.ApiException;
import com.anazzm.payledger.common.ErrorCode;
import com.anazzm.payledger.support.IntegrationTest;
import com.anazzm.payledger.user.Role;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** Real threads and real row locks. These tests fail if the locking or the unique key is removed. */
@Timeout(60)
class TransferConcurrencyIT extends IntegrationTest {

    private static final int THREADS = 16;

    private final ExecutorService pool = Executors.newFixedThreadPool(THREADS);

    @AfterEach
    void stopThreads() {
        pool.shutdownNow();
    }

    @Test
    void simultaneousPaymentsNeverOverdrawAWallet() throws Exception {
        Account asha = customerWith("100.00");
        Account ravi = customer();

        List<Object> results = race(40, i -> () -> transfers.pay(asha.id(), key(), request(ravi, "10.00")));

        assertThat(results).filteredOn(TransferResult.class::isInstance).hasSize(10);
        assertThat(results).filteredOn(ApiException.class::isInstance).hasSize(30)
                .allSatisfy(e -> assertThat(((ApiException) e).getCode()).isEqualTo(ErrorCode.INSUFFICIENT_FUNDS));
        assertThat(balanceOf(asha)).isEqualByComparingTo("0.00");
        assertThat(balanceOf(ravi)).isEqualByComparingTo("100.00");
    }

    @Test
    void simultaneousRetriesOfOnePaymentMoveMoneyOnce() throws Exception {
        Account asha = customerWith("100.00");
        Account ravi = customer();
        String key = key();

        List<Object> results = race(THREADS, i -> () -> transfers.pay(asha.id(), key, request(ravi, "10.00")));

        assertThat(results).allSatisfy(result -> assertThat(result).isInstanceOf(TransferResult.class));
        assertThat(results).filteredOn(result -> !((TransferResult) result).replayed()).hasSize(1);
        assertThat(results).extracting(result -> ((TransferResult) result).transfer().reference())
                .containsOnly(((TransferResult) results.get(0)).transfer().reference());
        assertThat(balanceOf(asha)).isEqualByComparingTo("90.00");
    }

    @Test
    void paymentsInOppositeDirectionsDoNotDeadlock() throws Exception {
        Account asha = customerWith("1000.00");
        Account ravi = customerWith("1000.00");

        List<Object> results = race(200, i -> () -> i % 2 == 0
                ? transfers.pay(asha.id(), key(), request(ravi, "3.00"))
                : transfers.pay(ravi.id(), key(), request(asha, "2.00")));

        assertThat(results).allSatisfy(result -> assertThat(result).isInstanceOf(TransferResult.class));
        assertThat(balanceOf(asha)).isEqualByComparingTo("900.00");
        assertThat(balanceOf(ravi)).isEqualByComparingTo("1100.00");
        assertThat(ledger.checkIntegrity().balanced()).isTrue();
    }

    @Test
    void simultaneousReversalsRefundOnce() throws Exception {
        Account asha = customerWith("100.00");
        Account ravi = customerWith("100.00");
        long admin = staff(Role.ADMIN).id();
        String reference = transfers.pay(asha.id(), key(), request(ravi, "10.00")).transfer().reference();

        List<Object> results = race(8, i -> () -> transfers.reverse(admin, reference, "Duplicate"));

        assertThat(results).filteredOn(TransferResponse.class::isInstance).hasSize(1);
        assertThat(results).filteredOn(ApiException.class::isInstance).hasSize(7);
        assertThat(balanceOf(asha)).isEqualByComparingTo("100.00");
        assertThat(balanceOf(ravi)).isEqualByComparingTo("100.00");
    }

    private interface TaskFactory {
        Callable<?> create(int index);
    }

    /** Releases all tasks together and collects each result, or the exception it ended with. */
    private List<Object> race(int count, TaskFactory factory) throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Object>> futures = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            Callable<?> task = factory.create(i);
            futures.add(pool.submit(() -> {
                start.await();
                try {
                    return task.call();
                } catch (RuntimeException e) {
                    return e;
                }
            }));
        }
        start.countDown();
        List<Object> results = new ArrayList<>();
        for (Future<Object> future : futures) {
            results.add(future.get(50, TimeUnit.SECONDS));
        }
        return results;
    }

    private static TransferRequest request(Account to, String amount) {
        return new TransferRequest(to.wallet(), new BigDecimal(amount), null);
    }
}
