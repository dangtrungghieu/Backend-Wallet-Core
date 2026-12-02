package com.company.wallet.api.controller;

import com.company.wallet.api.dto.AmountRequest;
import com.company.wallet.api.dto.CreateWalletRequest;
import com.company.wallet.api.dto.TransactionResponse;
import com.company.wallet.api.dto.TransferRequest;
import com.company.wallet.api.dto.WalletResponse;
import com.company.wallet.domain.Money;
import com.company.wallet.service.WalletService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/wallets")
public class WalletController {

    private final WalletService walletService;

    public WalletController(WalletService walletService) {
        this.walletService = walletService;
    }

    @PostMapping
    public ResponseEntity<WalletResponse> createWallet(@Valid @RequestBody CreateWalletRequest request) {
        var wallet = walletService.createWallet(request.customerId(), request.currency());
        return ResponseEntity.status(HttpStatus.CREATED).body(WalletResponse.from(wallet));
    }

    @GetMapping("/{walletId}")
    public WalletResponse getWallet(@PathVariable String walletId) {
        return WalletResponse.from(walletService.getWallet(walletId));
    }

    @PostMapping("/{walletId}/deposit")
    public TransactionResponse deposit(
            @PathVariable String walletId,
            @Valid @RequestBody AmountRequest request
    ) {
        var amount = new Money(request.amount(), request.currency());
        return TransactionResponse.from(walletService.deposit(walletId, amount));
    }

    @PostMapping("/{walletId}/withdraw")
    public TransactionResponse withdraw(
            @PathVariable String walletId,
            @Valid @RequestBody AmountRequest request
    ) {
        var amount = new Money(request.amount(), request.currency());
        return TransactionResponse.from(walletService.withdraw(walletId, amount));
    }

    @PostMapping("/{walletId}/transfer")
    public TransactionResponse transfer(
            @PathVariable String walletId,
            @Valid @RequestBody TransferRequest request
    ) {
        var amount = new Money(request.amount(), request.currency());
        return TransactionResponse.from(walletService.transfer(walletId, request.destinationWalletId(), amount));
    }

    @GetMapping("/{walletId}/transactions")
    public Page<TransactionResponse> getTransactionHistory(
            @PathVariable String walletId,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return walletService.getTransactionHistory(walletId, pageable)
                .map(TransactionResponse::from);
    }
}
