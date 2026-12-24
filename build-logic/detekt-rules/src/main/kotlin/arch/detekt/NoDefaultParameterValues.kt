package arch.detekt

import dev.detekt.api.Config
import dev.detekt.api.Entity
import dev.detekt.api.Finding
import dev.detekt.api.Rule
import org.jetbrains.kotlin.psi.KtParameter

/**
 * Forbids default parameter values in constructors and functions so missing fields are caught at compile time.
 */
class NoDefaultParameterValues(
    config: Config,
) : Rule(
        config = config,
        description = "Запрещает дефолтные значения параметров в конструкторах и функциях.",
    ) {
    override fun visitParameter(parameter: KtParameter) {
        super.visitParameter(parameter)
        if (parameter.hasDefaultValue()) {
            report(
                Finding(
                    entity = Entity.from(parameter),
                    message =
                        "Параметр '${parameter.name}' содержит дефолтное значение. " +
                            "Удали дефолт и передавай значение явно.",
                ),
            )
        }
    }
}
