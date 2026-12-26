package com.coderoyale.submission.domain;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import jakarta.validation.ReportAsSingleViolation;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/** Not only spaces, and no control characters, because PostgreSQL cannot store all of them. */
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = {})
@NotNull
@Pattern(regexp = "(?s)(?=.*\\S)[\\n\\r\\t\\f[^\\p{Cc}\\p{Cs}]]{1,50000}")
@ReportAsSingleViolation
public @interface ValidCode {

	String message() default "Send 1 to 50,000 characters of code";

	Class<?>[] groups() default {};

	Class<? extends Payload>[] payload() default {};

}
