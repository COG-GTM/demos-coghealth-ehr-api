package com.medchart.ehr.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class HibernateBatchFetchConfigTest {

    private final HibernateBatchFetchConfig config = new HibernateBatchFetchConfig();

    @Test
    void setsDefaultBatchFetchSizeWhenAbsent() {
        Map<String, Object> properties = new HashMap<>();
        config.defaultBatchFetchSizeCustomizer().customize(properties);
        assertEquals(16, properties.get("hibernate.default_batch_fetch_size"));
    }

    @Test
    void keepsExplicitlyConfiguredBatchFetchSize() {
        Map<String, Object> properties = new HashMap<>();
        properties.put("hibernate.default_batch_fetch_size", "32");
        config.defaultBatchFetchSizeCustomizer().customize(properties);
        assertEquals("32", properties.get("hibernate.default_batch_fetch_size"));
    }
}
