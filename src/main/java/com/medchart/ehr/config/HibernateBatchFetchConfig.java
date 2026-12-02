package com.medchart.ehr.config;

import org.springframework.boot.autoconfigure.orm.jpa.HibernatePropertiesCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Loads lazy collections (e.g. Provider.licenses) for up to 16 owners per query instead of one
 * query per owner. An explicit spring.jpa.properties.hibernate.default_batch_fetch_size wins.
 */
@Configuration
public class HibernateBatchFetchConfig {

    static final String BATCH_FETCH_SIZE = "hibernate.default_batch_fetch_size";
    static final int DEFAULT_BATCH_FETCH_SIZE = 16;

    @Bean
    public HibernatePropertiesCustomizer defaultBatchFetchSizeCustomizer() {
        return properties -> properties.putIfAbsent(BATCH_FETCH_SIZE, DEFAULT_BATCH_FETCH_SIZE);
    }
}
