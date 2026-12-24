package arch.detekt

import dev.detekt.api.Config
import dev.detekt.api.Entity
import dev.detekt.api.Finding
import dev.detekt.api.RequiresAnalysisApi
import dev.detekt.api.Rule
import org.jetbrains.kotlin.analysis.api.analyze
import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.psi.KtClass
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtParameter
import org.jetbrains.kotlin.psi.KtProperty
import org.jetbrains.kotlin.psi.psiUtil.containingClass

/**
 * Forbids raw String types in domain outside value class wrappers, const constants,
 * exception message constructors, local variables, and toString().
 */
class NoRawStringInDomain(
    config: Config,
) : Rule(
        config = config,
        description = "Запрещает использование сырого String в домене вне value-классов.",
    ),
    RequiresAnalysisApi {
    override fun visitParameter(parameter: KtParameter) {
        super.visitParameter(parameter)
        val ownerClass = parameter.containingClass()
        if (ownerClass != null && ownerClass.hasModifier(KtTokens.VALUE_KEYWORD)) return
        if (ownerClass != null && isExceptionClass(ownerClass)) return
        val isString = analyze(parameter) { parameter.returnType.isStringType }
        if (isString) {
            report(
                Finding(
                    entity = Entity.from(parameter),
                    message = "Сырой String в параметре '${parameter.name}' запрещён. Оберни его в value class.",
                ),
            )
        }
    }

    private fun isExceptionClass(ownerClass: KtClass): Boolean =
        ownerClass.superTypeListEntries.any { entry ->
            val typeName = entry.typeReference?.text?.substringBefore('<')?.substringBefore('(')?.trim()
            typeName != null && (typeName.endsWith("Exception") || typeName == "Throwable" || typeName == "Error")
        }

    override fun visitProperty(property: KtProperty) {
        super.visitProperty(property)
        if (property.isLocal) return
        val ownerClass = property.containingClass()
        if (ownerClass != null && ownerClass.hasModifier(KtTokens.VALUE_KEYWORD)) return
        if (property.hasModifier(KtTokens.CONST_KEYWORD)) return
        val isString = analyze(property) { property.returnType.isStringType }
        if (isString) {
            report(
                Finding(
                    entity = Entity.from(property),
                    message = "Сырое свойство String '${property.name}' запрещено в домене. Используй value class.",
                ),
            )
        }
    }

    override fun visitNamedFunction(function: KtNamedFunction) {
        super.visitNamedFunction(function)
        if (function.name == "toString" && function.hasModifier(KtTokens.OVERRIDE_KEYWORD)) return
        val isString = analyze(function) { function.returnType.isStringType }
        if (isString) {
            report(
                Finding(
                    entity = Entity.from(function),
                    message = "Функция '${function.name}' возвращает сырой String. Верни value class.",
                ),
            )
        }
    }
}
