package com.company.wallet.api.controller;

import com.company.wallet.api.dto.AmountRequest;
import com.company.wallet.api.dto.CreateWalletRequest;
import com.company.wallet.api.dto.TransferRequest;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class WalletControllerIntegrationTest {

    private static final String VND = "VND";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private String testCustomerPrefix;

    @BeforeEach
    void setUp() {
        testCustomerPrefix = "IT-" + UUID.randomUUID().toString().substring(0,8) + "-";
    }

    @AfterEach
    void cleanUpTestData() {
        String customerPattern = testCustomerPrefix + "%";
        jdbcTemplate.update("""
                DELETE FROM transactions
                WHERE source_wallet_id IN (
                    SELECT wallet_id FROM wallets WHERE customer_id LIKE ?
                )
                OR destination_wallet_id IN (
                    SELECT wallet_id FROM wallets WHERE customer_id LIKE ?
                )
                """, customerPattern, customerPattern);
        jdbcTemplate.update("DELETE FROM wallets WHERE customer_id LIKE ?", customerPattern);
    }

    @Test
    @DisplayName("Create wallet successfully")
    void createWallet_returnsCreatedWalletWithZeroBalance() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/wallets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(new CreateWalletRequest(customerId("CUSTOMER-1"), VND))))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode wallet = readJson(result);
        assertTrue(wallet.hasNonNull("walletId"));
        assertFalse(wallet.get("walletId").asText().isBlank());
        assertMoneyEquals("0", wallet.get("balance"));
    }

    @Test
    @DisplayName("Reject wallet creation when customerId is blank")
    void createWallet_withBlankCustomerId_returnsBadRequest() throws Exception {
        mockMvc.perform(post("/api/wallets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(new CreateWalletRequest("", VND))))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Deposit and transfer update both wallet balances")
    void depositAndTransfer_updateBalancesEndToEnd() throws Exception {
        String sourceWalletId = createWallet("CUSTOMER-SOURCE").get("walletId").asText();
        String destinationWalletId = createWallet("CUSTOMER-DESTINATION").get("walletId").asText();

        mockMvc.perform(post("/api/wallets/{walletId}/deposit", sourceWalletId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(new AmountRequest(new BigDecimal("500000"), VND))))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/wallets/{walletId}/transfer", sourceWalletId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(new TransferRequest(
                                destinationWalletId,
                                new BigDecimal("200000"),
                                VND
                        ))))
                .andExpect(status().isOk());

        JsonNode sourceWallet = readJson(mockMvc.perform(get("/api/wallets/{walletId}", sourceWalletId))
                .andExpect(status().isOk())
                .andReturn());
        JsonNode destinationWallet = readJson(mockMvc.perform(get("/api/wallets/{walletId}", destinationWalletId))
                .andExpect(status().isOk())
                .andReturn());

        assertMoneyEquals("300000", sourceWallet.get("balance"));
        assertMoneyEquals("200000", destinationWallet.get("balance"));
    }

    @Test
    @DisplayName("Failed transfer is audited without changing wallet balances")
    void transferExceedingBalance_persistsFailedAuditAndPreservesBalances() throws Exception {
        String sourceWalletId = createWallet("CUSTOMER-SOURCE").get("walletId").asText();
        String destinationWalletId = createWallet("CUSTOMER-DESTINATION").get("walletId").asText();

        mockMvc.perform(post("/api/wallets/{walletId}/deposit", sourceWalletId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(new AmountRequest(new BigDecimal("50000"), VND))))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/wallets/{walletId}/transfer", sourceWalletId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(new TransferRequest(
                                destinationWalletId,
                                new BigDecimal("80000"),
                                VND
                        ))))
                .andExpect(status().isBadRequest());

        JsonNode sourceWallet = readJson(mockMvc.perform(get("/api/wallets/{walletId}", sourceWalletId))
                .andExpect(status().isOk())
                .andReturn());
        JsonNode destinationWallet = readJson(mockMvc.perform(get("/api/wallets/{walletId}", destinationWalletId))
                .andExpect(status().isOk())
                .andReturn());

        assertMoneyEquals("50000", sourceWallet.get("balance"));
        assertMoneyEquals("0", destinationWallet.get("balance"));

        Integer failedTransactions = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*) FROM transactions
                WHERE source_wallet_id = ? AND destination_wallet_id = ?
                  AND type = 'TRANSFER' AND status = 'FAILED'
                """,
                Integer.class,
                sourceWalletId,
                destinationWalletId
        );
        assertEquals(1, failedTransactions);

        String failureReason = jdbcTemplate.queryForObject(
                """
                SELECT failure_reason FROM transactions
                WHERE source_wallet_id = ? AND destination_wallet_id = ?
                  AND type = 'TRANSFER' AND status = 'FAILED'
                """,
                String.class,
                sourceWalletId,
                destinationWalletId
        );
        assertNotNull(failureReason);
        assertTrue(failureReason.contains("Số dư không đủ"));
    }

    @Test
    @DisplayName("Reject transfer when source wallet has insufficient balance")
    void transferExceedingBalance_returnsBadRequest() throws Exception {
        String sourceWalletId = createWallet("CUSTOMER-SOURCE").get("walletId").asText();
        String destinationWalletId = createWallet("CUSTOMER-DESTINATION").get("walletId").asText();

        mockMvc.perform(post("/api/wallets/{walletId}/deposit", sourceWalletId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(new AmountRequest(new BigDecimal("100000"), VND))))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/wallets/{walletId}/transfer", sourceWalletId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(new TransferRequest(
                                destinationWalletId,
                                new BigDecimal("150000"),
                                VND
                        ))))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Transaction history supports pagination")
    void getTransactionHistory_returnsRequestedPage() throws Exception {
        String walletId = createWallet("CUSTOMER-PAGED-HISTORY").get("walletId").asText();
        for (int i = 0; i < 3; i++) {
            mockMvc.perform(post("/api/wallets/{walletId}/deposit", walletId)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(toJson(new AmountRequest(new BigDecimal("1000"), VND))))
                    .andExpect(status().isOk());
        }

        JsonNode page = readJson(mockMvc.perform(get("/api/wallets/{walletId}/transactions", walletId)
                        .param("page", "0")
                        .param("size", "2")
                        .param("sort", "createdAt,desc"))
                .andExpect(status().isOk())
                .andReturn());

        assertEquals(2, page.get("content").size());
        assertEquals(0, page.get("number").asInt());
        assertEquals(2, page.get("size").asInt());
        assertEquals(3, page.get("totalElements").asInt());
        assertEquals(2, page.get("totalPages").asInt());
    }

    private JsonNode createWallet(String customerId) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/wallets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(new CreateWalletRequest(customerId(customerId), VND))))
                .andExpect(status().isCreated())
                .andReturn();
        return readJson(result);
    }

    private String customerId(String suffix) {
        return testCustomerPrefix + suffix;
    }

    private String toJson(Object value) throws Exception {
        return objectMapper.writeValueAsString(value);
    }

    private JsonNode readJson(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private void assertMoneyEquals(String expected, JsonNode actual) {
        assertEquals(0, new BigDecimal(expected).compareTo(actual.decimalValue()));
    }
}
