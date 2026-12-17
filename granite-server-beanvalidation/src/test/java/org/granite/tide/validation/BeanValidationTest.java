// SPDX-License-Identifier: LGPL-2.1-or-later
package org.granite.tide.validation;

import jakarta.validation.Validation;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BeanValidationTest {
    static class Form {
        @NotBlank String name;
    }

    @Test
    void convertsJakartaViolationsForTheTideClient() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var validator = new BeanValidation(factory);
            assertEquals(1, validator.getPotentialInvalidValues(Form.class, "name", " ").length);
            assertEquals(0, validator.getPotentialInvalidValues(Form.class, "name", "demo").length);
        }
    }
}
