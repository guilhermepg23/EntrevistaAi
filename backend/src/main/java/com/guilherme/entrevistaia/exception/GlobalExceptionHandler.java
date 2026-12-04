package com.guilherme.entrevistaia.exception;

import io.sentry.Sentry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.UUID;
import java.util.stream.Collectors;

// @RestControllerAdvice: intercepta exceções lançadas por QUALQUER controller
// da aplicação, num lugar só — sem precisar de try/catch espalhado pelos
// controllers. Cada @ExceptionHandler abaixo diz "se essa exceção específica
// escapar de um controller, transforma ela nesta resposta HTTP".
//
// O padrão se repete: loga (com o errorCode como prefixo, pra facilitar busca
// nos logs) e devolve um ErrorResponse com status apropriado.
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(AiResponseParseException.class)
    public ResponseEntity<ErrorResponse> handleAiParse(AiResponseParseException ex) {
        log.error("[{}] {}", ex.getErrorCode(), ex.getMessage(), ex);
        reportar(ex);
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
            .body(new ErrorResponse(ex.getErrorCode(), "Não foi possível processar a resposta da IA no momento."));
    }

    @ExceptionHandler(AiSchemaValidationException.class)
    public ResponseEntity<ErrorResponse> handleSchemaInvalid(AiSchemaValidationException ex) {
        log.warn("[{}] {}", ex.getErrorCode(), ex.getMessage());
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
            .body(new ErrorResponse(ex.getErrorCode(), "Resposta da IA fora do formato esperado."));
    }

    @ExceptionHandler(AiRetriesExhaustedException.class)
    public ResponseEntity<ErrorResponse> handleRetriesExhausted(AiRetriesExhaustedException ex) {
        log.error("[{}] {}", ex.getErrorCode(), ex.getMessage());
        reportar(ex);
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
            .body(new ErrorResponse(ex.getErrorCode(), "Serviço de IA indisponível no momento. Tente novamente em instantes."));
    }

    @ExceptionHandler(InterviewNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleNotFound(InterviewNotFoundException ex) {
        log.info("[{}] {}", ex.getErrorCode(), ex.getMessage());
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
            .body(new ErrorResponse(ex.getErrorCode(), ex.getMessage()));
    }

    @ExceptionHandler(QuestionNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleQuestionNotFound(QuestionNotFoundException ex) {
        log.info("[{}] {}", ex.getErrorCode(), ex.getMessage());
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
            .body(new ErrorResponse(ex.getErrorCode(), ex.getMessage()));
    }

    @ExceptionHandler(InvalidInterviewStateException.class)
    public ResponseEntity<ErrorResponse> handleInvalidState(InvalidInterviewStateException ex) {
        log.warn("[{}] {}", ex.getErrorCode(), ex.getMessage());
        return ResponseEntity.status(HttpStatus.CONFLICT)
            .body(new ErrorResponse(ex.getErrorCode(), ex.getMessage()));
    }

    @ExceptionHandler(InterviewAccessDeniedException.class)
    public ResponseEntity<ErrorResponse> handleAccessDenied(InterviewAccessDeniedException ex) {
        log.warn("[{}] {}", ex.getErrorCode(), ex.getMessage());
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
            .body(new ErrorResponse(ex.getErrorCode(), ex.getMessage()));
    }

    @ExceptionHandler(InvalidCredentialsException.class)
    public ResponseEntity<ErrorResponse> handleInvalidCredentials(InvalidCredentialsException ex) {
        log.info("[{}] {}", ex.getErrorCode(), ex.getMessage());
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
            .body(new ErrorResponse(ex.getErrorCode(), ex.getMessage()));
    }

    @ExceptionHandler(AiStreamingException.class)
    public ResponseEntity<ErrorResponse> handleAiStreaming(AiStreamingException ex) {
        log.error("[{}] {}", ex.getErrorCode(), ex.getMessage());
        reportar(ex);
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
            .body(new ErrorResponse(ex.getErrorCode(), "Não foi possível gerar a pergunta em tempo real. Tente novamente."));
    }

    @ExceptionHandler(AudioTranscriptionException.class)
    public ResponseEntity<ErrorResponse> handleAudioTranscription(AudioTranscriptionException ex) {
        log.error("[{}] {}", ex.getErrorCode(), ex.getMessage(), ex);
        reportar(ex);
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
            .body(new ErrorResponse(ex.getErrorCode(), "Não foi possível transcrever o áudio. Tente de novo ou digite a resposta."));
    }

    @ExceptionHandler(ShareLinkNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleShareLinkNotFound(ShareLinkNotFoundException ex) {
        log.info("[{}] {}", ex.getErrorCode(), ex.getMessage());
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
            .body(new ErrorResponse(ex.getErrorCode(), ex.getMessage()));
    }

    @ExceptionHandler(ResumeParseException.class)
    public ResponseEntity<ErrorResponse> handleResumeParse(ResumeParseException ex) {
        log.info("[{}] {}", ex.getErrorCode(), ex.getMessage());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
            .body(new ErrorResponse(ex.getErrorCode(), ex.getMessage()));
    }

    @ExceptionHandler(EmailAlreadyInUseException.class)
    public ResponseEntity<ErrorResponse> handleEmailTaken(EmailAlreadyInUseException ex) {
        log.info("[{}] {}", ex.getErrorCode(), ex.getMessage());
        return ResponseEntity.status(HttpStatus.CONFLICT)
            .body(new ErrorResponse(ex.getErrorCode(), ex.getMessage()));
    }

    @ExceptionHandler(CompanyRuleException.class)
    public ResponseEntity<ErrorResponse> handleCompanyRule(CompanyRuleException ex) {
        log.info("[{}] {}", ex.getErrorCode(), ex.getMessage());
        return ResponseEntity.status(ex.getStatus())
            .body(new ErrorResponse(ex.getErrorCode(), ex.getMessage()));
    }

    @ExceptionHandler(ImageRuleException.class)
    public ResponseEntity<ErrorResponse> handleImageRule(ImageRuleException ex) {
        log.info("[{}] {}", ex.getErrorCode(), ex.getMessage());
        return ResponseEntity.status(ex.getStatus())
            .body(new ErrorResponse(ex.getErrorCode(), ex.getMessage()));
    }

    @ExceptionHandler(AssessmentRuleException.class)
    public ResponseEntity<ErrorResponse> handleAssessmentRule(AssessmentRuleException ex) {
        log.info("[{}] {}", ex.getErrorCode(), ex.getMessage());
        return ResponseEntity.status(ex.getStatus())
            .body(new ErrorResponse(ex.getErrorCode(), ex.getMessage()));
    }

    @ExceptionHandler(MetaRuleException.class)
    public ResponseEntity<ErrorResponse> handleMetaRule(MetaRuleException ex) {
        log.info("[{}] {}", ex.getErrorCode(), ex.getMessage());
        return ResponseEntity.badRequest().body(new ErrorResponse(ex.getErrorCode(), ex.getMessage()));
    }

    @ExceptionHandler(EmailNaoConfirmadoException.class)
    public ResponseEntity<ErrorResponse> handleEmailNaoConfirmado(EmailNaoConfirmadoException ex) {
        log.info("[{}] {}", ex.getErrorCode(), ex.getMessage());
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
            .body(new ErrorResponse(ex.getErrorCode(), ex.getMessage()));
    }

    @ExceptionHandler(ConfirmacaoEmailException.class)
    public ResponseEntity<ErrorResponse> handleConfirmacaoEmail(ConfirmacaoEmailException ex) {
        log.info("[{}] {}", ex.getErrorCode(), ex.getMessage());
        return ResponseEntity.status(ex.isCedoDemais() ? HttpStatus.TOO_MANY_REQUESTS : HttpStatus.BAD_REQUEST)
            .body(new ErrorResponse(ex.getErrorCode(), ex.getMessage()));
    }

    @ExceptionHandler(CpfRequiredException.class)
    public ResponseEntity<ErrorResponse> handleCpfRequired(CpfRequiredException ex) {
        log.info("[{}] {}", ex.getErrorCode(), ex.getMessage());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
            .body(new ErrorResponse(ex.getErrorCode(), ex.getMessage()));
    }

    @ExceptionHandler(CpfAlreadyInUseException.class)
    public ResponseEntity<ErrorResponse> handleCpfTaken(CpfAlreadyInUseException ex) {
        log.info("[{}] {}", ex.getErrorCode(), ex.getMessage());
        return ResponseEntity.status(HttpStatus.CONFLICT)
            .body(new ErrorResponse(ex.getErrorCode(), ex.getMessage()));
    }

    @ExceptionHandler(InvalidResetTokenException.class)
    public ResponseEntity<ErrorResponse> handleInvalidResetToken(InvalidResetTokenException ex) {
        log.info("[{}] {}", ex.getErrorCode(), ex.getMessage());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
            .body(new ErrorResponse(ex.getErrorCode(), ex.getMessage()));
    }

    // Erro de validação do @Valid (ex.: @Email, @NotBlank em RegisterRequest/
    // LoginRequest/etc.) — sem esse handler, cai no catch-all genérico abaixo
    // e vira 500, escondendo que o problema é só um campo mal preenchido.
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult().getFieldErrors().stream()
            .map(err -> err.getField() + ": " + err.getDefaultMessage())
            .collect(Collectors.joining("; "));
        log.info("[VALIDATION_ERROR] {}", message);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
            .body(new ErrorResponse("VALIDATION_ERROR", message));
    }

    // JSON malformado ou com valor fora do esperado (ex.: "tipo": "ADMIN" no
    // cadastro, que não existe em TipoConta). Sem esse handler, o Jackson falha
    // antes do @Valid e o erro cai no catch-all abaixo como 500.
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleUnreadable(HttpMessageNotReadableException ex) {
        log.info("[INVALID_REQUEST_BODY] {}", ex.getMostSpecificCause().getMessage());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
            .body(new ErrorResponse("INVALID_REQUEST_BODY", "Corpo da requisição inválido."));
    }

    // Rota que não existe, ou id que nem é um UUID (ex.: /assessments/abc): sem
    // esse handler, os dois caem no catch-all abaixo e viram 500, como se fosse
    // uma falha do servidor.
    @ExceptionHandler({NoResourceFoundException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<ErrorResponse> handleRouteNotFound(Exception ex) {
        log.info("[RESOURCE_NOT_FOUND] {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
            .body(new ErrorResponse("RESOURCE_NOT_FOUND", "Recurso não encontrado."));
    }

    // Rede de segurança: qualquer exceção NÃO mapeada acima (bug, NullPointerException,
    // etc.) cai aqui em vez de vazar stacktrace pro cliente. Gera um traceId
    // aleatório, loga o erro completo com esse id, e devolve ao cliente só o
    // id — assim dá pra cruzar "usuário reportou erro X" com o log detalhado
    // no servidor, sem expor detalhes internos numa resposta HTTP pública.
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnexpected(Exception ex) {
        // Erros de requisição do próprio Spring (método errado → 405, Content-Type
        // errado → 415, parâmetro faltando → 400, upload grande demais → 413)
        // já sabem o seu status. Sem isso viravam 500 e iam para o Sentry a cada
        // robô que bate num endpoint com o método errado.
        if (ex instanceof org.springframework.web.ErrorResponse springError
                && springError.getStatusCode().is4xxClientError()) {
            log.info("[INVALID_REQUEST] {}", ex.getMessage());
            return ResponseEntity.status(springError.getStatusCode())
                .body(new ErrorResponse("INVALID_REQUEST", "Requisição inválida."));
        }
        String traceId = UUID.randomUUID().toString();
        log.error("[UNEXPECTED_ERROR] traceId={} - {}", traceId, ex.getMessage(), ex);
        Sentry.withScope(scope -> {
            scope.setTag("traceId", traceId);
            Sentry.captureException(ex);
        });
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
            .body(new ErrorResponse("UNEXPECTED_ERROR", "Erro interno. Referência: " + traceId));
    }

    // Manda o erro para o Sentry (v1.4, item 5). Só os erros que pedem atenção
    // passam por aqui: as falhas da IA (OpenAI fora, cota, resposta quebrada) e
    // o 500. Os 4xx são o usuário errando ou a regra barrando, e ficariam só
    // como ruído. Sem SENTRY_DSN, a chamada não faz nada.
    private static void reportar(Exception ex) {
        Sentry.captureException(ex);
    }
}
