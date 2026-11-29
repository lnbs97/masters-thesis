package de.swipesight.research.backend.userprofiling.domain

import de.swipesight.research.backend.poicatalog.domain.PoiCategory
import org.springframework.data.jpa.repository.JpaRepository

interface CategoryPrototypeRepository : JpaRepository<CategoryPrototype, PoiCategory>
