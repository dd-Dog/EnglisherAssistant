package com.example.audiorepeator.model

data class RepeatSection(
    var startPosition: Long = 0L,
    var endPosition: Long = 0L,
    var isEnabled: Boolean = false
) {
    fun isValid(): Boolean = endPosition > startPosition && isEnabled
    
    fun reset() {
        startPosition = 0L
        endPosition = 0L
        isEnabled = false
    }
}

