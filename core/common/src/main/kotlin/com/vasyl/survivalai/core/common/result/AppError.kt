package com.vasyl.survivalai.core.common.result

sealed interface AppError {
    data object Unknown : AppError
    data class Validation(val message: String) : AppError
    data class Storage(val message: String) : AppError
    data class Network(val message: String) : AppError
}

