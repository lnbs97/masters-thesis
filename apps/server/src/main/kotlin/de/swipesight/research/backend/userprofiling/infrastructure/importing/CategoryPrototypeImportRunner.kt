package de.swipesight.research.backend.userprofiling.infrastructure.importing

import org.springframework.boot.ApplicationArguments
import org.springframework.boot.ApplicationRunner
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Component

// run with ./gradlew bootRun --args='--spring.profiles.active=import'

@Component
@Profile("import")
class CategoryPrototypeImportRunner(
    private val categoryPrototypeImportService: CategoryPrototypeImportService
) : ApplicationRunner {
    override fun run(args: ApplicationArguments) {
        val imported = categoryPrototypeImportService.importAll()
        println("Category prototype import done: $imported imported")
    }
}
