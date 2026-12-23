package com.anazzm.payledger.transfer;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import jakarta.validation.ReportAsSingleViolation;
import jakarta.validation.constraints.Pattern;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** A client-chosen id for one intended payment, normally a UUID. */
@Pattern(regexp = "[A-Za-z0-9_-]{8,64}")
@ReportAsSingleViolation
@Constraint(validatedBy = {})
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
public @interface IdempotencyKey {

    String HEADER = "Idempotency-Key";
    String REPLAYED_HEADER = "Idempotency-Replayed";

    String message() default "Use 8 to 64 letters, digits, hyphens or underscores.";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
