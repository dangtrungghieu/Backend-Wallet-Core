package com.company.wallet.api.controller;

import com.company.wallet.api.dto.AmountRequest;
import com.company.wallet.api.dto.CreateWalletRequest;
import com.company.wallet.api.dto.TransferRequest;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class WalletControllerIntegrationTest {

    private static final String VND = "VND";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @DisplayName("Create wallet successfully")
    void createWallet_returnsCreatedWalletWithZeroBalance() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/wallets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(new CreateWalletRequest("CUSTOMER-1", VND))))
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

    private JsonNode createWallet(String customerId) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/wallets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(new CreateWalletRequest(customerId, VND))))
                .andExpect(status().isCreated())
                .andReturn();
        return readJson(result);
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
