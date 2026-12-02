package com.bluemoon.modules.user.dto;

import com.bluemoon.modules.user.entity.Role;
import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import java.lang.annotation.Retention;
import java.lang.annotation.Target;
import static java.lang.annotation.ElementType.*;
import static java.lang.annotation.RetentionPolicy.RUNTIME;

/** Direct account management never creates or assigns a resident identity. */
@Target({FIELD, PARAMETER, RECORD_COMPONENT, ANNOTATION_TYPE})
@Retention(RUNTIME)
@Constraint(validatedBy = ManagementRoleOnly.Validator.class)
public @interface ManagementRoleOnly {
    String message() default "Chỉ được chọn Quản trị viên hoặc Nhân viên; tài khoản cư dân được tạo qua nghiệp vụ hộ gia đình";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};

    class Validator implements ConstraintValidator<ManagementRoleOnly, Role> {
        @Override
        public boolean isValid(Role role, ConstraintValidatorContext context) {
            return role == null || role == Role.ADMIN || role == Role.STAFF;
        }
    }
}
