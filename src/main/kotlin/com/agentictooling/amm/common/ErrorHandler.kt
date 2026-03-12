package com.agentictooling.amm.common

import org.springframework.dao.DataIntegrityViolationException
import org.springframework.dao.EmptyResultDataAccessException
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.access.AccessDeniedException
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.annotation.ControllerAdvice
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.context.request.WebRequest
import org.springframework.web.servlet.support.ServletUriComponentsBuilder

@ControllerAdvice
class ErrorHandler {

    @ExceptionHandler(MethodArgumentNotValidException::class)
    fun handleValidation(ex: MethodArgumentNotValidException, request: WebRequest): ResponseEntity<ApiError> {
        val fieldErrors = ex.bindingResult.fieldErrors.associate { it.field to (it.defaultMessage ?: "Invalid value") }
        return buildResponse(
            status = HttpStatus.BAD_REQUEST,
            message = "Validation failed",
            details = fieldErrors
        )
    }

    @ExceptionHandler(AccessDeniedException::class)
    fun handleAccessDenied(ex: AccessDeniedException, request: WebRequest): ResponseEntity<ApiError> {
        return buildResponse(
            status = HttpStatus.FORBIDDEN,
            message = ex.message ?: "Access denied"
        )
    }

    @ExceptionHandler(NoSuchElementException::class)
    fun handleNotFound(ex: NoSuchElementException, request: WebRequest): ResponseEntity<ApiError> {
        return buildResponse(
            status = HttpStatus.NOT_FOUND,
            message = ex.message ?: "Resource not found"
        )
    }

    @ExceptionHandler(EmptyResultDataAccessException::class)
    fun handleEmptyResult(ex: EmptyResultDataAccessException, request: WebRequest): ResponseEntity<ApiError> {
        return buildResponse(
            status = HttpStatus.NOT_FOUND,
            message = ex.message ?: "Resource not found"
        )
    }

    @ExceptionHandler(MissingQuestionsException::class)
    fun handleMissingQuestions(ex: MissingQuestionsException, request: WebRequest): ResponseEntity<ApiError> {
        return buildResponse(
            status = HttpStatus.UNPROCESSABLE_ENTITY,
            message = ex.message ?: "Assessment has unanswered questions",
            details = mapOf("missingQuestions" to ex.missingQuestionIds.map { it.toString() })
        )
    }

    @ExceptionHandler(IllegalAssessmentStateException::class)
    fun handleIllegalAssessmentState(ex: IllegalAssessmentStateException, request: WebRequest): ResponseEntity<ApiError> {
        return buildResponse(
            status = HttpStatus.CONFLICT,
            message = ex.message ?: "Invalid assessment state"
        )
    }

    @ExceptionHandler(IllegalArgumentException::class)
    fun handleBadRequest(ex: IllegalArgumentException, request: WebRequest): ResponseEntity<ApiError> {
        return buildResponse(
            status = HttpStatus.BAD_REQUEST,
            message = ex.message ?: "Bad request"
        )
    }

    @ExceptionHandler(DataIntegrityViolationException::class)
    fun handleConflict(ex: DataIntegrityViolationException, request: WebRequest): ResponseEntity<ApiError> {
        return buildResponse(
            status = HttpStatus.CONFLICT,
            message = ex.mostSpecificCause.message ?: "Data integrity violation"
        )
    }

    @ExceptionHandler(Exception::class)
    fun handleGeneric(ex: Exception, request: WebRequest): ResponseEntity<ApiError> {
        return buildResponse(
            status = HttpStatus.INTERNAL_SERVER_ERROR,
            message = ex.message ?: "An unexpected error occurred"
        )
    }

    private fun buildResponse(
        status: HttpStatus,
        message: String,
        details: Map<String, Any>? = null
    ): ResponseEntity<ApiError> {
        val path = try {
            ServletUriComponentsBuilder.fromCurrentRequest().build().path ?: ""
        } catch (_: Exception) {
            ""
        }
        val error = ApiError(
            status = status.value(),
            error = status.reasonPhrase,
            message = message,
            details = details,
            path = path
        )
        return ResponseEntity.status(status).body(error)
    }
}
