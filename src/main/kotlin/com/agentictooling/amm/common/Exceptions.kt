package com.agentictooling.amm.common

import java.util.UUID

/**
 * Thrown when an assessment cannot be completed because some active questions
 * have no corresponding response.
 */
class MissingQuestionsException(
    val missingQuestionIds: List<UUID>
) : RuntimeException("Assessment has unanswered questions")

/**
 * Thrown when an operation is attempted on an assessment whose current status
 * does not permit that operation (e.g. submitting responses to a completed assessment).
 */
class IllegalAssessmentStateException(
    message: String
) : RuntimeException(message)
