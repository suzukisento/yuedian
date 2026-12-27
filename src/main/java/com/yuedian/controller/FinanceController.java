package com.yuedian.controller;

import com.yuedian.common.ApiResponse;
import com.yuedian.dto.Requests;
import com.yuedian.security.RequireRole;
import com.yuedian.security.Role;
import com.yuedian.service.FinanceService;
import com.yuedian.vo.Views;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class FinanceController {

    private final FinanceService financeService;

    @GetMapping("/wallet")
    @RequireRole({Role.MERCHANT, Role.RIDER})
    public ApiResponse<Views.WalletSummary> wallet() {
        return ApiResponse.ok(financeService.currentWallet());
    }

    @GetMapping("/wallet/withdrawals")
    @RequireRole({Role.MERCHANT, Role.RIDER})
    public ApiResponse<List<Views.WithdrawRequestView>> myWithdrawals() {
        return ApiResponse.ok(financeService.currentWithdrawals());
    }

    @PostMapping("/wallet/withdrawals")
    @RequireRole({Role.MERCHANT, Role.RIDER})
    public ApiResponse<Views.WithdrawRequestView> createWithdrawal(
            @Valid @RequestBody Requests.WithdrawCreate request) {
        return ApiResponse.ok(financeService.createWithdrawal(request));
    }

    @GetMapping("/admin/finance")
    @RequireRole(Role.ADMIN)
    public ApiResponse<Map<String, Object>> adminFinance() {
        return ApiResponse.ok(financeService.adminSummary());
    }

    @PutMapping("/admin/finance/config")
    @RequireRole(Role.ADMIN)
    public ApiResponse<Map<String, Object>> updateConfig(
            @Valid @RequestBody Requests.CommissionConfig request) {
        return ApiResponse.ok(Map.of("commissionRate", financeService.updateCommissionRate(request.commissionRate())));
    }

    @GetMapping("/admin/finance/settlements")
    @RequireRole(Role.ADMIN)
    public ApiResponse<List<Views.OrderSettlementView>> settlements() {
        return ApiResponse.ok(financeService.settlements());
    }

    @GetMapping("/admin/finance/withdrawals")
    @RequireRole(Role.ADMIN)
    public ApiResponse<List<Views.WithdrawRequestView>> withdrawals(
            @RequestParam(required = false) String status) {
        return ApiResponse.ok(financeService.withdrawals(status));
    }

    @GetMapping("/admin/finance/withdrawals/export")
    @RequireRole(Role.ADMIN)
    public ResponseEntity<byte[]> exportWithdrawals(@RequestParam(required = false) String status) {
        byte[] body = financeService.exportWithdrawalsCsv(status);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType("text/csv;charset=UTF-8"));
        headers.setContentDisposition(ContentDisposition.attachment().filename("withdrawals.csv").build());
        return ResponseEntity.ok().headers(headers).body(body);
    }

    @PostMapping("/admin/finance/withdrawals/batch-approve")
    @RequireRole(Role.ADMIN)
    public ApiResponse<List<Views.WithdrawRequestView>> batchApproveWithdrawals(
            @Valid @RequestBody Requests.BatchWithdrawApprove request) {
        return ApiResponse.ok(financeService.batchApproveWithdrawals(request));
    }

    @PostMapping("/admin/finance/withdrawals/{id}/review")
    @RequireRole(Role.ADMIN)
    public ApiResponse<Views.WithdrawRequestView> reviewWithdrawal(
            @PathVariable Long id, @Valid @RequestBody Requests.WithdrawalReview request) {
        return ApiResponse.ok(financeService.reviewWithdrawal(id, request));
    }
}
