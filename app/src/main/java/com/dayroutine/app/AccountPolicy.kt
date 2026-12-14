package com.dayroutine.app

/** An installation's existing local records must never be exposed to a different Firebase UID. */
object AccountPolicy {
    fun mayOpen(bound: String?, signedIn: String?, verified: Boolean): Boolean =
        bound.isNullOrBlank() || (bound == signedIn && verified)
    fun mayBind(bound: String?, candidate: String?, verified: Boolean): Boolean =
        !candidate.isNullOrBlank() && verified && (bound.isNullOrBlank() || bound == candidate)
    fun sameProject(boundProject: String?, currentProject: String): Boolean =
        !boundProject.isNullOrBlank() && boundProject == currentProject
    fun validProfile(name: String, age: String): Boolean =
        name.trim().length in 1..80 && !name.any { it.isISOControl() } && (age.isBlank() || (age.matches(Regex("[1-9][0-9]{1,2}")) && (age.toIntOrNull() ?: -1) in 18..120))
}
