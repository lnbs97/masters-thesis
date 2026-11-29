package de.swipesight.research.backend.userprofiling.domain

import org.springframework.data.jpa.repository.JpaRepository

interface SliderProfileRepository : JpaRepository<SliderProfile, String>
