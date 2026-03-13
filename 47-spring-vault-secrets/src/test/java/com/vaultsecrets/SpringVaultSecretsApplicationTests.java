package com.vaultsecrets;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class SpringVaultSecretsApplicationTests {

    @Autowired MockMvc mockMvc;

    // -------------------------------------------------------------------------
    // Context
    // -------------------------------------------------------------------------
    @Test
    void contextLoads() {}

    // -------------------------------------------------------------------------
    // Jasypt encryption endpoints
    // -------------------------------------------------------------------------
    @Test
    void encrypt_returnsEncryptedValue() throws Exception {
        mockMvc.perform(post("/api/secrets/encrypt").param("value", "my-password"))
               .andExpect(status().isOk())
               .andExpect(jsonPath("$.encrypted").value(startsWith("ENC(")))
               .andExpect(jsonPath("$.usage").isString());
    }

    @Test
    void encryptDecryptRoundtrip_succeeds() throws Exception {
        mockMvc.perform(get("/api/secrets/encrypt/roundtrip").param("value", "hello-secret"))
               .andExpect(status().isOk())
               .andExpect(jsonPath("$.success").value(true))
               .andExpect(jsonPath("$.value").value("hello-secret"));
    }

    @Test
    void decrypt_returnsOriginalValue() throws Exception {
        // First encrypt
        String body = mockMvc.perform(post("/api/secrets/encrypt").param("value", "test-decrypt"))
               .andExpect(status().isOk())
               .andReturn().getResponse().getContentAsString();

        // Extract encrypted token
        com.fasterxml.jackson.databind.ObjectMapper om = new com.fasterxml.jackson.databind.ObjectMapper();
        String enc = (String) om.readValue(body, java.util.Map.class).get("encrypted");

        // Decrypt
        mockMvc.perform(post("/api/secrets/decrypt").param("encrypted", enc))
               .andExpect(status().isOk())
               .andExpect(jsonPath("$.decrypted").value("test-decrypt"));
    }

    // -------------------------------------------------------------------------
    // Secret rotation endpoints
    // -------------------------------------------------------------------------
    @Test
    void rotationStatus_returnsStatus() throws Exception {
        mockMvc.perform(get("/api/secrets/rotation/status"))
               .andExpect(status().isOk())
               .andExpect(jsonPath("$.currentSecretMasked").isString())
               .andExpect(jsonPath("$.rotationCount").isNumber())
               .andExpect(jsonPath("$.lastRotatedAt").isString());
    }

    @Test
    void rotateNow_incrementsCount() throws Exception {
        mockMvc.perform(post("/api/secrets/rotation/rotate"))
               .andExpect(status().isOk())
               .andExpect(jsonPath("$.rotated").value(true))
               .andExpect(jsonPath("$.rotationNumber").isNumber())
               .andExpect(jsonPath("$.newSecretMasked").isString());
    }

    // -------------------------------------------------------------------------
    // Environment abstraction endpoints
    // -------------------------------------------------------------------------
    @Test
    void envInfo_containsActiveProfiles() throws Exception {
        mockMvc.perform(get("/api/secrets/env/info"))
               .andExpect(status().isOk())
               .andExpect(jsonPath("$.activeProfiles").exists())
               .andExpect(jsonPath("$.vaultEnabled").exists());
    }

    @Test
    void propertySourcePriority_returnsOrderedList() throws Exception {
        mockMvc.perform(get("/api/secrets/env/priority"))
               .andExpect(status().isOk())
               .andExpect(jsonPath("$.priority_1").isString())
               .andExpect(jsonPath("$.priority_5").isString());
    }

    @Test
    void lookup_knownProperty_returnsExists() throws Exception {
        mockMvc.perform(get("/api/secrets/env/lookup").param("key", "server.port"))
               .andExpect(status().isOk())
               .andExpect(jsonPath("$.key").value("server.port"))
               .andExpect(jsonPath("$.exists").value(true));
    }

    @Test
    void lookup_unknownProperty_returnsFalse() throws Exception {
        mockMvc.perform(get("/api/secrets/env/lookup").param("key", "does.not.exist"))
               .andExpect(status().isOk())
               .andExpect(jsonPath("$.exists").value(false));
    }

    // -------------------------------------------------------------------------
    // Config properties and Vault concepts
    // -------------------------------------------------------------------------
    @Test
    void configProperties_masksSensitiveData() throws Exception {
        mockMvc.perform(get("/api/secrets/config"))
               .andExpect(status().isOk())
               .andExpect(jsonPath("$.dbPasswordMask").value("****"))
               .andExpect(jsonPath("$.jwtSecretMask").value("****"))
               .andExpect(jsonPath("$.dbUrl").isString());
    }

    @Test
    void vaultConcepts_returnsReference() throws Exception {
        mockMvc.perform(get("/api/secrets/vault/concepts"))
               .andExpect(status().isOk())
               .andExpect(jsonPath("$.kv_secrets").isString())
               .andExpect(jsonPath("$.dynamic_secrets").isString())
               .andExpect(jsonPath("$.best_practices").exists());
    }
}
