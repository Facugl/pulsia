package com.pulsia.week;

import com.pulsia.support.IntegrationTest;
import org.junit.jupiter.api.Test;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TimeIntegrationTest extends IntegrationTest {

    @Test
    void serverTimeIsPublicAndInAppZone() throws Exception {
        mvc.perform(get("/api/time"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.now").value("2026-12-16T07:00:00"))
                .andExpect(jsonPath("$.zone").value("America/Argentina/Buenos_Aires"));
    }
}
