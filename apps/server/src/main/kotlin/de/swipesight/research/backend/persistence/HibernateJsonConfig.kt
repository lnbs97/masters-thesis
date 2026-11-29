package de.swipesight.research.backend.persistence

import org.hibernate.cfg.MappingSettings
import org.hibernate.type.format.jackson.Jackson3JsonFormatMapper
import org.springframework.boot.hibernate.autoconfigure.HibernatePropertiesCustomizer
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import tools.jackson.databind.json.JsonMapper

// Points @JdbcTypeCode(SqlTypes.JSON) columns (see GeneratedRoute) at the
// same JsonMapper Spring already configures for the REST layer (Kotlin data
// class support, java.time, ...). Without this, Hibernate builds its own
// bare Jackson mapper with neither, and fails to (de)serialize even a
// straightforward Kotlin data class with an Instant field.
@Configuration
class HibernateJsonConfig {
    @Bean
    fun jsonFormatMapperCustomizer(jsonMapper: JsonMapper): HibernatePropertiesCustomizer =
        HibernatePropertiesCustomizer { properties ->
            properties[MappingSettings.JSON_FORMAT_MAPPER] = Jackson3JsonFormatMapper(jsonMapper)
        }
}
