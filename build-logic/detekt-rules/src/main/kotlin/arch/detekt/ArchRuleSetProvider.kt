package arch.detekt

import dev.detekt.api.RuleSet
import dev.detekt.api.RuleSetId
import dev.detekt.api.RuleSetProvider

/**
 * Registers custom architecture rules for Avalon Media Card static analysis.
 */
class ArchRuleSetProvider : RuleSetProvider {
    override val ruleSetId: RuleSetId = RuleSetId("arch")

    override fun instance(): RuleSet =
        RuleSet(
            ruleSetId,
            listOf(
                ::NoDefaultParameterValues,
                ::NoNullableTypesInDomain,
                ::NoRawStringInDomain,
            ),
        )
}
