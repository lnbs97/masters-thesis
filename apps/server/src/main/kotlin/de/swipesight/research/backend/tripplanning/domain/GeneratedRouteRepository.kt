package de.swipesight.research.backend.tripplanning.domain

import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface GeneratedRouteRepository : JpaRepository<GeneratedRoute, UUID>
