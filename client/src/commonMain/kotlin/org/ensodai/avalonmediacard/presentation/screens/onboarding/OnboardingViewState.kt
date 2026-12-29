package org.ensodai.avalonmediacard.presentation.screens.onboarding

import org.ensodai.avalonmediacard.contract.admin.TmdbConnectionFailureReason
import org.ensodai.avalonmediacard.contract.auth.InitialAdminRejectionReason
import org.ensodai.avalonmediacard.presentation.screens.admin.viewState.TmdbProxyEditorState

sealed interface OnboardingStep {
    val index: Int

    data object CreateAdmin : OnboardingStep {
        override val index: Int = STEP_ADMIN_INDEX
    }

    data object ConfigureTmdb : OnboardingStep {
        override val index: Int = STEP_TMDB_INDEX
    }

    data object ConfigureSources : OnboardingStep {
        override val index: Int = STEP_SOURCES_INDEX
    }

    data object Completed : OnboardingStep {
        override val index: Int = STEP_COMPLETE_INDEX
    }

    companion object {
        const val TOTAL_STEPS: Int = 4
        private const val STEP_ADMIN_INDEX: Int = 1
        private const val STEP_TMDB_INDEX: Int = 2
        private const val STEP_SOURCES_INDEX: Int = 3
        private const val STEP_COMPLETE_INDEX: Int = 4
    }
}

sealed interface AdminSubmitState {
    data object Idle : AdminSubmitState
    data object Submitting : AdminSubmitState
    data object PasswordsMismatch : AdminSubmitState
    data object EmptyFields : AdminSubmitState
    data class Rejected(val reason: InitialAdminRejectionReason) : AdminSubmitState
    data class NetworkError(val message: String) : AdminSubmitState
}

sealed interface TmdbCheckState {
    data object Idle : TmdbCheckState
    data object Checking : TmdbCheckState
    data object Connected : TmdbCheckState
    data class Failed(val reason: TmdbConnectionFailureReason) : TmdbCheckState
    data class TransportError(val message: String) : TmdbCheckState
}

sealed interface TorrServerCheckState {
    data object Idle : TorrServerCheckState
    data object Checking : TorrServerCheckState
    data object Connected : TorrServerCheckState
    data class Failed(val message: String) : TorrServerCheckState
}

enum class SectionCompletionStatus {
    CONFIGURED,
    SKIPPED
}

data class OnboardingAdminForm(
    val serverUrl: String = "",
    val username: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val submitState: AdminSubmitState = AdminSubmitState.Idle
)

data class OnboardingTmdbForm(
    val tokenInput: String = "",
    val shareWithUsers: Boolean = true,
    val isSaving: Boolean = false,
    val checkState: TmdbCheckState = TmdbCheckState.Idle,
    val proxyEditor: TmdbProxyEditorState = TmdbProxyEditorState()
)

data class OnboardingSourcesForm(
    val torrServerHost: String = "",
    val torrServerLogin: String = "",
    val torrServerPassword: String = "",
    val isSaving: Boolean = false,
    val checkState: TorrServerCheckState = TorrServerCheckState.Idle
)

data class OnboardingViewState(
    val step: OnboardingStep = OnboardingStep.CreateAdmin,
    val adminForm: OnboardingAdminForm = OnboardingAdminForm(),
    val tmdbForm: OnboardingTmdbForm = OnboardingTmdbForm(),
    val sourcesForm: OnboardingSourcesForm = OnboardingSourcesForm(),
    val tmdbCompletion: SectionCompletionStatus = SectionCompletionStatus.SKIPPED,
    val torrServerCompletion: SectionCompletionStatus = SectionCompletionStatus.SKIPPED
)
