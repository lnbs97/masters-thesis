package de.swipesight.research.backend.poicatalog.infrastructure.importing

import org.springframework.boot.ApplicationArguments
import org.springframework.boot.ApplicationRunner
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Component

// run with ./gradlew bootRun --args='--spring.profiles.active=import'

@Component
@Profile("import")
class PoiImportRunner(
    private val poiImportService: PoiImportService
) : ApplicationRunner {
    override fun run(args: ApplicationArguments) {
        val result = poiImportService.importAll()
        println("Import done: ${result.imported} imported, ${result.skipped} skipped")
    }
}