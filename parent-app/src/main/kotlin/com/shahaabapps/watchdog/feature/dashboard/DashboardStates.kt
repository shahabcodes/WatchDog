package com.shahaabapps.watchdog.feature.dashboard

sealed interface LinkState {
    data object Idle : LinkState
    data object Linking : LinkState
    /** The code was accepted; the child's phone must tap Approve. */
    data class AwaitingApproval(val childId: String) : LinkState
    data class Success(val childName: String?, val childId: String? = null) : LinkState
    data class Error(val message: String) : LinkState
}

sealed interface MergeState {
    data object Idle : MergeState
    data object Working : MergeState
    data class Done(val name: String) : MergeState
    data class Error(val message: String) : MergeState
}

sealed interface VerifyState {
    data object Idle : VerifyState
    data object Success : VerifyState
    data class Error(val message: String) : VerifyState
}

sealed interface ReconnectState {
    data object Idle : ReconnectState
    data object Working : ReconnectState
    /** Done; [waitMinutes] > 0 when it waits for the other parents first. */
    data class Success(val waitMinutes: Int = 0) : ReconnectState
    data class Error(val message: String) : ReconnectState
}
