package thor.bridge_tournament.presentation.rest.exception

import org.slf4j.Logger
import org.slf4j.LoggerFactory
import org.springframework.http.HttpStatus
import org.springframework.http.ProblemDetail
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler
import thor.bridge_tournament.core.exception.BoardNotFoundException
import thor.bridge_tournament.core.exception.DomainValidationException
import thor.bridge_tournament.core.exception.UserNotFoundException
import thor.bridge_tournament.core.minimax.MinimaxPreviewFailed
import thor.bridge_tournament.core.minimax.PreviewFailure
import thor.bridge_tournament.core.minimax.SavedDealNotFound

@RestControllerAdvice
class RestExceptionHandler : ResponseEntityExceptionHandler() {
    @ExceptionHandler(
        DomainValidationException::class,
        IllegalArgumentException::class,
    )
    public fun handleValidation(exception: RuntimeException): ProblemDetail =
        ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, exception.message ?: "Request failed")

    @ExceptionHandler(
        BoardNotFoundException::class,
        UserNotFoundException::class,
        SavedDealNotFound::class,
    )
    public fun handleNotFound(exception: RuntimeException): ProblemDetail =
        ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, exception.message ?: "Request failed")

    @ExceptionHandler(MinimaxPreviewFailed::class)
    public fun handleMinimaxFailure(exception: MinimaxPreviewFailed): ProblemDetail =
        when (exception.reason) {
            PreviewFailure.TIMEOUT -> {
                ProblemDetail.forStatusAndDetail(HttpStatus.GATEWAY_TIMEOUT, "Minimax calculation timed out")
            }

            PreviewFailure.UNAVAILABLE -> {
                ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, "Minimax service is temporarily unavailable")
            }

            PreviewFailure.INVALID_RESPONSE -> {
                ProblemDetail.forStatusAndDetail(HttpStatus.BAD_GATEWAY, "Minimax service failed")
            }
        }

    @ExceptionHandler(Exception::class)
    public fun handleUnexpected(exception: Exception?): ProblemDetail {
        log.error("Unexpected REST request failure", exception)
        return ProblemDetail.forStatusAndDetail(
            HttpStatus.INTERNAL_SERVER_ERROR,
            "Internal server error",
        )
    }

    companion object {
        private val log: Logger = LoggerFactory.getLogger(RestExceptionHandler::class.java)
    }
}
