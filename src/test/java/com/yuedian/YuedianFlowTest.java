package com.yuedian;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class YuedianFlowTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void completeOrderLifecycleAcrossRoles() throws Exception {
        // 1. Public storefront
        mockMvc.perform(get("/api/public/home"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.merchants.length()").value(3));
        mockMvc.perform(get("/api/public/merchants/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.merchant.shopName").value("茶山有喜·鲜果茶"));

        // 2. User login and clear the demo cart
        String userToken = login("demo", "123456", "USER");
        mockMvc.perform(delete("/api/cart").header("Authorization", bearer(userToken)).param("merchantId", "1"))
                .andExpect(status().isOk());

        // 3. Add a configured product to the cart
        mockMvc.perform(post("/api/cart/items")
                        .header("Authorization", bearer(userToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"productId":1,"specOptionIds":[2,4,7],"addonIds":[1],"quantity":1}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(1))
                .andExpect(jsonPath("$.data.items[0].unitPrice").value(24.0));

        // 4. Preview checkout
        mockMvc.perform(post("/api/orders/preview")
                        .header("Authorization", bearer(userToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"merchantId":1,"addressId":1,"remark":"少冰"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.canSubmit").value(true))
                .andExpect(jsonPath("$.data.payAmount").value(29.0));

        // 5. Create and pay the order
        MvcResult createResult = mockMvc.perform(post("/api/orders")
                        .header("Authorization", bearer(userToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"merchantId":1,"addressId":1,"remark":"少冰"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING_PAYMENT"))
                .andReturn();
        String orderNo = read(createResult).path("data").path("orderNo").asText();
        assertThat(orderNo).startsWith("YD");

        mockMvc.perform(post("/api/payments/{orderNo}/prepay", orderNo)
                        .header("Authorization", bearer(userToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.mock").value(true));
        mockMvc.perform(post("/api/payments/{orderNo}/mock-success", orderNo)
                        .header("Authorization", bearer(userToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PAID"));

        // 6. Merchant accepts and marks the order ready
        String merchantToken = login("admin", "123456", "MERCHANT");
        mockMvc.perform(post("/api/merchant/orders/{orderNo}/accept", orderNo)
                        .header("Authorization", bearer(merchantToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACCEPTED"));
        mockMvc.perform(post("/api/merchant/orders/{orderNo}/ready", orderNo)
                        .header("Authorization", bearer(merchantToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("READY"));

        // 7. Rider accepts and completes delivery
        String riderToken = login("rider", "123456", "RIDER");
        mockMvc.perform(get("/api/rider/hall").header("Authorization", bearer(riderToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].orderNo").value(orderNo));
        mockMvc.perform(post("/api/rider/orders/{orderNo}/accept", orderNo)
                        .header("Authorization", bearer(riderToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DELIVERING"));
        mockMvc.perform(post("/api/rider/orders/{orderNo}/complete", orderNo)
                        .header("Authorization", bearer(riderToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("COMPLETED"));

        // 8. Admin dashboard sees the platform data
        String adminToken = login("admin", "123456", "ADMIN");
        mockMvc.perform(get("/api/admin/dashboard").header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.userCount").value(2))
                .andExpect(jsonPath("$.data.merchantCount").value(4));

        // 8.1 Order settlement credits merchant/rider wallets; platform receives commission
        mockMvc.perform(get("/api/wallet").header("Authorization", bearer(merchantToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.balance").isNumber())
                .andExpect(jsonPath("$.data.transactions[0].type").value("ORDER_INCOME"));
        mockMvc.perform(get("/api/wallet").header("Authorization", bearer(riderToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.balance").isNumber())
                .andExpect(jsonPath("$.data.transactions[0].type").value("ORDER_INCOME"));
        mockMvc.perform(get("/api/admin/finance").header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.commissionRate").isNumber())
                .andExpect(jsonPath("$.data.platform.balance").isNumber())
                .andExpect(jsonPath("$.data.merchantWalletTotal").isNumber())
                .andExpect(jsonPath("$.data.riderWalletTotal").isNumber());

        // 8.2 Merchant withdrawal and admin payout
        MvcResult withdrawResult = mockMvc.perform(post("/api/wallet/withdrawals")
                        .header("Authorization", bearer(merchantToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"amount":1.00,"accountName":"测试商户","accountNo":"6222000000000001","bankName":"测试银行"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andReturn();
        long withdrawId = read(withdrawResult).path("data").path("id").asLong();
        mockMvc.perform(post("/api/admin/finance/withdrawals/{id}/review", withdrawId)
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"approved":true,"reason":"测试打款"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PAID"));

        // 8.3 Batch approve and CSV export for withdrawal requests
        MvcResult batchWithdraw = mockMvc.perform(post("/api/wallet/withdrawals")
                        .header("Authorization", bearer(merchantToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"amount":0.10,"accountName":"批量商户","accountNo":"6222000000000002","bankName":"测试银行"}
                                """))
                .andExpect(status().isOk())
                .andReturn();
        long batchWithdrawId = read(batchWithdraw).path("data").path("id").asLong();
        mockMvc.perform(post("/api/admin/finance/withdrawals/batch-approve")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"ids":[%d]}
                                """.formatted(batchWithdrawId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].status").value("PAID"));
        MvcResult export = mockMvc.perform(get("/api/admin/finance/withdrawals/export")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(export.getResponse().getContentAsString())
                .contains("申请时间")
                .contains("批量商户")
                .contains("已打款");

        // 9. Coupon share and claim
        mockMvc.perform(get("/api/public/coupons/share/TEA85"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.coupon.type").value("DISCOUNT"));
        mockMvc.perform(post("/api/coupons/claim/TEA85").header("Authorization", bearer(userToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.claimed").value(true));

        // 10. Final order detail is visible to the user
        mockMvc.perform(get("/api/orders/{orderNo}", orderNo).header("Authorization", bearer(userToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("COMPLETED"))
                .andExpect(jsonPath("$.data.riderName").value("陈师傅"));

        // 11. Admin audits a pending merchant and rider
        mockMvc.perform(post("/api/admin/merchants/4/audit")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"approved":true,"reason":"资料完整"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.merchant.status").value("APPROVED"));
        mockMvc.perform(post("/api/admin/riders/2/audit")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"approved":true,"reason":"证件清晰"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.rider.status").value("APPROVED"));

        // 12. Object storage configuration API (local provider test is hermetic)
        mockMvc.perform(get("/api/admin/storage").header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.activeProvider").value("LOCAL"))
                .andExpect(jsonPath("$.data.configs.length()").value(3));
        mockMvc.perform(put("/api/admin/storage/LOCAL")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"localDir":"./uploads","pathPrefix":"uploads"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.provider").value("LOCAL"));
        mockMvc.perform(post("/api/admin/storage/LOCAL/test")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.success").value(true));

        // 13. Local storage upload and legacy /api/files serving
        MockMultipartFile image = new MockMultipartFile("file", "storage-test.png",
                "image/png", new byte[]{(byte) 0x89, 'P', 'N', 'G'});
        MvcResult uploadResult = mockMvc.perform(multipart("/api/uploads/image")
                        .file(image)
                        .header("Authorization", bearer(merchantToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.url").value(org.hamcrest.Matchers.startsWith("/api/files/")))
                .andReturn();
        String imageUrl = read(uploadResult).path("data").path("url").asText();
        mockMvc.perform(get(imageUrl))
                .andExpect(status().isOk());
        Path uploaded = Path.of("uploads", imageUrl.substring("/api/files/".length()));
        Files.deleteIfExists(uploaded);

        // 14. Admin account management and token invalidation
        MvcResult adminCreate = mockMvc.perform(post("/api/admin/admins")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"opsadmin","password":"123456","nickname":"运营管理员","phone":"13900001111"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.username").value("opsadmin"))
                .andReturn();
        long opsAdminId = read(adminCreate).path("data").path("id").asLong();
        String opsToken = login("opsadmin", "123456", "ADMIN");
        mockMvc.perform(get("/api/admin/dashboard").header("Authorization", bearer(opsToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/admin/admins/{id}/reset-password", opsAdminId)
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"newPassword":"newpass123"}
                                """))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/dashboard").header("Authorization", bearer(opsToken)))
                .andExpect(status().isUnauthorized());
        String newOpsToken = login("opsadmin", "newpass123", "ADMIN");
        mockMvc.perform(put("/api/admin/permissions/{id}", opsAdminId)
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"permissions":["orders"]}
                                """))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/orders").header("Authorization", bearer(newOpsToken)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/dashboard").header("Authorization", bearer(newOpsToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/admin/admins/{id}/status", opsAdminId)
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"DISABLED"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DISABLED"));
        mockMvc.perform(get("/api/admin/dashboard").header("Authorization", bearer(newOpsToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/admin/admins/1/status")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"DISABLED"}
                                """))
                .andExpect(status().isBadRequest());

        // 15. WeChat login must bind a phone before issuing a token
        MvcResult wechatNew = mockMvc.perform(post("/api/auth/wechat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"code":"test-wechat-new-001","role":"USER","nickname":"微信新用户"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.needBindPhone").value(true))
                .andExpect(jsonPath("$.data.bindToken").isNotEmpty())
                .andReturn();
        String bindToken1 = read(wechatNew).path("data").path("bindToken").asText();
        MvcResult sms1 = mockMvc.perform(post("/api/auth/sms/send")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"phone":"13500001111","scene":"WECHAT_BIND","bindToken":"%s"}
                                """.formatted(bindToken1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.debugCode").isNotEmpty())
                .andReturn();
        String smsCode1 = read(sms1).path("data").path("debugCode").asText();
        MvcResult bound = mockMvc.perform(post("/api/auth/wechat/bind-phone")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"bindToken":"%s","phone":"13500001111","code":"%s"}
                                """.formatted(bindToken1, smsCode1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.token").isNotEmpty())
                .andExpect(jsonPath("$.data.user.phone").value("13500001111"))
                .andReturn();
        long wechatUserId = read(bound).path("data").path("user").path("id").asLong();

        mockMvc.perform(post("/api/auth/wechat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"code":"test-wechat-new-001","role":"USER","nickname":"微信新用户"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.needBindPhone").value(false))
                .andExpect(jsonPath("$.data.auth.user.id").value(wechatUserId));

        // Existing phone account (demo) is reused instead of creating a new WeChat user
        MvcResult wechatLink = mockMvc.perform(post("/api/auth/wechat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"code":"test-wechat-link-001","role":"USER","nickname":"微信老用户"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.needBindPhone").value(true))
                .andReturn();
        String bindToken2 = read(wechatLink).path("data").path("bindToken").asText();
        MvcResult sms2 = mockMvc.perform(post("/api/auth/sms/send")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"phone":"13800138000","scene":"WECHAT_BIND","bindToken":"%s"}
                                """.formatted(bindToken2)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.debugCode").isNotEmpty())
                .andReturn();
        String smsCode2 = read(sms2).path("data").path("debugCode").asText();
        mockMvc.perform(post("/api/auth/wechat/bind-phone")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"bindToken":"%s","phone":"13800138000","code":"%s"}
                                """.formatted(bindToken2, smsCode2)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.username").value("demo"));

        // Admin can delete a user account; personal cart/address/coupon data is cleaned
        mockMvc.perform(delete("/api/admin/users/{id}", wechatUserId)
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/api/admin/users/{id}", wechatUserId)
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isNotFound());

        // Admin can reset any account password; prior tokens are revoked
        MvcResult meResult = mockMvc.perform(get("/api/auth/me").header("Authorization", bearer(userToken)))
                .andExpect(status().isOk())
                .andReturn();
        long demoUserId = read(meResult).path("data").path("user").path("id").asLong();
        mockMvc.perform(post("/api/admin/accounts/{id}/reset-password", demoUserId)
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"newPassword":"demoNew123"}
                                """))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/auth/me").header("Authorization", bearer(userToken)))
                .andExpect(status().isUnauthorized());
        String pickupUserToken = login("demo", "demoNew123", "USER");

        // 16. Pickup order: no address, no delivery fee, no rider, user confirms pickup
        mockMvc.perform(post("/api/cart/items")
                        .header("Authorization", bearer(pickupUserToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"productId":1,"specOptionIds":[2,4,7],"addonIds":[1],"quantity":1}
                                """))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/orders/preview")
                        .header("Authorization", bearer(pickupUserToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"merchantId":1,"deliveryType":"PICKUP"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.deliveryType").value("PICKUP"))
                .andExpect(jsonPath("$.data.deliveryFee").value(0.0))
                .andExpect(jsonPath("$.data.canSubmit").value(true));
        MvcResult pickupCreate = mockMvc.perform(post("/api/orders")
                        .header("Authorization", bearer(pickupUserToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"merchantId":1,"deliveryType":"PICKUP","remark":"到店自提"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.deliveryType").value("PICKUP"))
                .andExpect(jsonPath("$.data.deliveryFee").value(0.0))
                .andReturn();
        String pickupOrderNo = read(pickupCreate).path("data").path("orderNo").asText();
        mockMvc.perform(post("/api/payments/{orderNo}/mock-success", pickupOrderNo)
                        .header("Authorization", bearer(pickupUserToken)))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/merchant/orders/{orderNo}/accept", pickupOrderNo)
                        .header("Authorization", bearer(merchantToken)))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/merchant/orders/{orderNo}/ready", pickupOrderNo)
                        .header("Authorization", bearer(merchantToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("READY"));
        MvcResult hall = mockMvc.perform(get("/api/rider/hall").header("Authorization", bearer(riderToken)))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(hall.getResponse().getContentAsString()).doesNotContain(pickupOrderNo);
        mockMvc.perform(post("/api/orders/{orderNo}/confirm", pickupOrderNo)
                        .header("Authorization", bearer(pickupUserToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("COMPLETED"));

        // 17. Admin can cancel an order, including a completed order with settlement reversal
        mockMvc.perform(post("/api/admin/orders/{orderNo}/cancel", pickupOrderNo)
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"reason":"测试管理员取消订单"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"));
    }

    private String login(String username, String password, String role) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"%s","password":"%s","role":"%s"}
                                """.formatted(username, password, role)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.token").isNotEmpty())
                .andReturn();
        return read(result).path("data").path("token").asText();
    }

    private JsonNode read(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }
}
