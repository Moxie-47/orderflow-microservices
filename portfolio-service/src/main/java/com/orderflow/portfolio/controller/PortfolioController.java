package com.orderflow.portfolio.controller;

import com.orderflow.portfolio.dto.DepositRequest;
import com.orderflow.portfolio.model.Holding;
import com.orderflow.portfolio.model.Transaction;
import com.orderflow.portfolio.model.Wallet;
import com.orderflow.portfolio.service.PortfolioService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

import static org.springframework.http.HttpStatus.FORBIDDEN;

@RestController
@RequestMapping("/api/portfolio")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class PortfolioController {

    private final PortfolioService portfolioService;

    @GetMapping("/wallet/{userId}")
    public ResponseEntity<Wallet> getWallet(@PathVariable String userId) {
        return ResponseEntity.ok(portfolioService.getOrCreateWallet(userId));
    }

    @PostMapping("/wallet/{userId}/deposit")
    public ResponseEntity<Wallet> deposit(
            @PathVariable String userId,
            @Valid @RequestBody DepositRequest req,
            @RequestHeader(value = "X-User-Id", required = false) String requestingUserId) {
        if (requestingUserId != null && !requestingUserId.equals(userId)) {
            throw new ResponseStatusException(FORBIDDEN, "Cannot deposit to another user's wallet");
        }
        return ResponseEntity.ok(portfolioService.depositFunds(userId, req.amount()));
    }

    @GetMapping("/holdings/{userId}")
    public ResponseEntity<List<Holding>> getHoldings(@PathVariable String userId) {
        return ResponseEntity.ok(portfolioService.getHoldings(userId));
    }

    @GetMapping("/transactions/{userId}")
    public ResponseEntity<Page<Transaction>> getTransactions(
            @PathVariable String userId,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(portfolioService.getTransactions(userId, pageable));
    }
}
