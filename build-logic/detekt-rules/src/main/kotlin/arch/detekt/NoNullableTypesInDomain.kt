package arch.detekt

import dev.detekt.api.Config
import dev.detekt.api.Entity
import dev.detekt.api.Finding
import dev.detekt.api.Rule
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtNullableType
import org.jetbrains.kotlin.psi.KtParameter
import org.jetbrains.kotlin.psi.KtProperty
import org.jetbrains.kotlin.psi.KtTypeReference
import org.jetbrains.kotlin.psi.psiUtil.collectDescendantsOfType

/**
 * Forbids nullable types (?) in domain declarations, enforcing explicit sealed state models instead.
 */
class NoNullableTypesInDomain(
    config: Config,
) : Rule(
        config = config,
        description = "Запрещает nullable-типы (?) в доменном слое. Используй явные sealed-состояния вместо null.",
    ) {
    override fun visitParameter(parameter: KtParameter) {
        super.visitParameter(parameter)
        checkTypeRef(parameter.typeReference, "параметре '${parameter.name}'")
    }

    override fun visitProperty(property: KtProperty) {
        super.visitProperty(property)
        checkTypeRef(property.typeReference, "свойстве '${property.name}'")
    }

    override fun visitNamedFunction(function: KtNamedFunction) {
        super.visitNamedFunction(function)
        checkTypeRef(function.typeReference, "возвращаемом типе функции '${function.name}'")
    }

    private fun checkTypeRef(
        typeRef: KtTypeReference?,
        location: String,
    ) {
        if (typeRef == null) return
        val nullables = typeRef.collectDescendantsOfType<KtNullableType>()
        if (nullables.isNotEmpty()) {
            report(
                Finding(
                    entity = Entity.from(typeRef),
                    message =
                        "Обнаружен nullable-тип '${typeRef.text}' в $location. " +
                            "Используй явный sealed-тип вместо null.",
                ),
            )
        }
    }
}
