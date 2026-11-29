package de.swipesight.research.backend.research.domain

// ISSUED  - invite created, not yet redeemed
// USED    - redeemed once; a token is single-use and cannot start a second session
// EXPIRED - past its expiresAt without ever being redeemed
enum class TokenStatus { ISSUED, USED, EXPIRED }
