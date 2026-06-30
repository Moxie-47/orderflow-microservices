package com.orderflow.portfolio.service;

import com.orderflow.portfolio.dto.OrderEvent;
import com.orderflow.portfolio.model.Holding;
import com.orderflow.portfolio.model.Transaction;
import com.orderflow.portfolio.model.Wallet;
import com.orderflow.portfolio.repository.HoldingRepository;
import com.orderflow.portfolio.repository.TransactionRepository;
import com.orderflow.portfolio.repository.WalletRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class PortfolioService {

    private final WalletRepository walletRepository;
    private final HoldingRepository holdingRepository;
    private final TransactionRepository transactionRepository;

    @Value("${portfolio.initial-balance:100000.00}")
    private BigDecimal initialBalance;

    /** Called when inventory confirms stock (order → OPEN). Locks funds. */
    @Transactional
    public void reserveFunds(OrderEvent event) {
        Wallet wallet = getOrCreateWallet(event.getUserId());
        BigDecimal available = wallet.getBalance().subtract(wallet.getReservedBalance());
        if (available.compareTo(event.getAmount()) < 0) {
            log.warn("Insufficient available balance for userId={}: need {} have {}",
                    event.getUserId(), event.getAmount(), available);
            return; // In production: publish order.failed for insufficient funds
        }
        wallet.setReservedBalance(wallet.getReservedBalance().add(event.getAmount()));
        wallet.setUpdatedAt(LocalDateTime.now());
        walletRepository.save(wallet);
        log.info("Reserved ₹{} for userId={} | reservedBalance={}",
                event.getAmount(), event.getUserId(), wallet.getReservedBalance());
    }

    /** Called when order is cancelled. Releases reserved funds. */
    @Transactional
    public void releaseFunds(OrderEvent event) {
        Wallet wallet = getOrCreateWallet(event.getUserId());
        BigDecimal released = wallet.getReservedBalance().subtract(event.getAmount())
                .max(BigDecimal.ZERO); // never go negative
        wallet.setReservedBalance(released);
        wallet.setUpdatedAt(LocalDateTime.now());
        walletRepository.save(wallet);
        log.info("Released ₹{} for userId={} | reservedBalance={}",
                event.getAmount(), event.getUserId(), wallet.getReservedBalance());
    }

    /** Called on order.settled. Moves reserved → deducted, updates holdings. */
    @Transactional
    public void processSettledOrder(OrderEvent event) {
        Wallet wallet = getOrCreateWallet(event.getUserId());

        // Deduct from balance and release from reserved
        BigDecimal newBalance = wallet.getBalance().subtract(event.getAmount());
        BigDecimal newReserved = wallet.getReservedBalance().subtract(event.getAmount())
                .max(BigDecimal.ZERO);
        wallet.setBalance(newBalance);
        wallet.setReservedBalance(newReserved);
        wallet.setUpdatedAt(LocalDateTime.now());
        walletRepository.save(wallet);

        transactionRepository.save(Transaction.of(
                event.getUserId(), "BUY", event.getAmount(), newBalance,
                event.getOrderId(),
                "BUY " + event.getQuantity() + "x " + event.getProductName()));

        // Update or create holding with weighted average buy price
        Holding holding = holdingRepository
                .findByUserIdAndSymbol(event.getUserId(), event.getProductId())
                .orElseGet(() -> {
                    Holding h = new Holding();
                    h.setUserId(event.getUserId());
                    h.setSymbol(event.getProductId());
                    h.setName(event.getProductName());
                    h.setQuantity(0);
                    h.setAvgBuyPrice(BigDecimal.ZERO);
                    return h;
                });

        int newQty = holding.getQuantity() + event.getQuantity();
        BigDecimal unitPrice = event.getAmount()
                .divide(BigDecimal.valueOf(event.getQuantity()), 2, RoundingMode.HALF_UP);
        BigDecimal newAvg = holding.getQuantity() == 0 ? unitPrice :
                (holding.getAvgBuyPrice().multiply(BigDecimal.valueOf(holding.getQuantity()))
                        .add(event.getAmount()))
                        .divide(BigDecimal.valueOf(newQty), 2, RoundingMode.HALF_UP);

        holding.setQuantity(newQty);
        holding.setAvgBuyPrice(newAvg);
        holding.setUpdatedAt(LocalDateTime.now());
        holdingRepository.save(holding);

        log.info("Settled: userId={} -₹{} | {}: qty={} avgPrice={}",
                event.getUserId(), event.getAmount(), event.getProductId(), newQty, newAvg);
    }

    public Wallet getOrCreateWallet(String userId) {
        return walletRepository.findById(userId)
                .orElseGet(() -> walletRepository.save(Wallet.forUser(userId, initialBalance)));
    }

    @Transactional
    public Wallet depositFunds(String userId, BigDecimal amount) {
        Wallet wallet = getOrCreateWallet(userId);
        BigDecimal newBalance = wallet.getBalance().add(amount);
        wallet.setBalance(newBalance);
        wallet.setUpdatedAt(LocalDateTime.now());
        walletRepository.save(wallet);
        transactionRepository.save(Transaction.of(
                userId, "CREDIT", amount, newBalance, null, "Manual deposit"));
        log.info("Deposited ₹{} for userId={} | balance={}", amount, userId, newBalance);
        return wallet;
    }

    public List<Holding> getHoldings(String userId) {
        return holdingRepository.findByUserId(userId);
    }

    public org.springframework.data.domain.Page<Transaction> getTransactions(
            String userId, org.springframework.data.domain.Pageable pageable) {
        return transactionRepository.findByUserIdOrderByCreatedAtDesc(userId, pageable);
    }
}
