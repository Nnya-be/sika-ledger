package xellenet.sikaledger.service.impl;


import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import xellenet.sikaledger.domain.Account;
import xellenet.sikaledger.repository.AccountRepository;
import xellenet.sikaledger.service.TransferService;
import xellenet.sikaledger.shared.domain.Money;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
@Testcontainers
public class TransferServiceConcurrencyTest {


    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16");

    @Autowired
    TransferService transferService;
    @Autowired
    AccountRepository accountRepository;
    @Autowired
    JdbcTemplate jdbcTemplate;

    Account a;
    Account b;

    @BeforeEach
    void cleanDatabaseAndCreateAccounts(){
        jdbcTemplate.execute("TRUNCATE postings, journal_entries, accounts RESTART IDENTITY CASCADE");

        a = accountRepository.save(new Account("A", "GHS"));
        b = accountRepository.save(new Account("B", "GHS"));
    }

    @Test
    void oppositeTransferRunInParallelAndBalance() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(10);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> futures = new ArrayList<>();

        for (int i = 0; i < 50; i++) {
            futures.add(pool.submit(() -> {
                start.await();
                return transferService.transfer(a.getId(), b.getId(), Money.of("1.00", "GHS"), "A to B");
            }));
            futures.add(pool.submit(() -> {
                start.await();
                return transferService.transfer(b.getId(), a.getId(), Money.of("2.00", "GHS"), "B to A");
            }));
        }

        start.countDown();

        for (Future<?> f : futures) {
            f.get(30, TimeUnit.SECONDS);
        }

        pool.shutdown();

        assertEquals(0, new BigDecimal("50.00").compareTo(balanceOf(a)));
        assertEquals(0, new BigDecimal("-50.00").compareTo(balanceOf(b)));

        assertEquals(100, count("journal_entries"));
        assertEquals(200, count("postings"));
    }

    private BigDecimal balanceOf(Account account) {
        return jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(amount), 0) FROM postings WHERE account_id = ?",
                BigDecimal.class, account.getId());
    }

    private int count(String table) {
        return jdbcTemplate.queryForObject("SELECT count(*) FROM " + table, Integer.class);
    }
}
